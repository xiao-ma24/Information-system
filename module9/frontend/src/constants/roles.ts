export const ROLE_ADMIN = 'admin' as const
export const ROLE_TEACHER = 'teacher' as const
export const ROLE_STUDENT = 'student' as const

export type UserRole = typeof ROLE_ADMIN | typeof ROLE_TEACHER | typeof ROLE_STUDENT

export function getDashboardPathByRole(role: string | null | undefined): string {
  return role === ROLE_ADMIN ? '/admin/dashboard' : '/dashboard'
}

