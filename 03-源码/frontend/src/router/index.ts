import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '@/api/client'

/**
 * 路由表。守卫只做"有没有令牌"的粗筛 ——
 * 令牌是否有效由后端判定（过期会在首次请求时 401，拦截器跳登录）。
 */
const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { public: true, title: '登录' },
    },
    {
      path: '/',
      component: () => import('@/layouts/AppLayout.vue'),
      redirect: '/dashboard',
      children: [
        {
          path: 'dashboard',
          name: 'dashboard',
          component: () => import('@/views/DashboardView.vue'),
          meta: { title: '训练概览' },
        },
        {
          path: 'checkin',
          name: 'checkin',
          component: () => import('@/views/CheckInView.vue'),
          meta: { title: '打卡' },
        },
        {
          path: 'exercises',
          name: 'exercises',
          component: () => import('@/views/ExercisesView.vue'),
          meta: { title: '动作库' },
        },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/dashboard' },
  ],
})

router.beforeEach((to) => {
  if (to.meta.public) return true
  if (!getToken()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

router.afterEach((to) => {
  const title = (to.meta.title as string | undefined) ?? ''
  document.title = title ? `${title} · FitMate` : 'FitMate 教练端'
})

export default router