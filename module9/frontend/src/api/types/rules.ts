import type { RuleTargetRole } from '@/constants/rules'

export interface ReservationRule {
  id: number
  name: string
  equipmentId?: number
  labId?: number
  targetRole: RuleTargetRole
  maxDuration: number
  maxAdvanceDays: number
  minCancelHours: number
  maxActiveReservations: number
  priority: number
  minCreditScore: number
  enabled: boolean
  createdAt: string
}

export interface RuleCreateParams {
  name: string
  equipmentId?: number
  labId?: number
  targetRole: RuleTargetRole
  maxDuration: number
  maxAdvanceDays: number
  minCancelHours: number
  maxActiveReservations: number
  priority: number
  minCreditScore: number
}
