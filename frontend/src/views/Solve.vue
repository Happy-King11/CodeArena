<script setup lang="ts">
import { defineAsyncComponent, ref, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Send, Star, ThumbsUp } from 'lucide-vue-next'
import { get, post, send, page, idEq, levels, act, toast, errorText } from '@/api'
import { useSession } from '@/stores/session'
import { useData } from '@/composables/data'
import State from '@/components/State.vue'
import type { Row, Submission } from '@/types'
const Editor = defineAsyncComponent(() => import('@/components/Editor.vue'))
const route = useRoute(),
  id = String(route.params.id),
  s = useSession(),
  router = useRouter()
const fav = ref(false),
  thumbKey = 'like:' + s.user?.id + ':' + id,
  liked = ref(localStorage.getItem(thumbKey) === '1')
const {
  data: q,
  busy,
  error,
  reload,
} = useData(async () => {
  const value = await get('/question/get/vo', { id })
  if (s.user) fav.value = (await get('/question/favour/list')).some((x: unknown) => idEq(x, id))
  return value
}, {} as Row)
const templates: Record<string, string> = {
  java: 'public class Main {\n    public static void main(String[] args) {\n        // 在这里编写代码\n    }\n}',
  cpp: '#include <iostream>\nusing namespace std;\n\nint main() {\n    return 0;\n}',
  go: 'package main\n\nfunc main() {\n\n}',
}
const language = ref('java'),
  draft = (lang: string) => 'draft:' + (s.user?.id || 'guest') + ':' + id + ':' + lang
const guestLanguage = 'resume:' + id
const resume = s.user && sessionStorage.getItem(guestLanguage)
if (resume && templates[resume]) language.value = resume
const code = ref(
  (resume && sessionStorage.getItem('draft:guest:' + id + ':' + resume)) ||
    sessionStorage.getItem(draft(language.value)) ||
    templates[language.value],
)
if (resume) {
  sessionStorage.setItem(draft(language.value), code.value)
  sessionStorage.removeItem(guestLanguage)
}
watch(code, (v) => sessionStorage.setItem(draft(language.value), v))
watch(language, (lang) => (code.value = sessionStorage.getItem(draft(lang)) ?? templates[lang]))
const stub = import.meta.env.VITE_STUB_JUDGE === 'true'
const submitted = ref(''),
  result = ref<Submission>(),
  pending = ref(false),
  problem = ref(''),
  pane = ref('题面')
let timer: number,
  stopped = false
function allow() {
  if (s.user) return true
  sessionStorage.setItem(guestLanguage, language.value)
  router.push({ path: '/login', query: { next: route.fullPath } })
  return false
}
function mark(kind: string) {
  if (!allow()) return
  act(async () => {
    const status = kind === 'thumb' ? liked : fav
    await send('/question/' + kind + '/do', { id, active: !status.value })
    status.value = !status.value
    if (kind === 'thumb') localStorage.setItem(thumbKey, status.value ? '1' : '0')
    toast(status.value ? '操作成功' : '已取消')
  })
}
async function poll(end: number) {
  try {
    const filter = {
      questionId: id,
      userId: s.user?.id,
      pageSize: 20,
      sortField: 'id',
      sortOrder: 'descend',
    }
    const data = await page<Submission>('/question/question_submit/list/page', filter)
    if (stopped) return
    const found = data.records.find((it) => idEq(it.id, submitted.value))
    if (found) {
      result.value = found
      if (found.status >= 2) {
        pending.value = false
        return
      }
    }
    if (Date.now() >= end) throw Error('等待超时，可在提交记录继续查看')
    timer = window.setTimeout(() => poll(end), 1400)
  } catch (e) {
    problem.value = errorText(e)
    pending.value = false
  }
}
async function submit() {
  if (!allow() || pending.value) return
  pending.value = true
  problem.value = ''
  result.value = undefined
  submitted.value = ''
  try {
    submitted.value = String(
      await post('/question/question_submit/do', {
        questionId: id,
        language: language.value,
        code: code.value,
      }),
    )
    if (!stopped) poll(Date.now() + 75000)
  } catch (e) {
    pending.value = false
    problem.value = errorText(e)
  }
}
function confirmReset() {
  if (confirm('重置当前语言的代码？')) code.value = templates[language.value]
}
onUnmounted(() => {
  stopped = true
  clearTimeout(timer)
})
</script>
<template>
  <div class="toolbar">
    <RouterLink to="/problems" class="textlink">‹ 返回题库</RouterLink
    ><RouterLink to="/submissions" class="ml-auto secondary">提交记录</RouterLink>
  </div>
  <State :busy="busy" :error="error" @retry="reload"
    ><div class="tabs panes">
      <button v-for="t in ['题面', '代码']" :key="t" :class="{ active: t === pane }" @click="pane = t">
        {{ t }}
      </button>
    </div>
    <div class="workspace">
      <section class="panel" :class="{ hide: pane !== '题面' }">
        <h1>{{ q.title }}</h1>
        <div class="toolbar">
          <span class="chip" :class="'level' + q.difficulty">{{ levels[q.difficulty] }}</span><span
            v-for="t in q.tags"
            class="chip"
            :key="t"
            >{{ t }}</span
          >
        </div>
        <p class="prose">{{ q.content }}</p>
        <p class="muted my-6">
          时间限制 {{ q.judgeConfig?.timeLimit }} ms　 内存限制 {{ q.judgeConfig?.memoryLimit }} KB
        </p>
        <div class="toolbar">
          <button class="secondary" :aria-pressed="fav" @click="mark('favour')">
            <Star :fill="fav ? '#ffd700' : 'none'" />{{ fav ? '已收藏' : '收藏' }}</button
          ><button class="secondary" :aria-pressed="liked" @click="mark('thumb')">
            <ThumbsUp />{{ liked ? '已点赞' : '点赞' }}
          </button>
        </div>
        <div class="row">
          <RouterLink class="textlink" :to="'/community?questionId=' + id">查看题解</RouterLink
          ><RouterLink class="textlink" :to="'/community/new?questionId=' + id">写题解</RouterLink>
        </div>
      </section>
      <section class="panel" :class="{ hide: pane !== '代码' }">
        <div class="toolbar">
          <select v-model="language" aria-label="编程语言">
            <option value="java">Java</option>
            <option value="cpp">C++</option>
            <option value="go">Go</option></select
          ><button class="textlink" @click="confirmReset">重置</button
          ><button class="btn ml-auto" :disabled="pending || !code.trim()" @click="submit">
            <Send />{{ pending ? '评测中…' : '提交代码' }}
          </button>
        </div>
        <Editor :language="language" v-model="code" />
        <p v-if="stub" class="red mt-3">模拟判题环境 · 不执行源代码</p>
        <div aria-live="polite" class="mt-4">
          <p class="red" v-if="problem">{{ problem }}</p>
          <p v-if="pending">{{ result?.status === 1 ? '执行中' : '等待判题…' }}</p>
          <template v-if="result && result.status >= 2"
            ><h3 :class="result.status === 2 && result.judgeInfo?.message === 'Accepted' ? 'green' : 'red'">
              {{ result.status === 3 ? '系统错误' : result.judgeInfo?.message || '已完成' }}
            </h3>
            <p v-if="result.judgeInfo?.time != null">
              {{ result.judgeInfo.time }} ms · {{ result.judgeInfo.memory }} KB
            </p></template
          >
          <RouterLink v-if="submitted" class="muted" to="/submissions">提交 #{{ submitted }}</RouterLink>
        </div>
      </section>
    </div></State
  >
</template>
<style>
.workspace {
  display: grid;
  grid-template-columns: minmax(0, 0.85fr) minmax(0, 1.15fr);
  gap: 18px;
}
.workspace .panel {
  margin: 0;
  padding: 22px;
}
.editor-box {
  height: clamp(350px, 53vh, 720px);
  border: 1px solid var(--line);
  overflow: hidden;
}
.panes {
  display: none;
}
@media (max-width: 850px) {
  .workspace {
    display: block;
  }
  .workspace .hide {
    display: none;
  }
  .panes {
    display: flex;
  }
}
</style>
