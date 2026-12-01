import client from '../client'
import { USER_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type { UserInfo, CreditRecord } from '../types/user'

export function getUserList(params: PageParams & { keyword?: string; role?: string }) {
  return client.get<PageResponse<UserInfo>>(USER_API_PATHS.list, { params })
}

export function getUser(id: number) {
  return client.get<ApiResponse<UserInfo>>(USER_API_PATHS.detail(id))
}

export function updateUser(id: number, params: Partial<UserInfo>) {
  return client.put<ApiResponse<UserInfo>>(USER_API_PATHS.detail(id), params)
}

export function updateProfile(params: { realName?: string; email?: string; phone?: string }) {
  return client.put<ApiResponse<UserInfo>>(USER_API_PATHS.profile, params)
}

export function changePassword(params: { oldPassword: string; newPassword: string }) {
  return client.put<ApiResponse<void>>(USER_API_PATHS.password, params)
}

export function resetUserPassword(id: number, params: { newPassword: string; temporary?: boolean }) {
  return client.put<ApiResponse<void>>(USER_API_PATHS.adminPassword(id), params)
}

export function getCreditRecords(userId: number, params: PageParams) {
  return client.get<PageResponse<CreditRecord>>(USER_API_PATHS.credits(userId), { params })
}

export function adjustCredit(userId: number, params: { change: number; reason: string }) {
  return client.post<ApiResponse<void>>(USER_API_PATHS.credits(userId), params)
}

export interface UserStats {
  totalReservations: number
  pendingReservations: number
  approvedReservations: number
  completedReservations: number
  rejectedReservations: number
  registeredDays: number
}

export function getUserStats() {
  return client.get<ApiResponse<UserStats>>(USER_API_PATHS.myStats)
}

export function uploadAvatar(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return client.post<ApiResponse<{ url: string }>>(USER_API_PATHS.avatar, formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}
