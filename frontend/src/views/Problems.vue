<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CalendarDays, Search, CheckCircle, Star } from 'lucide-vue-next'
import { get, levels, act } from '@/api'
import { usePage } from '@/composables/data'
import { useSession } from '@/stores/session'
import State from '@/components/State.vue'
import Pager from '@/components/Pager.vue'
import type { Row } from '@/types'
const route = useRoute(),
  router = useRouter(),
  s = useSession(),
  filters = reactive<Row>({ title: '', difficulty: undefined }),
  tag = ref(''),
  marks = ref<string[]>([]),
  solved = ref<string[]>([])
const { data, busy, error, current, go, reload } = usePage('/question/list/page/vo', filters)
const daily = () => act(async () => router.push('/problems/' + (await get('/question/daily/get')).id))
function search() {
  filters.tags = tag.value ? [tag.value] : []
  go()
}
onMounted(() => {
  if (route.query.daily) daily()
  if (s.user)
    act(async () => {
      marks.value = (await get('/question/favour/list')).map(String)
      solved.value = (await get('/question/solve/list')).map(String)
    })
})
</script>
<template>
  <div class="toolbar">
    <h1>题库</h1>
    <RouterLink to="/submissions" class="secondary">提交记录</RouterLink
    ><button @click="daily" class="btn"><CalendarDays />每日一题</button>
  </div>
  <div class="panel">
    <form class="toolbar" @submit.prevent="search">
      <input
        type="search"
        v-model.trim="filters.title"
        placeholder="搜索题目名称"
        aria-label="题目名称"
      /><input v-model.trim="tag" placeholder="标签，如 数学" aria-label="标签" /><select
        v-model="filters.difficulty"
        aria-label="难度"
      >
        <option :value="undefined">全部难度</option>
        <option v-for="i in 3" :key="i" :value="i">{{ levels[i] }}</option></select
      ><button class="btn"><Search />查找</button><span class="muted">共 {{ data.total }} 题</span>
    </form>
    <State
      :busy="busy"
      :error="error"
      :empty="!data.records.length"
      hint="未找到题目，试试其他条件"
      @retry="reload"
      ><div class="scroll">
        <table>
          <thead>
            <tr>
              <th>状态</th>
              <th>题目</th>
              <th>难度</th>
              <th>标签</th>
              <th>通过率</th>
              <th>提交</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="q in data.records" :key="q.id">
              <td>
                <CheckCircle
                  v-if="solved.includes(String(q.id))"
                  class="green inline"
                  :size="18"
                  aria-label="已解决"
                /><Star
                  v-if="marks.includes(String(q.id))"
                  fill="#ffd700"
                  class="inline"
                  color="#f4ac00"
                  :size="18"
                  aria-label="已收藏"
                />
              </td>
              <td>
                <RouterLink :to="'/problems/' + q.id">{{ q.title }}</RouterLink>
              </td>
              <td :class="'level' + q.difficulty">{{ levels[q.difficulty] }}</td>
              <td>
                <span class="chip mr-1" v-for="t in q.tags" :key="t">{{ t }}</span>
              </td>
              <td>{{ q.submitNum ? (q.acceptanceRate * 100).toFixed(1) + '%' : '—' }}</td>
              <td>{{ q.submitNum || 0 }}</td>
            </tr>
          </tbody>
        </table>
      </div></State
    ><Pager :total="data.total" :current="current" @change="go" />
  </div>
  <div v-if="marks.length" class="panel">
    <h2>我的收藏</h2>
    <RouterLink v-for="id in marks" :key="id" :to="'/problems/' + id" class="chip mr-2"
      >#{{ id }}</RouterLink
    >
  </div>
</template>
