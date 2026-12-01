import client from '../client'
import { AUTH_API_PATHS } from '../paths'
import type { ApiResponse } from '../types/common'
import type { LoginParams, LoginResult, RegisterParams, UserInfo } from '../types/user'

export function login(params: LoginParams) {
  return client.post<ApiResponse<LoginResult>>(AUTH_API_PATHS.login, params)
}

export function register(params: RegisterParams) {
  return client.post<ApiResponse<void>>(AUTH_API_PATHS.register, params)
}

export function refreshToken(token: string) {
  return client.post<ApiResponse<{ accessToken: string }>>(AUTH_API_PATHS.refresh, { refreshToken: token })
}

export function getCurrentUser() {
  return client.get<ApiResponse<UserInfo>>(AUTH_API_PATHS.me)
}

export function logout() {
  return client.post<ApiResponse<void>>(AUTH_API_PATHS.logout)
}
