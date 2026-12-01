import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { UserInfo } from '@/api/types/user'
import { getCurrentUser, logout as logoutApi, refreshToken as refreshTokenApi } from '@/api/modules/auth'
import { ROLE_ADMIN } from '@/constants/roles'
import { clearNotificationQueryCache } from '@/query-client'
import router from '@/router'

interface LogoutOptions {
  redirect?: boolean
}

export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref<string | null>(sessionStorage.getItem('access_token'))
  const refreshTokenValue = ref<string | null>(sessionStorage.getItem('refresh_token'))
  const user = ref<UserInfo | null>(null)
  const permissions = ref<string[]>([])

  const campusAuth = import.meta.env.VITE_CAMPUS_AUTH === 'true'
  const isLoggedIn = computed(() => campusAuth ? user.value !== null : !!accessToken.value)
  const userRole = computed(() => user.value?.role ?? null)
  const isAdmin = computed(() => userRole.value === ROLE_ADMIN)

  function clearAuth() {
    accessToken.value = null
    refreshTokenValue.value = null
    user.value = null
    permissions.value = []
    sessionStorage.removeItem('access_token')
    sessionStorage.removeItem('refresh_token')
  }

  function setTokens(access: string, refresh: string) {
    accessToken.value = access
    refreshTokenValue.value = refresh
    sessionStorage.setItem('access_token', access)
    sessionStorage.setItem('refresh_token', refresh)
  }

  function setUser(userInfo: UserInfo) {
    const previousUserId = user.value?.id ?? null
    user.value = userInfo
    permissions.value = userInfo.permissions ?? []
    if (previousUserId !== null && previousUserId !== userInfo.id) {
      clearNotificationQueryCache()
    }
  }

  function setPermissions(perms: string[]) {
    permissions.value = perms
  }

  async function fetchUserInfo() {
    const { data } = await getCurrentUser()
    setUser(data.data)
    return data.data
  }

  async function refreshAccessToken(): Promise<string> {
    if (!refreshTokenValue.value) {
      throw new Error('No refresh token')
    }
    const { data } = await refreshTokenApi(refreshTokenValue.value)
    accessToken.value = data.data.accessToken
    sessionStorage.setItem('access_token', data.data.accessToken)
    return data.data.accessToken
  }

  function logout(options: LogoutOptions = {}) {
    if (campusAuth) {
      fetch('/api/auth/logout', { method: 'POST' }).then((response) => {
        if (!response.ok) throw new Error('统一退出失败')
        clearNotificationQueryCache()
        clearAuth()
        location.assign('/')
      }).catch(() => window.alert('统一退出失败，请重试'))
      return
    }
    logoutApi().catch(() => {})
    clearNotificationQueryCache()
    clearAuth()
    if (options.redirect !== false) {
      router.push('/login')
    }
  }

  function hasPermission(permission: string): boolean {
    if (userRole.value === ROLE_ADMIN) return true
    return permissions.value.includes(permission)
  }

  function hasRole(role: string | string[]): boolean {
    if (!userRole.value) return false
    const roles = Array.isArray(role) ? role : [role]
    return roles.includes(userRole.value)
  }

  return {
    accessToken,
    user,
    permissions,
    isLoggedIn,
    userRole,
    isAdmin,
    setTokens,
    setUser,
    setPermissions,
    fetchUserInfo,
    refreshAccessToken,
    logout,
    hasPermission,
    hasRole,
  }
})
