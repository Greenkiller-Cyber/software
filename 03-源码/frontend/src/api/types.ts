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
export interface Exercise {
  id: number
  name: string
  muscleGroup: string
  muscleGroupLabel: string
  equipment: string
  equipmentLabel: string
  tips: string | null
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
}

/** 模板，与 TemplateVO 对应 */
export interface TemplateVO {
  id: number
  name: string
  goal: string
  daysPerWeek: number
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