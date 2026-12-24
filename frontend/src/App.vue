<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowUpRight,
  Menu,
  X,
  Bell,
  ChevronDown,
  LogOut,
  LayoutDashboard,
  ListChecks,
  UserRound,
  Settings,
  ShoppingBag,
  Home,
  Users,
  BookOpen,
  MessagesSquare,
  Package,
  ClipboardList,
  Zap,
  Coins,
  ShoppingCart,
  MapPin,
} from 'lucide-vue-next'
import Logo from './components/Logo.vue'
import { useSession } from './stores/session'
import { notice, failure, nameOf, act } from './api'
const s = useSession(),
  r = useRoute(),
  router = useRouter()
const admin = computed(() => r.path.startsWith('/admin'))
const menu = ref(false),
  mobile = ref(false)
const links = [
  ['/', '首页'],
  ['/problems', '题库'],
  ['/community', '社区'],
  ['/mall', '积分商城'],
  ['/points', '排行榜'],
]
const account = [
  ['/me', '个人中心', UserRound],
  ['/submissions', '提交记录', ListChecks],
  ['/orders', '我的订单', ShoppingBag],
  ['/settings', '编辑资料', Settings],
] as const
const management = [
  ['/admin', '运营概览', Home],
  ['/admin/users', '用户管理', Users],
  ['/admin/questions', '题库管理', BookOpen],
  ['/admin/community', '社区审核', MessagesSquare],
  ['/admin/products', '商品与分类', Package],
  ['/admin/orders', '订单管理', ClipboardList],
  ['/admin/seckill', '秒杀活动', Zap],
] as const
const mall = [
  ['/mall', '积分商城', ShoppingBag],
  ['/points', '我的积分', Coins],
  ['/mall/seckill', '限时秒杀', Zap],
  ['/cart', '购物车', ShoppingCart],
  ['/addresses', '收货地址', MapPin],
  ['/orders', '我的订单', ClipboardList],
] as const
function closeMenus() {
  menu.value = false
  mobile.value = false
}
watch(() => r.fullPath, closeMenus)
async function logout() {
  await act(async () => {
    await s.logout()
    await router.replace('/')
  })
}
</script>
<template>
  <div
    @click="menu = false"
    @keydown.esc="closeMenus"
    class="shell"
  >
    <header class="top">
      <div class="bar">
        <Logo /><span class="series">{{ admin ? '管理后台' : 'OLYMPIC SERIES' }}</span>
        <nav :class="{ mobile }">
          <RouterLink v-for="[url, title] in links" :to="url" :key="url">{{ title }}</RouterLink>
        </nav>
        <div class="flex items-center gap-3 ml-auto">
          <template v-if="s.user">
            <RouterLink class="icon notification" aria-label="消息中心" to="/messages"
              ><Bell /><b v-if="s.unread">{{ s.unread }}</b></RouterLink
            >
            <div class="relative">
              <button class="flex items-center gap-1" aria-label="账号菜单" @click.stop="menu = !menu">
                <i class="avatar">{{ nameOf(s.user)[0] }}</i><ChevronDown :size="16" />
              </button>
              <div v-if="menu" class="dropdown">
                <strong>{{ nameOf(s.user) }}</strong>
                <RouterLink v-if="s.admin" to="/admin"><LayoutDashboard />管理后台</RouterLink>
                <RouterLink v-for="[url, title, icon] in account" :to="url" :key="url"
                  ><component :is="icon" />{{ title }}</RouterLink
                ><button @click="logout"><LogOut />退出登录</button>
              </div>
            </div></template
          >
          <template v-else
            ><RouterLink class="login-link" to="/login">登录</RouterLink
            ><RouterLink to="/register" class="btn">免费注册 <ArrowUpRight :size="17" /></RouterLink
          ></template>
          <button class="burger icon" aria-label="切换导航" @click="mobile = !mobile">
            <X v-if="mobile" /><Menu v-else />
          </button>
        </div>
      </div>
    </header>
    <div class="toast" role="status" :class="{ bad: failure }" v-if="notice">{{ notice }}</div>
    <div :class="{ 'admin-layout': admin }">
      <aside v-if="admin" class="rail">
        <small>MANAGEMENT</small
        ><RouterLink v-for="[url, title, icon] in management" :to="url" :key="url"
          ><component :is="icon" />{{ title }}</RouterLink
        >
      </aside>
      <main :class="r.path === '/' ? 'landing' : 'wrap'">
        <div class="tabs shopnav" v-if="!admin && mall.some(([url]) => r.path.startsWith(url))">
          <RouterLink v-for="[url, title, icon] in mall" :to="url" :key="url"
            ><component :is="icon" />{{ title }}</RouterLink
          >
        </div>
        <RouterView :key="r.fullPath + (r.path === '/' ? s.user?.id || 'guest' : '')" />
      </main>
    </div>
  </div>
</template>
