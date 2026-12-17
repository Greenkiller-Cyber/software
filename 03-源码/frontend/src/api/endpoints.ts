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
  ExerciseSavePayload,
  MeInfo,
  MemberSummaryVO,
  NotificationVO,
  PlanProgressVO,
  PlanVO,
  RecordSetResult,
  SessionVO,
  TemplateCreatePayload,
  TemplateDetailVO,
  TemplateUpdatePayload,
  TemplateVO,
  TonnageSeries,
} from './types'

/**
 * 约定：拦截器已经把 {code,message,data} 拆掉，所以这里一律用 `http.xxx<never, T>`
 * 让返回值直接是 T。**不要**再写 `.then(r => r.data)` —— 那时 r 已经是业务数据本身。
 */

/** 登录 */
export function login(payload: { phone: string; password: string }) {
  return http.post<never, AuthResult>('/v1/auth/login', payload)
}

/** 当前用户 */
export function fetchMe() {
  return http.get<never, MeInfo>('/v1/auth/me')
}

/** 动作列表，可按肌群/器械过滤；管理端传 includeDisabled 看停用项 */
export function fetchExercises(
  params: { muscleGroup?: string; equipment?: string; includeDisabled?: boolean } = {},
) {
  return http.get<never, Exercise[]>('/v1/exercises', { params })
}

/** 管理员：新增动作 */
export function createExercise(payload: ExerciseSavePayload) {
  return http.post<never, Exercise>('/v1/exercises', payload)
}

/** 管理员：修改动作 */
export function updateExercise(id: number, payload: ExerciseSavePayload) {
  return http.put<never, Exercise>(`/v1/exercises/${id}`, payload)
}

/** 管理员：停用动作（不是物理删除，历史计划仍能显示名字） */
export function disableExercise(id: number) {
  return http.delete<never, null>(`/v1/exercises/${id}`)
}

/** 管理员：重新启用动作 */
export function enableExercise(id: number) {
  return http.post<never, null>(`/v1/exercises/${id}/enable`)
}

// ---------------------------------------------------------------- 带训 / 答疑申请

export function createCoachRequest(payload: {
  coachId: number
  type: 'TRAINING' | 'QA'
  title: string
  content: string
  preferredDate?: string | null
}) {
  return http.post<never, CoachRequestVO>('/v1/coach/requests', payload)
}

export function fetchMyCoachRequests() {
  return http.get<never, CoachRequestVO[]>('/v1/coach/requests/mine')
}

export function fetchCoachRequestInbox() {
  return http.get<never, CoachRequestVO[]>('/v1/coach/requests/inbox')
}

export function acceptCoachRequest(requestId: number) {
  return http.post<never, CoachRequestVO>(`/v1/coach/requests/${requestId}/accept`)
}

export function completeCoachRequest(requestId: number, reply: string) {
  return http.post<never, CoachRequestVO>(`/v1/coach/requests/${requestId}/complete`, { reply })
}

export function cancelCoachRequest(requestId: number) {
  return http.post<never, CoachRequestVO>(`/v1/coach/requests/${requestId}/cancel`)
}

/** 训练笔记（FR-16）：没写过时返回空对象，不抛 404 */
export function fetchSessionNote(sessionId: number) {
  return http.get<never, SessionNoteVO>(`/v1/sessions/${sessionId}/note`)
}

export function saveSessionNote(
  sessionId: number,
  payload: { note: string | null; photoUrls: string[] },
) {
  return http.put<never, SessionNoteVO>(`/v1/sessions/${sessionId}/note`, payload)
}

export function uploadSessionPhoto(sessionId: number, file: File) {
  const form = new FormData()
  form.append('file', file)
  return http.post<never, SessionNoteVO>(`/v1/sessions/${sessionId}/photos`, form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

/** 肌群平衡（FR-22） */
export function fetchMuscleBalance(params: { from?: string; to?: string } = {}) {
  return http.get<never, MuscleBalanceVO>('/v1/stats/muscle-balance', { params })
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

/**
 * 生成 4 周计划（已有 ACTIVE 计划时后端返回 409）。
 *
 * @param templateId 会员选的模板。不传则后端按档案目标自动匹配 ——
 *                   传了才是"我选我练"，这也是个性化训练的核心入口。
 */
export function generatePlan(templateId?: number) {
  return http.post<never, PlanVO>('/v1/plans', null, { params: { templateId } })
}

/** 当前计划；没有进行中的计划时后端返回 404（silent：由页面展示空态） */
export function fetchCurrentPlan() {
  return http.get<never, PlanVO>('/v1/plans/current', { silent: true })
}

/** 放弃计划（仅自己的 ACTIVE 计划） */
export function abandonPlan(planId: number) {
  return http.post<never, null>(`/v1/plans/${planId}/abandon`)
}

/** 已发布的模板（会员选模板用） */
export function fetchTemplates() {
  return http.get<never, TemplateVO[]>('/v1/templates')
}

/** 我创建的模板（教练端管理自己的模板，含草稿） */
export function fetchOwnedTemplates() {
  return http.get<never, TemplateVO[]>('/v1/templates/owned')
}

/** 模板详情（含动作清单）：编辑模板前回填 */
export function fetchTemplateDetail(id: number) {
  return http.get<never, TemplateDetailVO>(`/v1/templates/${id}`)
}

/** 教练：新建模板草稿 */
export function createTemplate(payload: TemplateCreatePayload) {
  return http.post<never, TemplateVO>('/v1/templates', payload)
}

/** 教练：修改自己的草稿模板 */
export function updateTemplate(id: number, payload: TemplateUpdatePayload) {
  return http.put<never, TemplateVO>(`/v1/templates/${id}`, payload)
}

/** 教练：删除自己的草稿模板 */
export function deleteTemplate(id: number) {
  return http.delete<never, null>(`/v1/templates/${id}`)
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

// ---------------------------------------------------------------- 模板审核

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
export function swapPlanExercise(
  planId: number,
  payload: { dayIndex: number; fromExerciseId: number; toExerciseId: number },
) {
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
export function batchWeeklyReports(
  weekStart?: string,
): Promise<{ weekStart: string; weekEnd: string; count: number }> {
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