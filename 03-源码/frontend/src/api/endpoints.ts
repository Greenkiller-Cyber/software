import http from '@/api/client'
import type {
  AdminOverviewVO,
  CoachRequestVO,
  MuscleBalanceVO,
  SessionNoteVO,
  BadgeVO,
  CoachCommentVO,
  AuditQueueItemVO,
  AuditTaskVO,
  AuthResult,
  CoachMemberVO,
  CoachOptionVO,
  MyAuthorizationVO,
  CoachQualificationVO,
  TemplateBriefVO,
  WeeklyReportVO,
  Exercise,
  MeInfo,
  MemberSummaryVO,
  NotificationVO,
  PlanProgressVO,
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
/** 带训 / 答疑申请（FR-20） */
export function createCoachRequest(payload: {
  coachId: number
  type: 'TRAINING' | 'QA'
  title: string
  content: string
  preferredDate?: string | null
}) {
  return http.post<CoachRequestVO>('/v1/coach/requests', payload).then((r) => r.data)
}

export function fetchMyCoachRequests() {
  return http.get<CoachRequestVO[]>('/v1/coach/requests/mine').then((r) => r.data)
}

export function fetchCoachRequestInbox() {
  return http.get<CoachRequestVO[]>('/v1/coach/requests/inbox').then((r) => r.data)
}

export function acceptCoachRequest(requestId: number) {
  return http.post<CoachRequestVO>(`/v1/coach/requests/${requestId}/accept`).then((r) => r.data)
}

export function completeCoachRequest(requestId: number, reply: string) {
  return http
    .post<CoachRequestVO>(`/v1/coach/requests/${requestId}/complete`, { reply })
    .then((r) => r.data)
}

export function cancelCoachRequest(requestId: number) {
  return http.post<CoachRequestVO>(`/v1/coach/requests/${requestId}/cancel`).then((r) => r.data)
}

/** 训练笔记（FR-16）：没写过时返回空对象，不抛 404 */
export function fetchSessionNote(sessionId: number) {
  return http.get<SessionNoteVO>(`/v1/sessions/${sessionId}/note`).then((r) => r.data)
}

export function saveSessionNote(
  sessionId: number,
  payload: { note: string | null; photoUrls: string[] },
) {
  return http.put<SessionNoteVO>(`/v1/sessions/${sessionId}/note`, payload).then((r) => r.data)
}

export function uploadSessionPhoto(sessionId: number, file: File) {
  const form = new FormData()
  form.append('file', file)
  return http
    .post<SessionNoteVO>(`/v1/sessions/${sessionId}/photos`, form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    .then((r) => r.data)
}

/** 肌群平衡（FR-22） */
export function fetchMuscleBalance(params: { from?: string; to?: string } = {}) {
  return http
    .get<MuscleBalanceVO>('/v1/stats/muscle-balance', { params })
    .then((r) => r.data)
}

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

// ---------------------------------------------------------------- 会员：我的教练

export function fetchMyAuthorizations() {
  return http.get<never, MyAuthorizationVO[]>('/v1/coach/authorizations')
}

export function fetchCoaches() {
  return http.get<never, CoachOptionVO[]>('/v1/coaches')
}

export function grantAuthorization(coachId: number, scope: 'SUMMARY' | 'DETAIL', validDays: number) {
  return http.post<never, { id: number }>('/v1/coach/authorizations', { coachId, scope, validDays })
}

export function revokeAuthorization(coachId: number) {
  return http.delete<never, null>(`/v1/coach/authorizations/${coachId}`)
}

// ---------------------------------------------------------------- 模板与审核

export function fetchMyTemplates() {
  return http.get<never, TemplateBriefVO[]>('/v1/templates/mine')
}

export function submitTemplate(id: number) {
  return http.post<never, AuditTaskVO>(`/v1/templates/${id}/submit`)
}

/** 计划完成度（FR-12 / FR-23）。 */
export function fetchPlanProgress() {
  return http.get<never, PlanProgressVO>('/v1/plans/current/progress')
}

/** 替换计划内动作（FR-11）：只能同肌群；训练日已练过则 409。 */
export function swapPlanExercise(planId: number, payload: {
  dayIndex: number
  fromExerciseId: number
  toExerciseId: number
}) {
  return http.post<never, PlanVO>(`/v1/plans/${planId}/swap`, payload)
}

/** 教练：给学员的训练 / 计划写点评（403 未授权 / 404 对象不属于该学员 / 409 已评过）。 */
export function createComment(payload: {
  memberId: number
  targetType: 'SESSION' | 'PLAN'
  targetId: number
  rating?: number | null
  content: string
}) {
  return http.post<never, CoachCommentVO>('/v1/coach/comments', payload)
}

/** 教练：自己给某学员写过的点评。 */
export function fetchCoachComments(memberId: number) {
  return http.get<never, CoachCommentVO[]>('/v1/coach/comments', { params: { memberId } })
}

/** 学员：收到的点评。 */
export function fetchMyComments() {
  return http.get<never, CoachCommentVO[]>('/v1/coach/comments/mine')
}

/** 我的徽章：全部定义 + 是否获得 + 进度（未获得的也返回）。 */
export function fetchMyBadges() {
  return http.get<never, BadgeVO[]>('/v1/badges/mine')
}

/** 教练资质：提交后刷新用，驳回时带回理由。 */
export function fetchMyQualification() {
  return http.get<never, CoachQualificationVO>('/v1/coach/qualification')
}

export function submitQualification(payload: {
  certifications: string
  years: number
  intro: string
}) {
  return http.post<never, CoachQualificationVO>('/v1/coach/qualification', payload)
}

/** 管理员手动触发周报批量生成（幂等；缺省为上一周）。 */
export function batchWeeklyReports(weekStart?: string): Promise<{ weekStart: string; weekEnd: string; count: number }> {
  return http.post<never, { weekStart: string; weekEnd: string; count: number }>(
    '/v1/admin/reports/batch',
    null,
    { params: { weekStart } },
  )
}

/** 下架已上架的模板：管理员可下架任意模板，教练只能下架自己的。 */
export function offlineTemplate(id: number) {
  return http.post<never, TemplateBriefVO>(`/v1/templates/${id}/offline`)
}

export function fetchAuditQueue() {
  return http.get<never, AuditQueueItemVO[]>('/v1/audits')
}

export function decideAudit(id: number, pass: boolean, comment: string) {
  return http.post<never, AuditTaskVO>(`/v1/audits/${id}/decision`, { pass, comment })
}

export function fetchAdminOverview() {
  return http.get<never, AdminOverviewVO>('/v1/admin/overview')
}

// ---------------------------------------------------------------- 周报

export function fetchWeeklyReport(weekStart: string) {
  return http.get<never, WeeklyReportVO>(`/v1/reports/weekly/${weekStart}`)
}