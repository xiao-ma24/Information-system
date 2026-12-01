import client from '../client'
import { RESERVATION_API_PATHS, REVIEW_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type { ReviewParams, Order } from '../types/review'
import type { Reservation } from '../types/reservation'

export function getPendingReviews(params: PageParams) {
  return client.get<PageResponse<Reservation>>(REVIEW_API_PATHS.pending, { params })
}

export function getReviewedList(params: PageParams) {
  return client.get<PageResponse<Reservation>>(REVIEW_API_PATHS.completed, { params })
}

export function submitReview(params: ReviewParams) {
  return client.post<ApiResponse<void>>(REVIEW_API_PATHS.submit, params)
}

export function getOrder(id: number) {
  return client.get<ApiResponse<Order>>(REVIEW_API_PATHS.order(id))
}

export function getOrderByReservation(reservationId: number) {
  return client.get<ApiResponse<Order>>(RESERVATION_API_PATHS.orderByReservation(reservationId))
}
