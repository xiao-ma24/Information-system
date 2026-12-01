import { useAuthStore } from '@/stores/auth'
import { login as loginApi } from '@/api/modules/auth'
import type { LoginParams } from '@/api/types/user'
import { getDashboardPathByRole } from '@/constants/roles'
import { useRouter } from 'vue-router'

function getSafeRedirect(value: unknown): string | undefined {
  if (typeof value !== 'string') return undefined
  if (!value.startsWith('/') || value.startsWith('//')) return undefined
  return value
}

export function useAuth() {
  const authStore = useAuthStore()
  const router = useRouter()

  async function login(params: LoginParams) {
    const { data } = await loginApi(params)
    const result = data.data
    authStore.setTokens(result.accessToken, result.refreshToken)
    authStore.setUser(result.user)

    const redirect = getSafeRedirect(router.currentRoute.value.query.redirect)
    router.push(redirect ?? getDashboardPathByRole(result.user.role))
  }

  function logout() {
    authStore.logout()
  }

  return { login, logout }
}
