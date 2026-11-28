import http from '@/api/client'
import type { AuthResult, Exercise, MeInfo, RecordSetResult, SessionVO, TonnageSeries } from './types'

/** 登录 */
export function login(payload: { phone: string; password: string }) {
  return http.post<never, AuthResult>('/v1/auth/login', payload)
}

/** 当前用户 */
export function fetchMe() {
  return http.get<never, MeInfo>('/v1/auth/me')
}

/** 动作列表，可按肌群/器械过滤 */
export function fetchExercises(params: { muscleGroup?: string; equipment?: string } = {}) {
  return http.get<never, Exercise[]>('/v1/exercises', { params })
}

/** 开始训练会话 */
export function startSession(planDayId?: number) {
  return http.post<never, SessionVO>('/v1/sessions', null, { params: { planDayId } })
}

/** 记录一组 */
export function recordSet(
  sessionId: number,
  payload: {
    exerciseId: number
    setIndex: number
    weightKg: number
    reps: number
    rpe?: number | null
    clientToken: string
  },
) {
  return http.post<never, RecordSetResult>(`/v1/sessions/${sessionId}/sets`, payload)
}

/** 结束会话 */
export function finishSession(sessionId: number) {
  return http.post<never, SessionVO>(`/v1/sessions/${sessionId}/finish`)
}

/** 容量曲线 */
export function fetchTonnage(from: string, to: string) {
  return http.get<never, TonnageSeries>('/v1/stats/tonnage', { params: { from, to } })
}