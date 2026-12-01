export type FaultStatus =
  | 'reported'
  | 'submitted'
  | 'triaged'
  | 'repairing'
  | 'awaiting_acceptance'
  | 'completed'
  | 'closed'
  | 'accepted'
export type FaultSeverity = 'low' | 'medium' | 'high'
export type MaterialRequestStatus = 'submitted' | 'linked' | 'completed' | 'withdrawn' | 'cancelled'

export interface FaultTicket {
  id: number
  equipmentId: number
  equipmentName: string
  labId: number
  labName: string
  labLocation?: string
  reporterId: number
  reporterName: string
  description: string
  severity?: FaultSeverity
  status: FaultStatus
  vendor?: string
  repairNote?: string
  acceptanceNote?: string
  closureId?: number
  stateRecordId?: number
  handlerId?: number
  handlerName?: string
  handledAt?: string
  createdAt: string
  updatedAt?: string
}

export interface FaultLogItem {
  id: number
  faultId: number
  action: string
  fromStatus?: string
  toStatus?: string
  note?: string
  operatorId: number
  operatorName: string
  createdAt: string
}

export interface FaultQuery {
  status?: FaultStatus
  equipmentId?: number
  page: number
  size: number
}

export interface FaultSubmitParams {
  equipmentId: number
  description: string
}

export interface FaultTriageParams {
  severity: FaultSeverity
}

export interface FaultRepairParams {
  vendor: string
}

export interface FaultCompleteParams {
  repairNote: string
}

export interface FaultAcceptParams {
  success: boolean
  note?: string
}

export interface FaultClosureParams {
  startAt: string
  endAt: string
  reason: string
}

export interface EquipmentScrap {
  id: number
  equipmentId: number
  equipmentName: string
  stateRecordId: number
  handoverNo: string
  reason: string
  operatorId: number
  operatorName: string
  createdAt: string
}

export interface EquipmentScrapCreateParams {
  handoverNo: string
  reason: string
}

export interface ConsumableStock {
  id: number
  materialCode?: string
  name: string
  unit: string
  quantity: number
  warningThreshold: number
  lowStock: boolean
  createdAt: string
  updatedAt?: string
}

export interface ConsumableMovement {
  id: number
  stockId: number
  stockName: string
  changeQuantity: number
  reason: string
  operatorId: number
  operatorName: string
  createdAt: string
}

export interface ConsumableCreateParams {
  name: string
  unit: string
  quantity: number
  warningThreshold: number
}

export interface ConsumableUpdateParams {
  name: string
  unit: string
  warningThreshold: number
}

export interface ConsumableStockChangeParams {
  quantity: number
  reason: string
}

export interface MaterialRequestItem {
  id: number
  requesterId: number
  requesterName: string
  itemName: string
  quantity: number
  purpose: string
  status: MaterialRequestStatus
  externalOrderNo?: string
  resultNote?: string
  createdAt: string
  updatedAt?: string
}

export interface MaterialRequestSubmitParams {
  itemName: string
  quantity: number
  purpose: string
}

export interface MaterialRequestLinkParams {
  externalOrderNo: string
}

export interface MaterialRequestCompleteParams {
  resultNote: string
}
