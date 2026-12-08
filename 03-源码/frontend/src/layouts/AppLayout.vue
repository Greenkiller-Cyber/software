<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { fetchUnreadCount } from '@/api/endpoints'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const pageTitle = computed(() => (route.meta.title as string | undefined) ?? '')
const initial = computed(() => auth.displayName.slice(0, 1) || 'F')
const isCoach = computed(() => auth.user?.role === 'COACH')
const unread = ref(0)

/**
 * 导航项按角色过滤：会员看不到"我的学员"，教练看不到"打卡/计划"。
 * 这只是体验层 —— 后端每个接口还会各自校验角色，路由里也只是限制入
 * （ADR-005：前端不承担安全职责）。
 */
const navItems = computed(() =>
  [
    { to: '/dashboard', label: '训练概览', roles: ['MEMBER'], icon: 'chart' },
    { to: '/plan', label: '训练计划', roles: ['MEMBER'], icon: 'calendar' },
    { to: '/checkin', label: '今日打卡', roles: ['MEMBER'], icon: 'check' },
    { to: '/weekly', label: '训练周报', roles: ['MEMBER'], icon: 'chart' },
    { to: '/badges', label: '我的徽章', roles: ['MEMBER'], icon: 'star' },
  { to: '/my-coaches', label: '我的教练', roles: ['MEMBER'], icon: 'users' },
    { to: '/exercises', label: '动作库', roles: ['MEMBER', 'COACH', 'ADMIN'], icon: 'list' },
    { to: '/coach', label: '我的学员', roles: ['COACH'], icon: 'users' },
    { to: '/templates', label: '我的模板', roles: ['COACH', 'ADMIN'], icon: 'list' },
    { to: '/admin', label: '管理后台', roles: ['ADMIN'], icon: 'check' },
    { to: '/notifications', label: '消息中心', roles: ['MEMBER', 'COACH', 'ADMIN'], icon: 'bell' },
  ].filter((item) => !auth.user || item.roles.includes(auth.user.role)),
)

async function refreshUnread() {
  if (!auth.isLoggedIn) return
  try {
    unread.value = (await fetchUnreadCount()).count
  } catch {
    // 未读数只是辅助信息，失败不打扰用户
    unread.value = 0
  }
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确认退出登录？', '提示', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return
  }
  auth.logout()
  await router.replace({ name: 'login' })
}

onMounted(refreshUnread)
// 每次切换页面刷新一次即可；轮询会白白增加请求（真实产品里用 SSE/WebSocket）
watch(() => route.fullPath, refreshUnread)
</script>

<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand__mark">F</span>
        <span class="brand__name">FitMate</span>
      </div>

      <nav class="nav">
        <router-link v-for="item in navItems" :key="item.to" class="nav__item" :to="item.to">
          <span class="nav__icon">
            <svg v-if="item.icon === 'chart'" viewBox="0 0 20 20" width="16" height="16" aria-hidden="true">
              <path d="M3 13h3V7H3v6Zm5.5 3h3V4h-3v12ZM14 13h3V9h-3v4Z" fill="currentColor" />
            </svg>
            <svg v-else-if="item.icon === 'calendar'" viewBox="0 0 20 20" width="16" height="16" aria-hidden="true">
              <path
                d="M5 3h1.5v1.5h7V3H15v1.5h1.5V17H3.5V4.5H5V3Zm0 4v8.5h10V7H5Zm2 2h2.5v2.5H7V9Z"
                fill="currentColor"
              />
            </svg>
            <svg v-else-if="item.icon === 'check'" viewBox="0 0 20 20" width="16" height="16" aria-hidden="true">
              <path d="M8.2 13.4 5.1 10.3l1.2-1.2 1.9 1.9 5.5-5.5 1.2 1.2-6.7 6.7Z" fill="currentColor" />
            </svg>
            <svg v-else-if="item.icon === 'list'" viewBox="0 0 20 20" width="16" height="16" aria-hidden="true">
              <path
                d="M3 11h2V9H3v2Zm3 2h2V7H6v6Zm4 2h2V5h-2v10Zm4-2h2V7h-2v6Zm3-2h2V9h-2v2Z"
                fill="currentColor"
              />
            </svg>
            <svg v-else-if="item.icon === 'star'" viewBox="0 0 20 20" width="16" height="16" aria-hidden="true">
            <path d="M10 2.6l2.3 4.7 5.2.8-3.8 3.7.9 5.2-4.6-2.4-4.6 2.4.9-5.2L2.5 8.1l5.2-.8L10 2.6Z"
                  fill="none" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round" />
          </svg>
          <svg v-else-if="item.icon === 'users'" viewBox="0 0 20 20" width="16" height="16" aria-hidden="true">
              <path
                d="M7 9a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5Zm7 0a2 2 0 1 0 0-4 2 2 0 0 0 0 4ZM2 15c0-2.2 2.2-4 5-4s5 1.8 5 4v1H2v-1Zm11.2-2.6c2 .5 3.3 1.9 3.3 3.6v1h-4v-1c0-1.3-.5-2.4-1.3-3.2.6-.2 1.2-.3 2-.4Z"
                fill="currentColor"
              />
            </svg>
            <svg v-else viewBox="0 0 20 20" width="16" height="16" aria-hidden="true">
              <path
                d="M10 2a5 5 0 0 0-5 5v3.2L3.6 13h12.8L15 10.2V7a5 5 0 0 0-5-5Zm0 16a2 2 0 0 0 2-2H8a2 2 0 0 0 2 2Z"
                fill="currentColor"
              />
            </svg>
          </span>
          <span>{{ item.label }}</span>
          <span v-if="item.to === '/notifications' && unread > 0" class="nav__badge">
            {{ unread > 99 ? '99+' : unread }}
          </span>
        </router-link>
      </nav>

      <div class="sidebar__foot">v0.1 · {{ isCoach ? '教练端' : '会员端' }}</div>
    </aside>

    <div class="main">
      <header class="header">
        <h1 class="header__title">{{ pageTitle }}</h1>
        <div class="header__right">
          <div class="user">
            <span class="user__avatar">{{ initial }}</span>
            <span class="user__meta">
              <span class="user__name">{{ auth.displayName || '—' }}</span>
              <span class="user__role">{{ auth.roleLabel }}</span>
            </span>
          </div>
          <el-button text type="primary" @click="handleLogout">退出</el-button>
        </div>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<style scoped>
.layout {
  display: flex;
  min-height: 100%;
}

.sidebar {
  display: flex;
  flex-direction: column;
  width: 208px;
  flex-shrink: 0;
  padding: 18px 12px;
  background: #fff;
  border-right: 1px solid var(--fm-border);
}

.brand {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 8px 18px;
}

.brand__mark {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: 8px;
  background: var(--fm-primary);
  color: #fff;
  font-weight: 700;
}

.brand__name {
  font-size: 16px;
  font-weight: 650;
  letter-spacing: 0.2px;
}

.nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.nav__item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 10px;
  border-radius: 8px;
  color: var(--fm-text-secondary);
  text-decoration: none;
  transition: background 0.15s, color 0.15s;
}

.nav__icon {
  display: inline-flex;
}

.nav__item:hover {
  background: #f2f5fa;
  color: var(--fm-text);
}

.nav__item.router-link-active {
  background: var(--fm-primary-soft);
  color: var(--fm-primary);
  font-weight: 600;
}

.nav__badge {
  margin-left: auto;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: #f04438;
  color: #fff;
  font-size: 11px;
  line-height: 18px;
  text-align: center;
  font-weight: 600;
}

.sidebar__foot {
  margin-top: auto;
  padding: 12px 10px 0;
  font-size: 12px;
  color: #a4adbb;
}

.main {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  padding: 0 24px;
  background: #fff;
  border-bottom: 1px solid var(--fm-border);
}

.header__title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.header__right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user__avatar {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: #eef3ff;
  color: var(--fm-primary);
  font-weight: 600;
}

.user__meta {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.user__name {
  font-size: 13px;
  font-weight: 600;
}

.user__role {
  font-size: 12px;
  color: var(--fm-text-secondary);
}

.header__role-tag {
  display: none;
}

.content {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}
</style>
