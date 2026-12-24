<script setup lang="ts">
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { MessageCircle, ThumbsUp, PenLine, Star } from 'lucide-vue-next'
import { get, send, post, page, date, act, toast, idEq } from '@/api'
import { useData } from '@/composables/data'
import { useSession } from '@/stores/session'
import type { Row } from '@/types'
import Pager from '@/components/Pager.vue'
import State from '@/components/State.vue'
const s = useSession(),
  r = useRoute(),
  router = useRouter(),
  admin = r.path.startsWith('/admin'),
  editing = r.path.endsWith('/edit'),
  writing = editing || r.path.endsWith('/new')
const id = r.params.id,
  uid = s.user!.id,
  questionId = r.query.questionId
const mode = ref(admin ? '待审题解' : '最新'),
  keyword = ref(''),
  current = ref(1),
  title = ref(''),
  content = ref(''),
  reply = ref<Row>(),
  message = ref(''),
  saving = ref(false)
const modes = admin
  ? ['待审题解', '已发布']
  : questionId || r.query.userId
    ? ['最新', '热门']
    : ['最新', '热门', '关注动态', '收藏']
const headline = admin
  ? '社区审核'
  : questionId
    ? '题解 · #' + questionId
    : r.query.userId
      ? '选手的帖子'
      : '技术社区'
const { data, busy, error, reload } = useData(async (): Promise<Row> => {
  if (writing) {
    if (editing) {
      const p = await get('/forum/post/get', { id })
      title.value = p.title
      content.value = p.content
      return p
    }
    return {}
  }
  if (id) {
    const [entry, comments, likes] = await Promise.all([
      get('/forum/post/get', { id }),
      page('/forum/comment/list/page', { postId: id, current: current.value }),
      get('/forum/thumb/list', { id, comment: false }),
    ])
    return { entry, comments, likes }
  }
  if (mode.value === '关注动态') return get('/forum/feed/list')
  if (mode.value === '待审题解') return page('/forum/post/pending', { current: current.value })
  return page('/forum/post/list/page', {
    userId: r.query.userId,
    questionId,
    hot: mode.value === '热门',
    favourite: mode.value === '收藏',
    keyword: keyword.value,
    current: current.value,
  })
}, {})
const threads = computed(() => {
  const rows: Row[] = data.value.comments?.records || []
  const dict = new Map(rows.map((v) => [String(v.id), { ...v, children: [] as Row[] } as Row]))
  const roots: Row[] = []
  dict.forEach((v) => {
    const parent = dict.get(String(v.parentId))
    if (parent) parent.children.push(v)
    else roots.push(v)
  })
  const all: Row[] = []
  function append(v: Row, depth = 0) {
    all.push({ ...v, depth })
    v.children.forEach((c: Row) => append(c, depth + 1))
  }
  roots.forEach((v) => append(v))
  return all
})
function go(n = 1) {
  current.value = n
  reload()
}
function change(v: string) {
  mode.value = v
  go()
}
function more() {
  act(async () => {
    const next = await get('/forum/feed/list', { max: data.value.max, offset: data.value.offset })
    data.value = { ...next, records: [...data.value.records, ...next.records] }
  })
}
function save() {
  if (saving.value) return
  saving.value = true
  act(async () => {
    const linked = questionId || data.value.questionId
    const nid = await post('/forum/post/' + (editing ? 'edit' : 'add'), {
      id,
      title: title.value,
      content: content.value,
      questionId: linked || undefined,
    })
    toast(linked ? '题解已提交，等待审核' : '内容已发布')
    await router.replace(linked ? '/community' : '/community/' + (editing ? id : nid))
  }).finally(() => (saving.value = false))
}
function review(pid: any, visible: boolean, featured = false) {
  act(async () => {
    await send('/forum/post/review', { id: pid, visible, featured })
    await reload()
  }, '审核结果已保存')
}
function remove(pid: any, comment = false) {
  if (!confirm('确认删除这条内容？')) return
  act(async () => {
    await send('/forum/' + (comment ? 'comment' : 'post') + '/delete', { id: pid })
    if (id && !comment) await router.replace('/community')
    else await reload()
  }, '已删除')
}
function like(cid?: any) {
  act(async () => {
    const liked = cid
      ? (await get('/forum/thumb/list', { id: cid, comment: true })).liked
      : data.value.likes.liked
    await send(cid ? '/forum/comment/thumb' : '/forum/thumb/do', { id: cid || id, active: !liked })
    await reload()
  })
}
function favourite(active: boolean) {
  act(
    async () => {
      await send('/forum/favour/do', { id, active })
    },
    active ? '已加入收藏' : '已移出收藏',
  )
}
function comment() {
  saving.value = true
  act(async () => {
    await post('/forum/comment/add', { postId: id, content: message.value, parentId: reply.value?.id })
    message.value = ''
    reply.value = undefined
    go(Math.ceil((Number(data.value.comments.total) + 1) / 10))
  }, '评论已发布').finally(() => (saving.value = false))
}
</script>
<template>
  <div class="toolbar">
    <h1>
      {{
        writing ? (editing ? '编辑内容' : questionId ? '分享题解' : '发布帖子') : id ? '帖子详情' : headline
      }}
    </h1>
    <RouterLink
      v-if="!admin && (writing || id || questionId || r.query.userId)"
      class="secondary"
      to="/community"
      >返回社区</RouterLink
    >
    <RouterLink
      v-if="!admin && !writing && !id"
      :to="{ path: '/community/new', query: { questionId } }"
      class="btn"
      ><PenLine />{{ questionId ? '写题解' : '发布帖子' }}</RouterLink
    >
  </div>
  <section class="panel">
    <template v-if="!writing && !id"
      ><div class="tabs">
        <button v-for="m in modes" :key="m" :class="{ active: mode === m }" @click="change(m)">
          {{ m }}
        </button>
      </div>
      <form v-if="mode !== '关注动态' && mode !== '待审题解'" class="toolbar" @submit.prevent="go()">
        <input type="search" v-model.trim="keyword" placeholder="搜索帖子标题" /><button class="secondary">
          搜索
        </button>
      </form></template
    >
    <State :busy="busy" :error="error" @retry="reload">
      <form class="stack" v-if="writing" @submit.prevent="save">
        <p v-if="questionId || data.questionId">
          关联题目 #{{ questionId || data.questionId }} · 题解审核后公开
        </p>
        <label>标题<input required maxlength="128" v-model.trim="title" /></label
        ><label>正文<textarea rows="12" v-model.trim="content" required /></label
        ><button class="btn" :disabled="saving || !title || !content">
          {{ questionId || data.questionId ? '提交审核' : '发布' }}
        </button>
      </form>
      <template v-else-if="id && data.entry"
        ><h2>{{ data.entry.title }}</h2>
        <div class="toolbar muted">
          <RouterLink :to="'/users/' + data.entry.userId">作者 #{{ data.entry.userId }}</RouterLink
          >{{ date(data.entry.createTime)
          }}<RouterLink
            class="textlink"
            v-if="data.entry.questionId"
            :to="'/problems/' + data.entry.questionId"
            >原题</RouterLink
          >
        </div>
        <p class="prose my-5">{{ data.entry.content }}</p>
        <div class="toolbar">
          <button class="secondary" @click="like()">
            <ThumbsUp />{{ data.likes.liked ? '取消赞' : '点赞' }} {{ data.entry.thumbNum }}</button
          ><button class="secondary" @click="favourite(true)"><Star />收藏</button
          ><button class="muted" @click="favourite(false)">取消收藏</button
          ><template v-if="idEq(uid, data.entry.userId) || s.admin"
            ><RouterLink class="textlink" :to="r.path + '/edit'">编辑</RouterLink
            ><button class="red" @click="remove(id)">删除</button></template
          >
        </div>
        <h3>评论 · {{ data.comments.total }}</h3>
        <article
          v-for="v in threads"
          :key="v.id"
          class="item"
          :style="{ marginLeft: Math.min(3, v.depth) * 20 + 'px' }"
        >
          <div class="toolbar muted">
            <RouterLink :to="'/users/' + v.userId">选手 #{{ v.userId }}</RouterLink
            >{{ date(v.createTime) }}<span v-if="v.parentId && !v.depth">回复 #{{ v.parentId }}</span>
          </div>
          <p class="prose">{{ v.content }}</p>
          <div class="flex gap-4 mt-3">
            <button @click="like(v.id)" class="textlink">赞 {{ v.thumbNum }}</button
            ><button @click="reply = v" class="textlink">回复</button
            ><button v-if="s.admin || idEq(uid, v.userId)" class="red" @click="remove(v.id, true)">
              删除
            </button>
          </div>
        </article>
        <Pager :total="data.comments.total" :current="current" @change="go" />
        <form @submit.prevent="comment" class="stack mt-6">
          <button type="button" v-if="reply" @click="reply = undefined">
            回复 #{{ reply.userId }} · 取消</button
          ><textarea placeholder="写下你的想法" v-model.trim="message" required maxlength="4096" /><button
            class="btn"
            :disabled="saving || !message"
          >
            <MessageCircle />发布评论
          </button>
        </form></template
      >
      <template v-else
        ><p v-if="!data.records?.length" class="state">暂无内容</p>
        <article class="item" v-for="v in data.records" :key="v.id">
          <div class="toolbar">
            <span class="chip blue" v-if="v.featured">精选</span
            ><RouterLink v-if="v.questionId" class="chip" :to="'/problems/' + v.questionId"
              >题解 #{{ v.questionId }}</RouterLink
            ><RouterLink class="muted" :to="'/users/' + v.userId">选手 #{{ v.userId }}</RouterLink
            ><span class="muted">{{ date(v.createTime) }}</span>
          </div>
          <h3 v-if="mode === '待审题解'">{{ v.title }}</h3>
          <RouterLink v-else :to="'/community/' + v.id"
            ><h3>{{ v.title }}</h3></RouterLink
          >
          <p class="my-3 prose" :class="{ 'line-clamp-2': mode !== '待审题解' }">{{ v.content }}</p>
          <div class="toolbar">
            <span class="muted">赞 {{ v.thumbNum }}</span>
            <template v-if="admin"
              ><template v-if="mode === '待审题解'"
                ><button class="btn" @click="review(v.id, true)">通过</button
                ><button class="danger" @click="review(v.id, false)">驳回</button></template
              >
              <button v-if="v.questionId" class="secondary" @click="review(v.id, true, !v.featured)">
                {{ v.featured ? '取消精选' : '通过并精选' }}</button><button
                class="red"
                @click="remove(v.id)"
              >
                删除
              </button></template
            >
          </div>
        </article>
        <button v-if="data.hasMore" @click="more" class="secondary">加载更多</button
        ><Pager v-else-if="data.total" :current="current" :total="data.total" @change="go" /></template
    ></State>
  </section>
</template>
