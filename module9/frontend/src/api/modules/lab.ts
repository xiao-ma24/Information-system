import client from '../client'
import { LAB_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type {
  Lab,
  LabAvailability,
  LabCalendarItem,
  LabClosure,
  LabClosureCreateParams,
  LabCreateParams,
  LabSearchQuery,
} from '../types/lab'
import type { TimeSlot } from '../types/reservation'

export function getLabList(params: PageParams & { status?: string; keyword?: string }) {
  return client.get<PageResponse<Lab>>(LAB_API_PATHS.list, { params })
}

export function searchLabs(params: LabSearchQuery) {
  return client.get<PageResponse<Lab>>(LAB_API_PATHS.search, { params })
}

export function getLabDetail(id: number) {
  return client.get<ApiResponse<Lab>>(LAB_API_PATHS.detail(id))
}

export function createLab(params: LabCreateParams) {
  return client.post<ApiResponse<Lab>>(LAB_API_PATHS.list, params)
}

export function updateLab(id: number, params: Partial<LabCreateParams>) {
  return client.put<ApiResponse<Lab>>(LAB_API_PATHS.detail(id), params)
}

export function deleteLab(id: number) {
  return client.delete<ApiResponse<void>>(LAB_API_PATHS.detail(id))
}

export function getLabAvailability(id: number, params: { date: string; startTime: string; endTime: string }) {
  return client.get<ApiResponse<LabAvailability>>(LAB_API_PATHS.availability(id), { params })
}

export function getLabSlots(id: number, date: string) {
  return client.get<ApiResponse<TimeSlot[]>>(LAB_API_PATHS.slots(id), { params: { date } })
}

export function getLabCalendar(id: number, params: { dateFrom: string; dateTo: string }) {
  return client.get<ApiResponse<LabCalendarItem[]>>(LAB_API_PATHS.calendar(id), { params })
}

export function createLabClosure(id: number, params: LabClosureCreateParams) {
  return client.post<ApiResponse<LabClosure>>(LAB_API_PATHS.closures(id), params)
}

export function cancelLabClosure(closureId: number) {
  return client.post<ApiResponse<void>>(LAB_API_PATHS.cancelClosure(closureId))
}
