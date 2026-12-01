import type { UserRole } from '@/constants/roles'

export interface UserInfo {
  id: number
  username: string
  realName: string
  email: string
  phone: string
  avatar?: string
  role: UserRole
  department: string
  studentId?: string
  grade?: number
  bookingPermission?: boolean
  creditScore: number
  status: 'pending' | 'active' | 'disabled'
  createdAt: string
  permissions?: string[]
}

export interface LoginParams {
  username: string
  password: string
}

export interface LoginResult {
  accessToken: string
  refreshToken: string
  user: UserInfo
}

export interface RegisterParams {
  username: string
  password: string
  realName: string
  email: string
  phone: string
  role: Exclude<UserRole, 'admin'>
  department: string
  studentId?: string
  grade?: number
}

export interface CreditRecord {
  id: number
  userId: number
  change: number
  reason: string
  createdAt: string
}
