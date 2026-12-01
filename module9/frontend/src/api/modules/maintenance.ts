import client from '../client'
import { MAINTENANCE_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type {
  ConsumableCreateParams,
  ConsumableMovement,
  ConsumableStock,
  ConsumableStockChangeParams,
  ConsumableUpdateParams,
  EquipmentScrap,
  EquipmentScrapCreateParams,
  FaultAcceptParams,
  FaultClosureParams,
  FaultCompleteParams,
  FaultLogItem,
  FaultQuery,
  FaultRepairParams,
  FaultSubmitParams,
  FaultTicket,
  FaultTriageParams,
  MaterialRequestCompleteParams,
  MaterialRequestItem,
  MaterialRequestLinkParams,
  MaterialRequestStatus,
  MaterialRequestSubmitParams,
} from '../types/maintenance'

export function submitFault(params: FaultSubmitParams) {
  return client.post<ApiResponse<FaultTicket>>(MAINTENANCE_API_PATHS.faults, params)
}

export function getFaultList(params: FaultQuery) {
  return client.get<PageResponse<FaultTicket>>(MAINTENANCE_API_PATHS.faults, { params })
}

export function getFaultDetail(id: number) {
  return client.get<ApiResponse<FaultTicket>>(MAINTENANCE_API_PATHS.faultDetail(id))
}

export function getFaultLogs(id: number) {
  return client.get<ApiResponse<FaultLogItem[]>>(MAINTENANCE_API_PATHS.faultLogs(id))
}

export function triageFault(id: number, params: FaultTriageParams) {
  return client.post<ApiResponse<FaultTicket>>(MAINTENANCE_API_PATHS.faultTriage(id), params)
}

export function repairFault(id: number, params: FaultRepairParams) {
  return client.post<ApiResponse<FaultTicket>>(MAINTENANCE_API_PATHS.faultRepair(id), params)
}

export function completeFault(id: number, params: FaultCompleteParams) {
  return client.post<ApiResponse<FaultTicket>>(MAINTENANCE_API_PATHS.faultComplete(id), params)
}

export function acceptFault(id: number, params: FaultAcceptParams) {
  return client.post<ApiResponse<FaultTicket>>(MAINTENANCE_API_PATHS.faultAccept(id), params)
}

export function createFaultClosure(id: number, params: FaultClosureParams) {
  return client.post<ApiResponse<FaultTicket>>(MAINTENANCE_API_PATHS.faultClosure(id), params)
}

export function createEquipmentScrap(equipmentId: number, params: EquipmentScrapCreateParams) {
  return client.post<ApiResponse<EquipmentScrap>>(MAINTENANCE_API_PATHS.equipmentScrap(equipmentId), params)
}

export function getEquipmentScrap(equipmentId: number) {
  return client.get<ApiResponse<EquipmentScrap>>(MAINTENANCE_API_PATHS.equipmentScrap(equipmentId))
}

export function getScrapList(params: PageParams) {
  return client.get<PageResponse<EquipmentScrap>>(MAINTENANCE_API_PATHS.scraps, { params })
}

export function createConsumable(params: ConsumableCreateParams) {
  return client.post<ApiResponse<ConsumableStock>>(MAINTENANCE_API_PATHS.consumables, params)
}

export function updateConsumable(id: number, params: ConsumableUpdateParams) {
  return client.put<ApiResponse<ConsumableStock>>(MAINTENANCE_API_PATHS.consumableDetail(id), params)
}

export function getConsumableList(params: PageParams & { keyword?: string; lowStock?: boolean }) {
  return client.get<PageResponse<ConsumableStock>>(MAINTENANCE_API_PATHS.consumables, { params })
}

export function getLowStockConsumables() {
  return client.get<ApiResponse<ConsumableStock[]>>(MAINTENANCE_API_PATHS.consumableLowStock)
}

export function stockInConsumable(id: number, params: ConsumableStockChangeParams) {
  return client.post<ApiResponse<ConsumableStock>>(MAINTENANCE_API_PATHS.consumableStockIn(id), params)
}

export function stockOutConsumable(id: number, params: ConsumableStockChangeParams) {
  return client.post<ApiResponse<ConsumableStock>>(MAINTENANCE_API_PATHS.consumableStockOut(id), params)
}

export function getConsumableMovements(id: number) {
  return client.get<ApiResponse<ConsumableMovement[]>>(MAINTENANCE_API_PATHS.consumableMovements(id))
}

export function submitMaterialRequest(params: MaterialRequestSubmitParams) {
  return client.post<ApiResponse<MaterialRequestItem>>(MAINTENANCE_API_PATHS.materialRequests, params)
}

export function getMyMaterialRequests(params: PageParams & { status?: MaterialRequestStatus }) {
  return client.get<PageResponse<MaterialRequestItem>>(MAINTENANCE_API_PATHS.myMaterialRequests, { params })
}

export function getAllMaterialRequests(params: PageParams & { status?: MaterialRequestStatus }) {
  return client.get<PageResponse<MaterialRequestItem>>(MAINTENANCE_API_PATHS.materialRequests, { params })
}

export function withdrawMaterialRequest(id: number) {
  return client.post<ApiResponse<MaterialRequestItem>>(MAINTENANCE_API_PATHS.withdrawMaterialRequest(id))
}

export function linkMaterialRequest(id: number, params: MaterialRequestLinkParams) {
  return client.post<ApiResponse<MaterialRequestItem>>(MAINTENANCE_API_PATHS.linkMaterialRequest(id), params)
}

export function issueMaterialRequest(id: number, params?: { resultNote?: string }) {
  return client.post<ApiResponse<MaterialRequestItem>>(MAINTENANCE_API_PATHS.issueMaterialRequest(id), params ?? {})
}

export function completeMaterialRequest(id: number, params: MaterialRequestCompleteParams) {
  return client.post<ApiResponse<MaterialRequestItem>>(MAINTENANCE_API_PATHS.completeMaterialRequest(id), params)
}
