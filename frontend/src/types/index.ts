export type Id = string | number
export type Row = Record<string, any>
export interface User {
  id: Id
  userRole: string
  userName?: string
  userAvatar?: string
  userProfile?: string
}
export interface Page<T = Row> {
  records: T[]
  total: number
  current: number
  size: number
}
export interface Result<T> {
  code: number
  data: T
  message: string
}
export interface Submission {
  id: Id
  questionId: Id
  language: string
  status: number
  code?: string
  judgeInfo?: { message?: string; time?: number; memory?: number }
  createTime: string
}
