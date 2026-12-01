import client from '../client'
import { RULE_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type { ReservationRule, RuleCreateParams } from '../types/rules'

export function getRuleList(params: PageParams) {
  return client.get<PageResponse<ReservationRule>>(RULE_API_PATHS.list, { params })
}

export function getRule(id: number) {
  return client.get<ApiResponse<ReservationRule>>(RULE_API_PATHS.detail(id))
}

export function createRule(params: RuleCreateParams) {
  return client.post<ApiResponse<ReservationRule>>(RULE_API_PATHS.list, params)
}

export function updateRule(id: number, params: Partial<RuleCreateParams>) {
  return client.put<ApiResponse<ReservationRule>>(RULE_API_PATHS.detail(id), params)
}

export function deleteRule(id: number) {
  return client.delete<ApiResponse<void>>(RULE_API_PATHS.detail(id))
}

export function toggleRule(id: number, enabled: boolean) {
  return client.patch<ApiResponse<void>>(RULE_API_PATHS.toggle(id), { enabled })
}
