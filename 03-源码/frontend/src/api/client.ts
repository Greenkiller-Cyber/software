import axios, { type AxiosInstance, type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResult } from './types'

/**
 * 统一请求封装。
 *
 * 三件事只做一次，避免每个页面各写一套：
 * 1. 附带 Bearer 令牌；
 * 2. 拆掉 {code,message,data} 外壳，页面只拿到 data；
 * 3. 401 统一跳登录（令牌过期或伪造），其余错误弹提示。
 *
 * 注意：**权限判断不在这里**。前端隐藏按钮只是体验，
 * 真正的越权拦截在后端 application 层（ADR-005）。
 */
const http: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 10000,
})

const TOKEN_KEY = 'fitmate.token'

declare module 'axios' {
  export interface AxiosRequestConfig {
    /**
     * 预期内的失败不弹全局提示。
     * 典型场景：`GET /plans/current` 在没有计划时返回 404 —— 这是正常状态，
     * 页面自己有「还没有计划」的空态，再弹一个红色错误框只会让人以为接口坏了。
     */
    silent?: boolean
  }
}

export function getToken(): string | null {
  return sessionStorage.getItem(TOKEN_KEY)
}

export function setToken(token: string): void {
  sessionStorage.setItem(TOKEN_KEY, token)
}

export function clearToken(): void {
  sessionStorage.removeItem(TOKEN_KEY)
}

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response: AxiosResponse<ApiResult<unknown>>) => {
    const body = response.data
    // 后端业务码 0 表示成功；非 0 一律按失败处理
    if (body && typeof body.code === 'number' && body.code !== 0) {
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message))
    }
    return body.data as never
  },
  (error) => {
    const status = error.response?.status
    const message = error.response?.data?.message
    if (status === 401) {
      clearToken()
      // 用 location 而不是 router：拦截器里拿不到 router 实例，避免循环依赖
      if (!location.pathname.startsWith('/login')) {
        location.replace(`/login?redirect=${encodeURIComponent(location.pathname)}`)
      }
    } else if (error.config?.silent) {
      // 调用方明确要求静默：只把错误抛回去，由页面自己决定空态怎么展示
    } else if (status === 403) {
      ElMessage.error(message || '没有权限执行该操作')
    } else if (message) {
      ElMessage.error(message)
    } else {
      ElMessage.error('网络异常，请稍后重试')
    }
    return Promise.reject(error)
  },
)

export default http