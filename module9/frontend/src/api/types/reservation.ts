export type ReservationStatus = 'pending' | 'approved' | 'rejected' | 'cancelled' | 'completed' | 'in-use'
export type ReservationSourceType = 'student' | 'teacher' | 'external' | 'teaching' | 'shared'

export interface Reservation {
  id: number
  userId: number
  userName: string
  applicantNo?: string
  applicantGrade?: number
  applicantRole?: string
  labId?: number
  sourceType?: ReservationSourceType
  courseName?: string
  courseTeacher?: string
  weekNo?: number
  equipmentId?: number
  equipmentName?: string
  labName: string
  date: string
  startTime: string
  endTime: string
  purpose: string
  participants: number
  remark?: string
  advisor?: string
  equipmentRequirement?: string
  status: ReservationStatus
  reviewerId?: number
  reviewerName?: string
  reviewComment?: string
  createdAt: string
  updatedAt: string
}

export interface ReservationCreateParams {
  labId?: number
  sourceType?: ReservationSourceType
  equipmentId?: number
  date: string
  startTime: string
  endTime: string
  purpose: string
  participants: number
  remark?: string
  advisor?: string
  equipmentRequirement?: string
}

export interface ReservationQuery {
  equipmentId?: number
  userId?: number
  status?: ReservationStatus
  dateFrom?: string
  dateTo?: string
  page: number
  size: number
}

export interface TimeSlot {
  startTime: string
  endTime: string
  available: boolean
  reservationId?: number
}

export interface RescheduleRequest {
  id: number
  reservationId: number
  applicantId: number
  ownerId: number
  oldLabId: number
  oldEquipmentId?: number
  oldDate: string
  oldStartTime: string
  oldEndTime: string
  labId: number
  equipmentId?: number
  date: string
  startTime: string
  endTime: string
  reason: string
  status: 'pending' | 'approved' | 'rejected' | 'withdrawn'
  reviewerId?: number
  reviewComment?: string
  reviewedAt?: string
  createdAt: string
  updatedAt?: string
}

export interface RescheduleCreateParams {
  labId: number
  equipmentId?: number
  date: string
  startTime: string
  endTime: string
  reason: string
}

export interface RescheduleReviewParams {
  action: 'approve' | 'reject'
  comment?: string
}
