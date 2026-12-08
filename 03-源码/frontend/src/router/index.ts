import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '@/api/client'
import { useAuthStore } from '@/stores/auth'

/**
 * 路由表。守卫分两步：
 * 1. 没有令牌 → 去登录（粗筛；令牌是否有效由后端定，过期会在首次请求时 401）；
 * 2. 有令牌但页面限定了角色 → 不匹配时送回该角色的首页。
 *
 * 注意：**前端角色限制只是体验**。真正的越权拦截在后端 application 层，
 * 隐藏入口不等于安全（见 ADR-005）。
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
      redirect: () => ({ name: homeOf(useAuthStore().user?.role) }),
      children: [
        {
          path: 'dashboard',
          name: 'dashboard',
          component: () => import('@/views/DashboardView.vue'),
          meta: { title: '训练概览', roles: ['MEMBER'] },
        },
        {
          path: 'plan',
          name: 'plan',
          component: () => import('@/views/PlanView.vue'),
          meta: { title: '训练计划', roles: ['MEMBER'] },
        },
        {
          path: 'checkin',
          name: 'checkin',
          component: () => import('@/views/CheckInView.vue'),
          meta: { title: '打卡', roles: ['MEMBER'] },
        },
        {
          path: 'exercises',
          name: 'exercises',
          component: () => import('@/views/ExercisesView.vue'),
          meta: { title: '动作库' },
        },
        {
          path: 'notifications',
          name: 'notifications',
          component: () => import('@/views/NotificationsView.vue'),
          meta: { title: '消息中心' },
        },
        {
          path: 'coach',
          name: 'coach',
          component: () => import('@/views/CoachView.vue'),
          meta: { title: '我的学员', roles: ['COACH'] },
        },
        {
          path: 'weekly',
          name: 'weekly',
          component: () => import('@/views/WeeklyReportView.vue'),
          meta: { title: '训练周报', roles: ['MEMBER'] },
        },
        {
          path: 'badges',
          name: 'badges',
          component: () => import('@/views/BadgesView.vue'),
          meta: { title: '我的徽章', roles: ['MEMBER'] },
        },
        {
          path: 'my-coaches',
          name: 'my-coaches',
          component: () => import('@/views/MyCoachesView.vue'),
          meta: { title: '我的教练', roles: ['MEMBER'] },
        },
        {
          path: 'templates',
          name: 'templates',
          component: () => import('@/views/TemplatesView.vue'),
          meta: { title: '我的模板', roles: ['COACH', 'ADMIN'] },
        },
        {
          path: 'admin',
          name: 'admin',
          component: () => import('@/views/AdminView.vue'),
          meta: { title: '管理后台', roles: ['ADMIN'] },
        },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

/** 角色首页：每个角色落在自己真正能用的第一个页面，而不是统一的概览 */
function homeOf(role?: string): 'coach' | 'dashboard' | 'admin' {
  if (role === 'COACH') return 'coach'
  if (role === 'ADMIN') return 'admin'
  return 'dashboard'
}

router.beforeEach(async (to) => {
  if (to.meta.public) return true
  if (!getToken()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  const auth = useAuthStore()
  // 刷新页面后内存里的用户信息为空，必须先拉一次才能判角色
  if (!auth.user) {
    await auth.loadMe()
    if (!auth.user) {
      return { name: 'login', query: { redirect: to.fullPath } }
    }
  }

  const roles = to.meta.roles as string[] | undefined
  if (roles && !roles.includes(auth.user.role)) {
    return { name: homeOf(auth.user.role) }
  }
  return true
})

router.afterEach((to) => {
  const title = (to.meta.title as string | undefined) ?? ''
  document.title = title ? `${title} · FitMate` : 'FitMate 教练端'
})

export default router
