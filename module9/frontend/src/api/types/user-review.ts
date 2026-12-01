import type { UserRole } from '@/constants/roles'

export interface UserReviewItem {
  id: number
  username: string
  realName: string
  email: string
  phone: string
  role: UserRole
  department: string
  status: 'pending' | 'active' | 'disabled'
  createdAt: string
}

export interface SubmitUserReviewParams {
  userId: number
  action: 'approve' | 'reject'
  comment?: string
}
