import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { clearToken, getToken, setToken } from '@/api/client'
import { fetchMe, login as loginApi } from '@/api/endpoints'
import type { AuthResult, MeInfo } from '@/api/types'

/**
 * 认证状态。
 *
 * 令牌放 sessionStorage（关闭标签页即失效），不放 localStorage：
 * 后者在 XSS 下可被直接读取，且长期驻留。
 */
export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(getToken())
  const user = ref<MeInfo | null>(null)

  const isLoggedIn = computed(() => !!token.value)
  const displayName = computed(() => user.value?.nickname ?? '')
  const roleLabel = computed(() => {
    switch (user.value?.role) {
      case 'COACH':
        return '教练'
      case 'ADMIN':
        return '管理员'
      default:
        return '会员'
    }
  })

  async function login(phone: string, password: string): Promise<AuthResult> {
    const result = await loginApi({ phone, password })
    token.value = result.token
    setToken(result.token)
    user.value = {
      userId: result.userId,
      nickname: result.nickname,
      role: result.role,
      status: 'ACTIVE',
    }
    return result
  }

  /** 刷新页面后令牌还在，但内存里的用户信息没了，需要重新拉一次 */
  async function loadMe(): Promise<void> {
    if (!token.value) return
    try {
      user.value = await fetchMe()
    } catch {
      logout()
    }
  }

  function logout(): void {
    token.value = null
    user.value = null
    clearToken()
  }

  return { token, user, isLoggedIn, displayName, roleLabel, login, loadMe, logout }
})