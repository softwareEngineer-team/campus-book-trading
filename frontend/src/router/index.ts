import { createRouter, createWebHistory, START_LOCATION } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import ExploreView from '../views/ExploreView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/pricing-reference',
      meta: { title: '教材定价参考' },
      component: () => import('../views/PricingView.vue'),
    },
    { path: '/', name: 'explore', component: ExploreView, meta: { title: '教材广场' } },
    {
      path: '/listings/:id',
      name: 'listing-detail',
      component: () => import('../views/BookDetailView.vue'),
      meta: { title: '教材详情' },
    },
    {
      path: '/publish',
      name: 'publish',
      component: () => import('../views/PublishView.vue'),
      meta: { title: '发布教材', requiresAuth: true },
    },
    {
      path: '/me/listings/:id/edit', name: 'edit-listing',
      component: () => import('../views/PublishView.vue'), props: true,
      meta: { title: '编辑教材', requiresAuth: true },
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/LoginView.vue'),
      meta: { title: '登录与注册' },
    },
    {
      path: '/me/listings',
      name: 'my-listings',
      component: () => import('../views/MyListingsView.vue'),
      meta: { title: '我的教材', requiresAuth: true },
    },
    {
      path: '/me/reservations',
      name: 'my-reservations',
      component: () => import('../views/ReservationsView.vue'),
      meta: { title: '我的预约', requiresAuth: true },
    },
    {
      path: '/reservations/:id',
      name: 'reservation-detail',
      component: () => import('../views/ReservationsView.vue'),
      meta: { title: '预约详情', requiresAuth: true },
    },
    {
      path: '/me/reports',
      name: 'my-reports',
      component: () => import('../views/WorkspaceView.vue'),
      props: { section: 'reports' },
      meta: { title: '我的举报', requiresAuth: true },
    },
    {
      path: '/reference',
      name: 'reference',
      component: () => import('../views/ReferenceView.vue'),
      meta: { title: '组件与样式参考' },
    },
    {
      path: '/system/status',
      name: 'system-status',
      component: () => import('../views/SystemStatusView.vue'),
      meta: { title: '系统连接检查' },
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('../views/NotFoundView.vue'),
      meta: { title: '页面未找到' },
    },
  ],
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) return { el: to.hash }
    if (to.path !== from.path) return { top: 0 }
  },
})

router.beforeEach(async (to, from) => {
  const auth = useAuthStore()
  if (to.meta.requiresAuth || (from === START_LOCATION && !to.redirectedFrom)) {
    await auth.restore()
  }
  if (to.meta.requiresAuth && !auth.user) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'login' && auth.user) return { name: 'explore' }
})

export function loginDestination(redirect: unknown) {
  if (typeof redirect === 'string' && /^\/(?![\\/])/.test(redirect)) {
    const target = router.resolve(redirect)
    if (target.meta.requiresAuth || target.name === 'listing-detail') return target.fullPath
  }
  return '/'
}

router.afterEach((to) => {
  document.title = `${String(to.meta.title)} · 拾页`
})

export default router
