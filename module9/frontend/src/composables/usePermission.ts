import { useAuthStore } from '@/stores/auth'

export function usePermission() {
  const authStore = useAuthStore()

  function hasPermission(permission: string): boolean {
    return authStore.hasPermission(permission)
  }

  function hasRole(role: string | string[]): boolean {
    return authStore.hasRole(role)
  }

  function hasAnyPermission(permissions: string[]): boolean {
    return permissions.some((p) => authStore.hasPermission(p))
  }

  return { hasPermission, hasRole, hasAnyPermission }
}
