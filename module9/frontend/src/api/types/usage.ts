export type UsageAction = 'check-in' | 'check-out' | 'lock' | 'unlock'

export interface UsageRecord {
  id: number
  reservationId: number
  equipmentId: number
  equipmentName: string
  userId: number
  userName: string
  checkInTime?: string
  checkOutTime?: string
  actualUsage?: string
  condition: 'normal' | 'damaged' | 'lost'
  remark?: string
}

export interface UsageActionParams {
  reservationId: number
  action: UsageAction
  condition?: 'normal' | 'damaged' | 'lost'
  remark?: string
}

export interface EquipmentRealtimeStatus {
  equipmentId: number
  equipmentName: string
  status: 'available' | 'in-use' | 'locked' | 'maintenance' | 'scrapped'
  currentUser?: string
  estimatedEndTime?: string
}
