import client from '../client'
import { USAGE_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type { UsageRecord, UsageActionParams, EquipmentRealtimeStatus } from '../types/usage'

export function getUsageRecords(params: PageParams & { equipmentId?: number }) {
  return client.get<PageResponse<UsageRecord>>(USAGE_API_PATHS.list, { params })
}

export function submitUsageAction(params: UsageActionParams) {
  return client.post<ApiResponse<void>>(USAGE_API_PATHS.action, params)
}

export function getRealtimeStatus(labId?: number) {
  return client.get<ApiResponse<EquipmentRealtimeStatus[]>>(USAGE_API_PATHS.realtime, {
    params: { labId },
  })
}
