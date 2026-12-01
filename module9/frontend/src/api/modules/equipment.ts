import client from '../client'
import { EQUIPMENT_API_PATHS } from '../paths'
import type { ApiResponse, PageResponse } from '../types/common'
import type {
  Equipment,
  EquipmentConfig,
  EquipmentConfigParams,
  EquipmentCreateParams,
  EquipmentQuery,
  EquipmentStateParams,
} from '../types/equipment'

export function getEquipmentList(params: EquipmentQuery) {
  return client.get<PageResponse<Equipment>>(EQUIPMENT_API_PATHS.list, { params })
}

export function getDueReplacementEquipments() {
  return client.get<ApiResponse<Equipment[]>>(EQUIPMENT_API_PATHS.dueReplacements)
}

export function getEquipmentDetail(id: number) {
  return client.get<ApiResponse<Equipment>>(EQUIPMENT_API_PATHS.detail(id))
}

export function createEquipment(params: EquipmentCreateParams) {
  return client.post<ApiResponse<Equipment>>(EQUIPMENT_API_PATHS.list, params)
}

export function updateEquipment(id: number, params: Partial<EquipmentCreateParams>) {
  return client.put<ApiResponse<Equipment>>(EQUIPMENT_API_PATHS.detail(id), params)
}

export function deleteEquipment(id: number) {
  return client.delete<ApiResponse<void>>(EQUIPMENT_API_PATHS.detail(id))
}

export function uploadEquipmentImage(id: number, file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return client.post<ApiResponse<{ url: string }>>(EQUIPMENT_API_PATHS.image(id), formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

export function getEquipmentConfig(id: number) {
  return client.get<ApiResponse<EquipmentConfig | null>>(EQUIPMENT_API_PATHS.config(id))
}

export function saveEquipmentConfig(id: number, params: EquipmentConfigParams) {
  return client.put<ApiResponse<EquipmentConfig>>(EQUIPMENT_API_PATHS.config(id), params)
}

export function deleteEquipmentConfig(id: number) {
  return client.delete<ApiResponse<void>>(EQUIPMENT_API_PATHS.config(id))
}

export function transitionEquipmentState(id: number, params: EquipmentStateParams) {
  return client.post<ApiResponse<{ id: number; status: string }>>(EQUIPMENT_API_PATHS.state(id), params)
}
