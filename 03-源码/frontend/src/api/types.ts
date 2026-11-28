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