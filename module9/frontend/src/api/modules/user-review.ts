import type { UserRole } from '@/constants/roles'
import client from '../client'
import { USER_REVIEW_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type { SubmitUserReviewParams, UserReviewItem } from '../types/user-review'

export interface GetUserReviewListParams extends PageParams {
  keyword?: string
  role?: UserRole
}

export function getUserReviewList(params: GetUserReviewListParams) {
  return client.get<PageResponse<UserReviewItem>>(USER_REVIEW_API_PATHS.pending, { params })
}

export function submitUserReview(params: SubmitUserReviewParams) {
  return client.post<ApiResponse<void>>(USER_REVIEW_API_PATHS.submit, params)
}
