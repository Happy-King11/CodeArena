<script setup lang="ts">
import { ref, computed, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Gift, Package, ShoppingCart, Trophy, Medal } from 'lucide-vue-next'
import { useData } from '@/composables/data'
import { get, post, send, page, act, toast, date, idEq } from '@/api'
import { useSession } from '@/stores/session'
import State from '@/components/State.vue'
import Pager from '@/components/Pager.vue'
import type { Row } from '@/types'
const r = useRoute(),
  router = useRouter(),
  path = r.path,
  admin = path === '/admin/products',
  uid = useSession().user!.id
const list = admin || path === '/mall',
  points = path === '/points',
  cart = path === '/cart',
  addresses = path === '/addresses',
  checkout = path === '/checkout'
const productId = r.params.id || r.query.productId
const current = ref(1),
  filter = reactive<Row>({}),
  category = ref(''),
  product = ref<Row>(),
  address = ref<Row>(),
  quantity = ref(Number(r.query.quantity) || 1),
  addressId = ref(),
  saving = ref(false)
const { data, busy, error, reload } = useData(async (): Promise<Row> => {
  if (points) {
    const [balance, streak, rank, log] = await Promise.all([
      get('/mall/point/balance'),
      get('/mall/point/streak'),
      get('/mall/point/rank'),
      page('/mall/point/list/page', { current: current.value }),
    ])
    return { balance, streak, rank, log }
  }
  if (list) {
    const [items, categories] = await Promise.all([
      page(admin ? '/mall/product/admin/list' : '/mall/product/list/page', {
        current: current.value,
        ...filter,
      }),
      get('/mall/category/list'),
    ])
    return { ...items, categories }
  }
  if (addresses) return { addresses: await get('/mall/address/list') }
  const [items, balance, locations] = await Promise.all([
    productId ? get('/mall/product/get', { id: productId }).then((p) => [p]) : get('/mall/cart/list'),
    get('/mall/point/balance'),
    checkout ? get('/mall/address/list') : [],
  ])
  addressId.value = locations[0]?.id
  return { items, balance, locations }
}, {})
const total = computed(
  () =>
    data.value.items?.reduce(
      (sum: number, p: Row) => sum + p.price * (productId ? quantity.value : p.quantity),
      0,
    ) || 0,
)
const physical = computed(() => data.value.items?.some((v: Row) => v.physical))
function go(n = 1) {
  current.value = n
  reload()
}
function mutate(work: () => Promise<any>, msg = '已保存') {
  if (saving.value) return
  saving.value = true
  act(async () => {
    if ((await work()) === false) throw Error('状态已变化，请刷新')
    await reload()
  }, msg).finally(() => (saving.value = false))
}
function addCategory() {
  mutate(async () => {
    await send('/mall/category/add', { name: category.value })
    category.value = ''
  })
}
function addProduct() {
  mutate(async () => {
    await post('/mall/product/add', product.value)
    product.value = undefined
    current.value = 1
  })
}
function change(p: Row, stock = false) {
  const restock = stock ? Number(prompt('输入追加库存数量')) : 0
  if (stock && (!Number.isInteger(restock) || restock < 1)) return
  if (!stock && !confirm('确认' + (p.onSale ? '下架' : '上架') + '「' + p.name + '」？')) return
  mutate(() => send('/mall/product/update', { id: p.id, onSale: stock ? p.onSale : !p.onSale, restock }))
}
function saveAddress() {
  mutate(async () => {
    await post('/mall/address/add', address.value)
    address.value = undefined
  })
}
function dropAddress(id: any) {
  if (confirm('删除这个收货地址？')) mutate(() => send('/mall/address/delete', { id }), '已删除')
}
function sign() {
  mutate(async () => {
    toast((await post('/mall/point/sign')) ? '签到成功' : '今天已经签到过了')
  }, '')
}
function updateCart(p: Row, n: number) {
  mutate(() => send('/mall/cart/update', { productId: p.id, quantity: n }), n ? '购物车已更新' : '已移除')
}
function clearCart() {
  if (confirm('清空购物车内的全部商品？')) mutate(() => post('/mall/cart/clear'), '已清空')
}
function exchange() {
  if (saving.value) return
  const items = data.value.items.map((p: Row) => [p.id, productId ? quantity.value : p.quantity]).sort()
  const key = 'checkout:' + JSON.stringify([uid, !!productId, items, addressId.value])
  const requestId = sessionStorage.getItem(key) || crypto.randomUUID()
  sessionStorage.setItem(key, requestId)
  saving.value = true
  act(async () => {
    const id = await post('/mall/order/add', {
      requestId,
      fromCart: !productId,
      productId: productId || undefined,
      quantity: productId ? quantity.value : undefined,
      addressId: physical.value ? addressId.value : undefined,
    })
    sessionStorage.removeItem(key)
    await router.replace('/orders/' + id)
    toast('兑换成功')
  }).finally(() => (saving.value = false))
}
</script>
<template>
  <template v-if="list"
    ><div class="toolbar">
      <h1>{{ admin ? '商品与分类' : '积分兑换' }}</h1>
      <button v-if="admin" class="btn" @click="product = { physical: false, stock: 1, price: 1 }">
        新增商品</button
      ><RouterLink v-else to="/cart" class="secondary"><ShoppingCart />购物车</RouterLink>
    </div>
    <section v-if="admin" class="panel mb-5">
      <form class="flex flex-wrap gap-3" @submit.prevent="addCategory">
        <input required maxlength="80" v-model.trim="category" placeholder="新分类名称" /><button
          class="secondary"
          :disabled="saving"
        >
          新增分类
        </button>
      </form>
      <form class="stack mt-6" v-if="product" @submit.prevent="addProduct">
        <label>商品名称<input required v-model.trim="product.name" maxlength="128" /></label>
        <div class="toolbar">
          <label
            >分类<select v-model="product.categoryId" required>
              <option v-for="c in data.categories" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select></label
          ><label>积分单价<input type="number" required min="1" v-model.number="product.price" /></label
          ><label>初始库存<input type="number" required min="0" v-model.number="product.stock" /></label
          ><label class="check"><input type="checkbox" v-model="product.physical" />实物商品</label>
        </div>
        <div class="flex gap-4">
          <button class="btn" :disabled="saving">保存商品</button
          ><button type="button" @click="product = undefined">取消</button>
        </div>
      </form>
    </section>
    <form class="toolbar" @submit.prevent="go()">
      <input v-model.trim="filter.name" type="search" placeholder="搜索商品" /><select
        v-model="filter.categoryId"
        aria-label="商品分类"
        @change="go()"
      >
        <option :value="undefined">全部分类</option>
        <option v-for="c in data.categories" :key="c.id" :value="c.id">{{ c.name }}</option></select
      ><select v-if="admin" v-model="filter.onSale" aria-label="销售状态" @change="go()">
        <option :value="undefined">全部状态</option>
        <option :value="false">已下架</option>
        <option :value="true">在售</option></select
      ><button class="btn">查询</button>
    </form></template
  >
  <State :busy="busy" :error="error" @retry="reload">
    <template v-if="list"
      ><div class="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
        <article v-for="p in data.records" :key="p.id" class="panel stack">
          <div class="product-art" :class="{ physical: p.physical }">
            <Package v-if="p.physical" /><Medal v-else />
          </div>
          <h3 class="break-all">{{ p.name }}</h3>
          <div class="row">
            <strong class="blue">{{ p.price }} 积分</strong
            ><span class="muted">{{ p.physical ? '实物' : '虚拟' }} · 库存 {{ p.stock }}</span>
          </div>
          <template v-if="admin"
            ><span class="muted">#{{ p.id }} · {{ p.onSale ? '在售' : '已下架' }}</span>
            <div class="row">
              <button class="secondary" @click="change(p)">
                {{ p.onSale ? '下架' : '重新上架' }}</button><button
                class="textlink"
                @click="change(p, true)"
              >
                补货
              </button>
            </div></template
          >
          <RouterLink v-else class="btn" :to="'/mall/products/' + p.id">查看商品</RouterLink>
        </article>
      </div>
      <p v-if="!data.records?.length" class="state">暂无商品</p>
      <Pager :current="current" :total="data.total" @change="go"
    /></template>
    <div v-else-if="points" class="split">
      <div class="stack">
        <section class="panel">
          <div class="toolbar">
            <h2>我的积分</h2>
            <button @click="sign" :disabled="saving" class="btn">每日签到</button>
          </div>
          <strong class="metric">{{ data.balance }}</strong>
          <p>连续签到 {{ data.streak }} 天</p>
        </section>
        <section class="panel">
          <h2>积分流水</h2>
          <div class="item row" v-for="v in data.log?.records" :key="v.id">
            <strong>{{ v.bizType }}</strong><span class="muted">{{ date(v.createTime) }}</span
            ><b class="blue">{{ v.amount > 0 ? '+' : '' }}{{ v.amount }}</b>
          </div>
          <p v-if="!data.log?.records.length">暂无流水</p>
          <Pager :total="data.log?.total" :current="current" @change="go" />
        </section>
      </div>
      <section class="panel">
        <h2 class="flex gap-3"><Trophy color="#eca300" />积分排行榜</h2>
        <p v-if="!data.rank?.length">暂无排名</p>
        <RouterLink class="row item" v-for="(v, i) in data.rank" :key="v" :to="'/users/' + v"
          ><b>{{ Number(i) + 1 }}</b
          ><span>{{ idEq(uid, v) ? '我' : '选手 #' + v }}</span></RouterLink
        >
      </section>
    </div>
    <section class="panel" v-else-if="addresses">
      <div class="toolbar">
        <h1>收货地址</h1>
        <button class="btn" @click="address = {}">新增地址</button>
      </div>
      <form v-if="address" class="stack" @submit.prevent="saveAddress">
        <label>收件人<input required v-model.trim="address.contact" maxlength="64" /></label
        ><label>联系电话<input type="tel" required v-model.trim="address.phone" maxlength="32" /></label
        ><label>详细地址<input required v-model.trim="address.address" maxlength="320" /></label>
        <div class="toolbar">
          <button class="btn" :disabled="saving">保存地址</button
          ><button type="button" @click="address = undefined">取消</button>
        </div>
      </form>
      <div class="item row" v-for="a in data.addresses" :key="a.id">
        <div>
          <b>{{ a.contact }} · {{ a.phone }}</b>
          <p>{{ a.address }}</p>
        </div>
        <button class="danger" @click="dropAddress(a.id)">删除</button>
      </div>
      <p v-if="!data.addresses?.length">暂无收货地址</p>
      <button v-if="r.query.back" class="textlink mt-5" @click="router.back()">返回结算</button>
    </section>
    <section v-else class="panel">
      <div class="toolbar">
        <h1>{{ cart ? '购物车' : checkout ? '确认兑换' : '商品详情' }}</h1>
        <span class="chip">可用 {{ data.balance }} 积分</span
        ><button v-if="cart && data.items?.length" @click="clearCart" class="red">清空</button>
      </div>
      <template v-if="data.items?.length"
        ><article v-for="p in data.items" :key="p.id" class="item row">
          <div class="flex items-center gap-4">
            <Gift class="blue" />
            <div>
              <h3>{{ p.name }}</h3>
              <p>
                {{ p.price }} 积分 · {{ p.physical ? '实物' : '虚拟' }} ·
                {{ p.onSale ? '库存 ' + p.stock : '已下架' }}
              </p>
            </div>
          </div>
          <div class="flex items-center gap-4" v-if="cart">
            <button
              class="icon"
              :disabled="p.quantity <= 1 || saving"
              @click="updateCart(p, p.quantity - 1)"
            >
              −</button
            >{{ p.quantity
            }}<button
              class="icon"
              :disabled="p.quantity >= Math.min(99, p.stock) || saving"
              @click="updateCart(p, p.quantity + 1)"
            >
              +</button
            ><button class="red" @click="updateCart(p, 0)">移除</button>
          </div>
          <span v-else-if="checkout">× {{ productId ? quantity : p.quantity }}</span
          ><label v-else
            >兑换数量<input type="number" min="1" :max="Math.min(p.stock, 99)" v-model.number="quantity"
          /></label>
        </article>
        <div class="toolbar mt-6" v-if="checkout && physical">
          <label
            >收货地址<select v-model="addressId">
              <option v-for="a in data.locations" :key="a.id" :value="a.id">
                {{ a.contact }} · {{ a.address }}
              </option>
            </select></label
          ><RouterLink class="textlink" to="/addresses?back=1">管理地址</RouterLink>
        </div>
        <div class="toolbar mt-6">
          <h2>合计 {{ total }} 积分</h2>
          <template v-if="checkout"
            ><span v-if="total > data.balance" class="red">积分不足</span
            ><button
              :disabled="
                saving ||
                total > data.balance ||
                (physical && !addressId) ||
                !Number.isInteger(total) ||
                total <= 0
              "
              class="btn"
              @click="exchange"
            >
              确认兑换
            </button></template
          >
          <button
            class="btn"
            v-else-if="cart"
            :disabled="saving || data.items.some((p: Row) => !p.onSale || p.quantity > p.stock)"
            @click="router.push('/checkout')"
          >
            全部结算
          </button>
          <template v-else
            ><button
              class="secondary"
              :disabled="
                saving ||
                quantity < 1 ||
                !Number.isInteger(quantity) ||
                quantity > Math.min(99, data.items[0].stock)
              "
              @click="updateCart(data.items[0], quantity)"
            >
              加入购物车</button
            ><button
              class="btn"
              :disabled="
                quantity < 1 || !Number.isInteger(quantity) || quantity > Math.min(99, data.items[0].stock)
              "
              @click="router.push({ path: '/checkout', query: { productId, quantity } })"
            >
              立即兑换
            </button></template
          >
        </div></template
      >
      <RouterLink v-else class="textlink" to="/mall">还没有商品，去看看 →</RouterLink>
    </section></State
  >
</template>
<style>
.product-art {
  display: grid;
  place-items: center;
  height: 130px;
  border-radius: 18px;
  background: linear-gradient(135deg, #fff8db, #ffe8a7);
  color: #e69804;
}
.product-art.physical {
  background: linear-gradient(135deg, #dbf1ff, #bcdcff);
  color: var(--blue);
}
.product-art svg {
  width: 72px;
  height: 72px;
  stroke-width: 1.5;
  transform: rotate(-12deg);
}
</style>
