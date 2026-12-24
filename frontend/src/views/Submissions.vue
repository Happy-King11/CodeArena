<script setup lang="ts">
import { reactive, ref } from 'vue'
import { date } from '@/api'
import { useSession } from '@/stores/session'
import { usePage } from '@/composables/data'
import State from '@/components/State.vue'
import Pager from '@/components/Pager.vue'
import type { Row } from '@/types'
const query = reactive<Row>({ userId: useSession().user?.id, sortField: 'id', sortOrder: 'descend' }),
  detail = ref<Row>()
const labels = ['等待', '执行中', '已完成', '系统错误']
const { data, current, busy, error, go, reload } = usePage('/question/question_submit/list/page', query)
</script>
<template>
  <h1>提交记录</h1>
  <section class="panel">
    <div class="toolbar">
      <select aria-label="判题状态" v-model="query.status" @change="go()">
        <option :value="undefined">全部状态</option>
        <option v-for="(title, i) in labels" :value="i" :key="i">{{ title }}</option></select
      ><button class="secondary" @click="reload">刷新</button>
    </div>
    <State :busy="busy" :error="error" :empty="!data.records.length" @retry="reload"
      ><div class="scroll">
        <table>
          <thead>
            <tr>
              <th>题目</th>
              <th>状态</th>
              <th>语言</th>
              <th>耗时</th>
              <th>提交时间</th>
              <th>详情</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="it in data.records" :key="it.id">
              <td>
                <RouterLink :to="'/problems/' + it.questionId">#{{ it.questionId }}</RouterLink>
              </td>
              <td :class="{ green: it.status === 2 && it.judgeInfo?.message === 'Accepted' }">
                {{ it.status === 2 ? it.judgeInfo?.message || '已完成' : labels[it.status] }}
              </td>
              <td>{{ it.language }}</td>
              <td>{{ it.judgeInfo?.time ?? '—' }} ms</td>
              <td>{{ date(it.createTime) }}</td>
              <td><button @click="detail = it" class="textlink">查看代码</button></td>
            </tr>
          </tbody>
        </table>
      </div></State
    ><Pager :total="data.total" :current="current" @change="go" />
  </section>
  <section v-if="detail" class="panel">
    <div class="toolbar">
      <h2>提交 #{{ detail.id }}</h2>
      <button @click="detail = undefined">关闭</button>
    </div>
    <pre class="prose">{{ detail.code }}</pre>
  </section>
</template>
