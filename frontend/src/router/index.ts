import { createRouter, createWebHistory } from 'vue-router'
import { ApiError, get } from '../api/http'
import ExploreView from '../views/ExploreView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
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
      meta: { title: '发布教材', listingAuth: true },
    },
    {
      path: '/me/listings/:id/edit',
      name: 'edit-listing',
      component: () => import('../views/PublishView.vue'),
      props: true,
      meta: { title: '编辑教材', listingAuth: true },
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
      meta: { title: '我的教材', listingAuth: true },
    },
    {
      path: '/me/reservations',
      name: 'my-reservations',
      component: () => import('../views/WorkspaceView.vue'),
      props: { section: 'reservations' },
      meta: { title: '我的预约' },
    },
    {
      path: '/me/reports',
      name: 'my-reports',
      component: () => import('../views/WorkspaceView.vue'),
      props: { section: 'reports' },
      meta: { title: '我的举报' },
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

router.beforeEach(async (to) => {
  if (!to.meta.listingAuth) return
  try {
    await get('/auth/me')
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return { name: 'login', query: { redirect: to.fullPath } }
    }
  }
})

router.afterEach((to) => {
  document.title = `${String(to.meta.title || '校园二手教材')} · 拾页`
})

export default router
