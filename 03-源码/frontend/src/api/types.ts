/** 后端统一响应体，与 com.fitmate.common.Result 对应 */
export interface ApiResult<T> {
  code: number
  message: string
  data: T
}

/** 登录/注册返回，与 AuthResult 对应 */
export interface AuthResult {
  token: string
  expiresInSeconds: number
  userId: number
  nickname: string
  role: 'MEMBER' | 'COACH' | 'ADMIN'
}

/** 当前用户，与 MeVO 对应 */
export interface MeInfo {
  userId: number
  nickname: string
  role: 'MEMBER' | 'COACH' | 'ADMIN'
  status: 'ACTIVE' | 'DISABLED'
}

/** 动作，与 ExerciseVO 对应 */
/** 带训 / 答疑申请（FR-20） */
export interface CoachRequestVO {
  id: number
  memberId: number
  coachId: number
  type: 'TRAINING' | 'QA'
  typeLabel: string
  title: string
  content: string
  preferredDate: string | null
  status: 'PENDING' | 'ACCEPTED' | 'COMPLETED' | 'CANCELLED'
  statusLabel: string
  reply: string | null
  decidedAt: string | null
  finishedAt: string | null
  createdAt: string
}

/** 训练笔记与照片（FR-16） */
export interface SessionNoteVO {
  sessionId: number
  note: string | null
  photoUrls: string[]
  createdAt: string | null
  updatedAt: string | null
}

/** 肌群平衡（FR-22） */
export interface MuscleBalanceGroup {
  muscle: string
  label: string
  sets: number
  tonnage: number
  share: number
  level: 'UNDER' | 'BALANCED' | 'OVER' | 'NO_DATA'
  reason: string
}

export interface MuscleBalanceVO {
  from: string
  to: string
  totalSets: number
  totalTonnage: number
  balanceIndex: number | null
  groups: MuscleBalanceGroup[]
  advice: string[]
  baseline: string
}

export interface Exercise {
  id: number
  name: string
  muscleGroup: string
  muscleGroupLabel: string
  equipment: string
  equipmentLabel: string
  /** 难度 1–4，1 = 入门 */
  difficulty: number
  tips: string | null
  /** 示范素材地址（图片/GIF/短视频），可空 —— FR-06 */
  demoUrl: string | null
  /** 是否启用：管理端据此显示「停用 / 启用」按钮 */
  enabled: boolean
}

export type SessionStatus = 'ONGOING' | 'FINISHED'

/** 训练会话，与 SessionVO 对应 */
export interface SessionVO {
  id: number
  planDayId: number | null
  status: SessionStatus
  startedAt: string
  finishedAt: string | null
  durationSec: number | null
}

/** 记录一组的结果，与 RecordSetResult 对应 */
export interface RecordSetResult {
  setRecordId: number
  duplicated: boolean
  tonnage: number
}

/** 容量曲线的一个点 */
export interface TonnagePoint {
  statDate: string
  tonnage: number
  sets: number
}

/** 容量曲线，与 StatsQueryService.TonnageSeries 对应 */
export interface TonnageSeries {
  from: string
  to: string
  total: number
  totalSets: number
  points: TonnagePoint[]
}

/** 一次已在本地记录、但可能尚未提交成功的组（离线重试用） */
export interface PendingSet {
  clientToken: string
  exerciseId: number
  exerciseName: string
  setIndex: number
  weightKg: number
  reps: number
  rpe: number | null
}
/** 计划状态，与 plan/domain/PlanStatus 对应 */
export type PlanStatus = 'DRAFT' | 'ACTIVE' | 'COMPLETED' | 'ABORTED'

/** 计划里的一个动作项（来自生成时的快照） */
export interface PlanItemVO {
  exerciseId: number
  name: string
  sets: number
  reps: number
  restSec: number
}

/** 计划里的一个训练日 */
export interface PlanDayVO {
  /** 训练日 ID：开始训练时作为 planDayId 传给 POST /sessions（缺了它就只能自由训练） */
  id: number
  weekIndex: number
  dayIndex: number
  planDate: string
  focus: string
  status: string
  items: PlanItemVO[]
}

/** 计划，与 PlanVO 对应 */
export interface PlanVO {
  id: number
  goal: string
  status: PlanStatus
  startDate: string
  totalWeeks: number
  currentWeek: number
  days: PlanDayVO[]
  /** 来源模板名（模板被删或未记录时为空） */
  templateName: string | null
}

/** 计划完成度（FR-12 / FR-23）：完成率与时间进度分开给，前端不做"是否落后"的推断 */
export interface PlanProgressVO {
  planId: number
  totalWeeks: number
  currentWeek: number
  planned: number
  done: number
  skipped: number
  /** 百分比 0–100；planned 为 0 时为 null */
  completionRate: number | null
  /** 时间进度：已过去天数 / 计划总天数，用来对照"进度是否落后" */
  elapsedRate: number
  weeks: WeekProgress[]
}

export interface WeekProgress {
  weekIndex: number
  planned: number
  done: number
  rate: number | null
  state: 'NOT_STARTED' | 'ONGOING' | 'FINISHED'
}

/** 模板，与 TemplateVO 对应（会员选模板 / 教练管模板共用） */
export interface TemplateVO {
  id: number
  name: string
  /** 一句话简介：适合谁、怎么练。教练建模板时填，会员据此判断 */
  description: string | null
  goal: string
  goalLabel: string
  daysPerWeek: number
  ownerId: number
  /** 教练名字：会员需要知道这套计划是谁出的 */
  ownerName: string
  status: 'DRAFT' | 'PENDING' | 'APPROVED' | 'REJECTED' | 'PUBLISHED' | 'OFFLINE'
  itemCount: number
  version: number
  /** 后端算的"能否提交审核"：DRAFT / REJECTED 为 true */
  submittable: boolean
}

/** 模板详情（编辑回填用），与 TemplateDetailVO 对应 */
export interface TemplateDetailVO {
  template: TemplateVO
  items: TemplateItemPayload[]
}

/** 动作项入参：教练建/改模板时随表单提交 */
export interface TemplateItemPayload {
  dayIndex: number
  orderNo: number
  exerciseId: number
  sets: number
  reps: number
  restSec: number
}

/** 新建模板入参 */
export interface TemplateCreatePayload {
  name: string
  description?: string | null
  goal: string
  daysPerWeek: number
  items: TemplateItemPayload[]
}

/** 修改模板入参（目标不可改） */
export interface TemplateUpdatePayload {
  name: string
  description?: string | null
  daysPerWeek: number
  items: TemplateItemPayload[]
}

/** 动作库管理入参（新增与修改共用） */
export interface ExerciseSavePayload {
  name: string
  muscleGroup: string
  equipment: string
  difficulty: number
  demoUrl?: string | null
  tips?: string | null
}

/** 通知，与 NotificationVO 对应 */
export interface NotificationVO {
  id: number
  type: string
  title: string
  message: string | null
  read: boolean
  readAt: string | null
  createdAt: string
}

/** 教练的学员，与 CoachMemberVO 对应 */
export interface CoachMemberVO {
  memberId: number
  nickname: string
  scope: 'SUMMARY' | 'DETAIL'
  expireAt: string
  lastTrainDate: string | null
  tonnage7d: number
}

/** 学员摘要，与 MemberSummaryVO 对应；SUMMARY 授权时 points 为 null */
export interface MemberSummaryVO {
  memberId: number
  scope: 'SUMMARY' | 'DETAIL'
  from: string
  to: string
  totalTonnage: number
  totalSets: number
  trainedDays: number
  points: TonnagePoint[] | null
}
// ---------------------------------------------------------------- 授权 / 审核 / 周报

/** 会员给出的授权，与 MyAuthorizationVO 对应 */
export interface MyAuthorizationVO {
  id: number
  coachId: number
  coachName: string
  scope: 'SUMMARY' | 'DETAIL'
  expireAt: string
  status: 'ACTIVE' | 'REVOKED' | 'EXPIRED'
  valid: boolean
}

/** 可授权教练，与 CoachOptionVO 对应 */
export interface CoachOptionVO {
  coachId: number
  realName: string
  years: number
  intro: string | null
}

/** 教练点评，与 CoachCommentVO 对应 */
export interface CoachCommentVO {
  id: number
  coachId: number
  coachName: string | null
  memberId: number
  memberName: string | null
  targetType: 'SESSION' | 'PLAN'
  targetLabel: string
  targetId: number
  rating: number | null
  content: string
  createdAt: string
}

/** 徽章，与 BadgeVO 对应 */
export interface BadgeVO {
  code: string
  name: string
  conditionDesc: string | null
  iconUrl: string | null
  earned: boolean
  earnedAt: string | null
  current: number
  target: number
  unit: string
  ruleAvailable: boolean
}

/** 教练资质，与 CoachQualificationVO 对应 */
export interface CoachQualificationVO {
  coachId: number
  realName: string
  status: 'PENDING' | 'ACTIVE' | 'REJECTED' | 'SUSPENDED'
  certifications: string | null
  years: number
  intro: string | null
  canSubmit: boolean
  reviewComment: string | null
  reviewedAt: string | null
}

/** 我的模板，与 TemplateBriefVO 对应 */
export interface TemplateBriefVO {
  id: number
  name: string
  goal: string
  daysPerWeek: number
  status: 'DRAFT' | 'PENDING' | 'APPROVED' | 'REJECTED' | 'PUBLISHED' | 'OFFLINE'
  version: number
  submittable: boolean
}

/** 待审队列项，与 AuditQueueItemVO 对应 */
export interface AuditQueueItemVO {
  taskId: number
  targetType: string
  targetId: number
  title: string
  subtitle: string
  version: number | null
  submittedAt: string
  status: string
  comment: string | null
  decidedAt: string | null
}

/** 审核结果，与 AuditTaskVO 对应 */
export interface AuditTaskVO {
  id: number
  targetType: string
  targetId: number
  status: 'PENDING' | 'APPROVED' | 'REJECTED'
  submittedAt: string
  comment: string | null
  decidedAt: string | null
}

/** 运营看板，与 AdminOverviewVO 对应 */
export interface AdminOverviewVO {
  memberCount: number
  coachCount: number
  pendingAuditCount: number
  publishedTemplates: number
  totalSessions: number
  totalSets: number
  totalTonnage: number
  notificationCount: number
}

/** 肌群占比，与 MuscleShare 对应 */
export interface MuscleShare {
  muscle: string
  tonnage: number
  sets: number
}

/** 周报，与 WeeklyReportVO 对应 */
export interface WeeklyReportVO {
  weekStart: string
  weekEnd: string
  totalTonnage: number
  totalSets: number
  trainingDays: number
  bestDate: string | null
  bestTonnage: number
  plannedDays: number
  doneDays: number
  completionRate: number | null
  prevTonnage: number
  tonnageDelta: number
  muscles: MuscleShare[]
  advice: string[]
  finalWeek: boolean
  generatedAt: string
}