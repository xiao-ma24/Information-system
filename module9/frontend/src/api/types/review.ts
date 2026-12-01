export type ReviewAction = 'approve' | 'reject' | 'modify'

export interface ReviewParams {
  reservationId: number
  action: ReviewAction
  comment?: string
  modifiedStartTime?: string
  modifiedEndTime?: string
}

export interface Order {
  id: number
  reservationId: number
  userId: number
  userName: string
  equipmentId: number
  equipmentName: string
  status: string
  timeline: OrderEvent[]
  createdAt: string
}

export interface OrderEvent {
  action: string
  operator: string
  comment?: string
  timestamp: string
}
