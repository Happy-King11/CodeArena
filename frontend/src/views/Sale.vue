<script setup lang="ts">
import { ref, onUnmounted, reactive } from 'vue'
import { useRoute } from 'vue-router'
import { get, send, post, date, act, toast } from '@/api'
import { useSession } from '@/stores/session'
import State from '@/components/State.vue'
import { useData } from '@/composables/data'
import type { Row } from '@/types'
const admin = useRoute().path.startsWith('/admin'),
  uid = useSession().user!.id,
  form = ref<Row>(),
  addressId = ref(),
  saving = ref(false)
const now = ref(Date.now()),
  results = reactive<Row>({}),
  timers = new Map<string, number>()
const key = (id: string) => 'sale:' + uid + ':' + id
let stopped = false
const tick = setInterval(() => (now.value = Date.now()), 1000)
onUnmounted(() => {
  stopped = true
  clearInterval(tick)
  timers.forEach((t) => clearTimeout(t))
})
async function poll(activityId: string, id: string, remaining = 80) {
  clearTimeout(timers.get(activityId))
  try {
    const value = await get('/mall/seckill/result', { activityId, id })
    if (stopped) return
    results[activityId] = value
    if (value.status === 'QUEUED' && remaining > 0)
      timers.set(
        activityId,
        window.setTimeout(() => poll(activityId, id, remaining - 1), 1800),
      )
  } catch {
    results[activityId] = { status: 'RETRY', id }
  }
}
const { data, busy, error, reload } = useData(async (): Promise<Row> => {
  const [sales, addresses] = await Promise.all([
    get<Row[]>('/mall/seckill/list'),
    admin ? [] : get('/mall/address/list'),
  ])
  addressId.value = addresses[0]?.id
  const items = await Promise.all(
    sales.map(async (v) => ({
      ...v,
      product: await get('/mall/product/get', { id: v.productId }).catch(() => null),
    })),
  )
  if (!admin)
    for (const v of sales) {
      const rid = localStorage.getItem(key(v.id))
      if (rid) poll(v.id, rid)
    }
  return { items, addresses }
}, {})
function reserve(v: Row) {
  if (saving.value) return
  saving.value = true
  act(async () => {
    if (admin) {
      await send('/mall/seckill/warm', { id: v.id })
      await reload()
      toast('预热完成')
      return
    }
    const rid = String(
      await send('/mall/seckill/do', {
        activityId: v.id,
        addressId: v.product.physical ? addressId.value : undefined,
      }),
    )
    localStorage.setItem(key(v.id), rid)
    results[v.id] = { status: 'QUEUED', id: rid }
    await poll(v.id, rid)
  }).finally(() => (saving.value = false))
}
function create() {
  saving.value = true
  act(async () => {
    const f = form.value!,
      startAt = new Date(f.startAt).getTime(),
      endAt = new Date(f.endAt).getTime()
    if (endAt <= startAt) throw Error('结束时间应晚于开始时间')
    await post('/mall/seckill/add', { ...f, startAt, endAt })
    form.value = undefined
    await reload()
  }, '活动已创建').finally(() => (saving.value = false))
}
function countdown(x: number) {
  let seconds = Math.max(0, Math.ceil((x - now.value) / 1000))
  return (
    Math.floor(seconds / 3600) +
    ' 时 ' +
    Math.floor((seconds % 3600) / 60) +
    ' 分 ' +
    (seconds % 60) +
    ' 秒'
  )
}
</script>
<template>
  <div class="toolbar">
    <h1>{{ admin ? '秒杀活动' : '限时秒杀' }}</h1>
    <button v-if="admin" class="btn" @click="form = {}">创建活动</button
    ><button @click="reload" class="secondary">刷新</button>
  </div>
  <form v-if="form" class="panel stack mb-5" @submit.prevent="create">
    <label>商品 ID<input v-model.trim="form.productId" pattern="[0-9]+" required /></label
    ><label>活动积分价<input type="number" min="1" required v-model.number="form.price" /></label
    ><label>库存<input type="number" min="1" required v-model.number="form.stock" /></label
    ><label>开始时间<input type="datetime-local" required v-model="form.startAt" /></label
    ><label>结束时间<input type="datetime-local" required v-model="form.endAt" /></label>
    <div class="toolbar">
      <button class="btn" :disabled="saving">保存活动</button
      ><button type="button" @click="form = undefined">取消</button>
    </div>
  </form>
  <State :busy="busy" :error="error" :empty="!data.items?.length" hint="暂无进行中的活动" @retry="reload">
    <section class="panel" v-for="v in data.items" :key="v.id">
      <div class="toolbar">
        <h2>{{ v.product?.name || '商品 #' + v.productId }}</h2>
        <b class="blue">{{ v.price }} 积分</b><span class="chip">库存 {{ v.stock }}</span>
      </div>
      <p>{{ date(Number(v.startAt)) }} — {{ date(Number(v.endAt)) }}</p>
      <div class="row mt-4">
        <strong>{{
          now < v.startAt
            ? '距开始 ' + countdown(v.startAt)
            : now >= v.endAt
              ? '活动已结束'
              : '距结束 ' + countdown(v.endAt)
        }}</strong>
        <button
          v-if="admin"
          class="btn"
          :disabled="saving || v.state === 'ACTIVE' || now >= v.endAt"
          @click="reserve(v)"
        >
          {{ v.state === 'ACTIVE' ? '已预热' : '预热库存' }}
        </button>
        <template v-else-if="results[v.id]"
          ><RouterLink class="textlink" v-if="results[v.id].status === 'SUCCESS'" to="/orders"
            >兑换成功 · 查看订单</RouterLink
          ><span class="red" v-else-if="results[v.id].status === 'FAILED'"
            >兑换失败 {{ results[v.id].reason }}</span
          >
          <button v-else class="secondary" @click="poll(v.id, results[v.id].id)">
            {{ results[v.id].status === 'QUEUED' ? '排队中 · 刷新结果' : '重新查询' }}
          </button></template
        >
        <template v-else
          ><template v-if="v.product?.physical"
            ><select v-if="data.addresses.length" v-model="addressId" aria-label="收货地址">
              <option v-for="a in data.addresses" :key="a.id" :value="a.id">{{ a.address }}</option></select
            ><RouterLink class="textlink" v-else to="/addresses?back=1">添加地址</RouterLink></template
          >
          <button
            class="btn"
            :disabled="
              saving ||
              !v.product ||
              (v.product.physical && !addressId) ||
              now < v.startAt ||
              now >= v.endAt ||
              v.stock < 1 ||
              v.state !== 'ACTIVE'
            "
            @click="reserve(v)"
          >
            {{ !v.stock ? '已售罄' : v.state !== 'ACTIVE' ? '尚未开放' : '立即抢兑' }}
          </button></template
        >
      </div>
    </section></State
  >
</template>
