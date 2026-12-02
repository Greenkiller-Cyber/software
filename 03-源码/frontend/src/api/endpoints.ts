import http from '@/api/client'
import type {
  AuthResult,
  CoachMemberVO,
  Exercise,
  MeInfo,
  MemberSummaryVO,
  NotificationVO,
  PlanVO,
  RecordSetResult,
  SessionVO,
  TemplateVO,
  TonnageSeries,
} from './types'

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
// ---------------------------------------------------------------- 训练计划

/** 生成 4 周计划（已有 ACTIVE 计划时后端返回 409） */
export function generatePlan() {
  return http.post<never, PlanVO>('/v1/plans')
}

/** 当前计划；没有进行中的计划时后端返回 404（silent：由页面展示空态） */
export function fetchCurrentPlan() {
  return http.get<never, PlanVO>('/v1/plans/current', { silent: true })
}

/** 放弃计划（仅自己的 ACTIVE 计划） */
export function abandonPlan(planId: number) {
  return http.post<never, null>(`/v1/plans/${planId}/abandon`)
}

/** 已发布的模板 */
export function fetchTemplates() {
  return http.get<never, TemplateVO[]>('/v1/templates')
}

// ---------------------------------------------------------------- 消息中心

export function fetchNotifications(params: { unreadOnly?: boolean; limit?: number } = {}) {
  return http.get<never, NotificationVO[]>('/v1/notifications', { params })
}

export function fetchUnreadCount() {
  return http.get<never, { count: number }>('/v1/notifications/unread-count')
}

export function markNotificationRead(id: number) {
  return http.post<never, null>(`/v1/notifications/${id}/read`)
}

export function markAllNotificationsRead() {
  return http.post<never, { updated: number }>('/v1/notifications/read-all')
}

// ---------------------------------------------------------------- 教练端

export function fetchCoachMembers() {
  return http.get<never, CoachMemberVO[]>('/v1/coach/members')
}

export function fetchMemberSummary(memberId: number) {
  return http.get<never, MemberSummaryVO>(`/v1/coach/members/${memberId}/summary`)
}