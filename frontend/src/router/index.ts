import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useSession } from '@/stores/session'
const view = import.meta.glob('../views/*.vue')
const routes: RouteRecordRaw[] = []
function group(file: string, paths: string[], requiresLogin = true) {
  for (const path of paths)
    routes.push({ path, component: view['../views/' + file + '.vue'] as any, meta: { requiresLogin } })
}
group('Home', ['/'], false)
group('Auth', ['/login', '/register'], false)
group('Problems', ['/problems'], false)
group('Solve', ['/problems/:id'], false)
group('Submissions', ['/submissions'])
group('Profile', ['/users/:id', '/me', '/settings', '/messages'])
group('Forum', [
  '/community',
  '/community/new',
  '/community/:id',
  '/community/:id/edit',
  '/admin/community',
])
group('Mall', [
  '/mall',
  '/mall/products/:id',
  '/cart',
  '/addresses',
  '/checkout',
  '/points',
  '/admin/products',
])
group('Orders', ['/orders', '/orders/:id', '/admin/orders', '/admin/orders/:id'])
group('Sale', ['/mall/seckill', '/admin/seckill'])
group('Admin', ['/admin', '/admin/users', '/admin/questions', '/admin/questions/:id'])
group('Error', ['/forbidden', '/:pathMatch(.*)*'], false)
const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, saved) {
    return saved || { top: 0 }
  },
})
router.beforeEach(async (to) => {
  const s = useSession()
  if (!s.ready) await s.restore()
  if (to.meta.requiresLogin && !s.user) return { path: '/login', query: { next: to.fullPath } }
  if (to.path.startsWith('/admin') && !s.admin) return '/forbidden'
  if (s.user && ['/login', '/register'].includes(to.path)) return '/me'
})
export default router
