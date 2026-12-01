import client from '../client'
import { SOFTWARE_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type {
  LabSoftware,
  SoftwareCompleteUpdateParams,
  SoftwareCreateParams,
} from '../types/software'

export function getSoftwareList(
  params: PageParams & { keyword?: string; category?: string; dueOnly?: boolean },
) {
  return client.get<PageResponse<LabSoftware>>(SOFTWARE_API_PATHS.list, { params })
}

export function getDueUpdateSoftware() {
  return client.get<ApiResponse<LabSoftware[]>>(SOFTWARE_API_PATHS.dueUpdates)
}

export function getSoftwareDetail(id: number) {
  return client.get<ApiResponse<LabSoftware>>(SOFTWARE_API_PATHS.detail(id))
}

export function createSoftware(params: SoftwareCreateParams) {
  return client.post<ApiResponse<LabSoftware>>(SOFTWARE_API_PATHS.list, params)
}

export function updateSoftware(id: number, params: SoftwareCreateParams) {
  return client.put<ApiResponse<LabSoftware>>(SOFTWARE_API_PATHS.detail(id), params)
}

export function completeSoftwareUpdate(id: number, params: SoftwareCompleteUpdateParams) {
  return client.post<ApiResponse<LabSoftware>>(SOFTWARE_API_PATHS.completeUpdate(id), params)
}

export function deleteSoftware(id: number) {
  return client.delete<ApiResponse<void>>(SOFTWARE_API_PATHS.detail(id))
}
