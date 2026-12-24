<script setup lang="ts">
import { ref } from 'vue'
import { useRoute } from 'vue-router'
import { get, page, send, act, date } from '@/api'
import State from '@/components/State.vue'
import Pager from '@/components/Pager.vue'
import { useData } from '@/composables/data'
import type { Row } from '@/types'
const route = useRoute(),
  id = route.params.id,
  admin = route.path.startsWith('/admin'),
  base = admin ? '/admin/orders' : '/orders'
const current = ref(1),
  saving = ref(false)
const labels: Record<string, string> = {
  PENDING: '待处理',
  READY: '待发货',
  SHIPPED: '已发货',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
}
const { data, busy, error, reload } = useData(async (): Promise<Row> => {
  if (id)
    return admin
      ? get('/mall/order/admin/detail', { id })
      : { items: await get('/mall/order/detail', { id }) }
  return page('/mall/order/' + (admin ? 'admin/list' : 'list/page'), { current: current.value })
}, {})
function go(n: number) {
  current.value = n
  reload()
}
function process(o: Row, action: string) {
  const tracking =
    action === 'process' && o.status === 'READY' ? prompt('请输入物流单号')?.trim() : undefined
  if (action === 'process' && o.status === 'READY' && !tracking) return
  if (
    !tracking &&
    !confirm(
      '确认' +
        (action === 'cancel' ? '取消订单并退款' : action === 'complete' ? '收货' : '处理订单') +
        '？',
    )
  )
    return
  saving.value = true
  act(async () => {
    const ok = await send('/mall/order/' + action, { id: o.id, tracking })
    await reload()
    return ok
  }, '订单已更新').finally(() => (saving.value = false))
}
</script>
<template>
  <div class="toolbar">
    <h1>{{ id ? '订单详情' : admin ? '订单管理' : '我的订单' }}</h1>
    <RouterLink class="secondary" v-if="id" :to="base">返回列表</RouterLink
    ><button class="secondary" @click="reload">刷新</button>
  </div>
  <State :busy="busy" :error="error" @retry="reload"
    ><section v-if="id" class="panel">
      <h3>订单 #{{ id }}</h3>
      <template v-if="data.order"
        ><p>{{ labels[data.order.status] }} · {{ data.order.price }} 积分</p>
        <p class="prose">{{ data.order.address }} {{ data.order.tracking }}</p></template
      >
      <div class="item row" v-for="v in data.items" :key="v.productId">
        <b>{{ v.productName }}</b><span>{{ v.price }} 积分 × {{ v.quantity }}</span>
      </div>
    </section>
    <template v-else
      ><p v-if="!data.records?.length" class="state">暂无订单</p>
      <section v-for="o in data.records" class="panel" :key="o.id">
        <div class="toolbar">
          <h2>{{ o.productName }}</h2>
          <span class="chip">{{ labels[o.status] || o.status }}</span><b class="blue">{{ o.price }} 积分</b>
        </div>
        <p class="muted">#{{ o.id }} · {{ date(o.createTime) }}</p>
        <p v-if="o.tracking">物流单号 {{ o.tracking }}</p>
        <div class="row mt-4">
          <RouterLink class="textlink" :to="base + '/' + o.id">订单明细 →</RouterLink>
          <template v-if="admin"
            ><button
              class="btn"
              v-if="['PENDING', 'READY'].includes(o.status)"
              :disabled="saving"
              @click="process(o, 'process')"
            >
              {{ o.status === 'READY' ? '填写单号发货' : o.address ? '确认备货' : '完成兑换' }}
            </button></template
          >
          <template v-else
            ><button
              class="danger"
              v-if="!o.activityId && ['PENDING', 'READY'].includes(o.status)"
              :disabled="saving"
              @click="process(o, 'cancel')"
            >
              取消订单</button
            ><button
              class="btn"
              v-if="o.status === 'SHIPPED'"
              :disabled="saving"
              @click="process(o, 'complete')"
            >
              确认收货
            </button></template
          >
        </div>
      </section>
      <Pager :total="data.total" :current="current" @change="go" /></template
  ></State>
</template>
