import client from '../client'
import { DASHBOARD_API_PATHS } from '../paths'
import type { ApiResponse } from '../types/common'
import type { DashboardStatistics } from '../types/dashboard'

export function getDashboardStatistics() {
  return client.get<ApiResponse<DashboardStatistics>>(DASHBOARD_API_PATHS.statistics)
}
