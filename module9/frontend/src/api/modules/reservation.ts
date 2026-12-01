import client from '../client'
import { RESERVATION_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type {
  RescheduleCreateParams,
  RescheduleRequest,
  RescheduleReviewParams,
  Reservation,
  ReservationCreateParams,
  ReservationQuery,
  TimeSlot,
} from '../types/reservation'

export function getReservationList(params: ReservationQuery) {
  return client.get<PageResponse<Reservation>>(RESERVATION_API_PATHS.list, { params })
}

export function getReservation(id: number) {
  return client.get<ApiResponse<Reservation>>(RESERVATION_API_PATHS.detail(id))
}

export function createReservation(params: ReservationCreateParams) {
  return client.post<ApiResponse<Reservation>>(RESERVATION_API_PATHS.list, params)
}

export function updateReservation(id: number, params: Partial<ReservationCreateParams>) {
  return client.put<ApiResponse<Reservation>>(RESERVATION_API_PATHS.detail(id), params)
}

export function cancelReservation(id: number) {
  return client.post<ApiResponse<void>>(RESERVATION_API_PATHS.cancel(id))
}

export function getTimeSlots(equipmentId: number, date: string) {
  return client.get<ApiResponse<TimeSlot[]>>(RESERVATION_API_PATHS.equipmentSlots(equipmentId), {
    params: { date },
  })
}

export function submitReschedule(reservationId: number, params: RescheduleCreateParams) {
  return client.post<ApiResponse<RescheduleRequest>>(RESERVATION_API_PATHS.reschedules(reservationId), params)
}

export function getRescheduleList(params: PageParams & { reservationId?: number }) {
  return client.get<PageResponse<RescheduleRequest>>(RESERVATION_API_PATHS.rescheduleList, { params })
}

export function reviewReschedule(id: number, params: RescheduleReviewParams) {
  return client.post<ApiResponse<void>>(RESERVATION_API_PATHS.rescheduleReview(id), params)
}

export function withdrawReschedule(id: number) {
  return client.post<ApiResponse<void>>(RESERVATION_API_PATHS.rescheduleWithdraw(id))
}
