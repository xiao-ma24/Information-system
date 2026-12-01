import client from '../client'
import { RENTAL_API_PATHS } from '../paths'
import type { ApiResponse, PageResponse } from '../types/common'
import type {
  Rental,
  RentalCreateParams,
  RentalHandoverParams,
  RentalPaymentParams,
  RentalQuery,
  RentalRescheduleParams,
  RentalReturnParams,
} from '../types/rental'

export function getRentalList(params: RentalQuery) {
  return client.get<PageResponse<Rental>>(RENTAL_API_PATHS.list, { params })
}

export function getRental(id: number) {
  return client.get<ApiResponse<Rental>>(RENTAL_API_PATHS.detail(id))
}

export function createRental(params: RentalCreateParams) {
  return client.post<ApiResponse<Rental>>(RENTAL_API_PATHS.list, params)
}

export function updateRentalPayment(id: number, params: RentalPaymentParams) {
  return client.put<ApiResponse<Rental>>(RENTAL_API_PATHS.payment(id), params)
}

export function handoverRental(id: number, params: RentalHandoverParams) {
  return client.post<ApiResponse<Rental>>(RENTAL_API_PATHS.handover(id), params)
}

export function returnRental(id: number, params: RentalReturnParams) {
  return client.post<ApiResponse<Rental>>(RENTAL_API_PATHS.returnRental(id), params)
}

export function rescheduleRental(id: number, params: RentalRescheduleParams) {
  return client.post<ApiResponse<void>>(RENTAL_API_PATHS.reschedules(id), params)
}

export function cancelRental(id: number) {
  return client.post<ApiResponse<void>>(RENTAL_API_PATHS.cancel(id))
}
