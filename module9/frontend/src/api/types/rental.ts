export type RentalStatus = 'submitted' | 'handed_over' | 'returned' | 'cancelled'
export type RentalPaymentStatus = 'unpaid' | 'paid' | 'refunded'

export interface Rental {
  id: number
  reservationId: number
  externalOrg: string
  contactName: string
  contactPhone: string
  contractNo: string
  amount: number
  paymentStatus: RentalPaymentStatus
  paymentRemark?: string
  incomeNo?: string
  incomeItem?: string
  payerId?: string
  receivedAmount?: number
  incomeDate?: string
  financeAuditStatus?: string
  voucherNo?: string
  subjectCode?: string
  handoverNo?: string
  returnNo?: string
  issueNo?: string
  status: RentalStatus
  createdBy: number
  createdByName: string
  createdAt: string
  updatedAt: string
  reservationStatus: string
  labId: number
  labName: string
  equipmentId?: number
  equipmentName?: string
  date: string
  startTime: string
  endTime: string
  purpose: string
  participants: number
  sourceType: string
}

export interface RentalQuery {
  date?: string
  keyword?: string
  paymentStatus?: RentalPaymentStatus
  status?: RentalStatus
  page: number
  size: number
}

export interface RentalCreateParams {
  externalOrg: string
  contactName: string
  contactPhone: string
  contractNo: string
  amount: number
  labId: number
  equipmentId?: number
  date: string
  startTime: string
  endTime: string
  purpose: string
  participants: number
  remark?: string
}

export interface RentalPaymentParams {
  paymentStatus: Extract<RentalPaymentStatus, 'paid' | 'refunded'>
  remark?: string
  voucherNo?: string
  subjectCode?: string
}

export interface RentalHandoverParams {
  handoverNo: string
}

export interface RentalReturnParams {
  returnNo: string
  issueNo?: string
}

export interface RentalRescheduleParams {
  labId: number
  equipmentId?: number
  date: string
  startTime: string
  endTime: string
  reason: string
}
