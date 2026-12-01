import { setActivePinia, createPinia } from 'pinia'
import { usePermission } from '../usePermission'
import { useAuthStore } from '@/stores/auth'
import type { UserInfo } from '@/api/types/user'

// Mock the auth API module (required by auth store)
vi.mock('@/api/modules/auth', () => ({
  getCurrentUser: vi.fn(),
  refreshToken: vi.fn(),
  logout: vi.fn().mockResolvedValue({}),
}))

// Mock the router (required by auth store)
vi.mock('@/router', () => ({
  default: { push: vi.fn() },
}))

const mockStudent: UserInfo = {
  id: 1,
  username: 'student1',
  realName: 'Student One',
  email: 'student@example.com',
  phone: '13800138000',
  role: 'student',
  department: 'Physics',
  creditScore: 90,
  status: 'active',
  createdAt: '2026-01-01T00:00:00',
  permissions: ['reservation:create', 'reservation:cancel', 'equipment:view'],
}

const mockAdmin: UserInfo = {
  ...mockStudent,
  id: 2,
  username: 'admin1',
  role: 'admin',
  permissions: [],
}

describe('usePermission', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('hasPermission', () => {
    it('returns true when user has the permission', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasPermission } = usePermission()
      expect(hasPermission('reservation:create')).toBe(true)
    })

    it('returns false when user does not have the permission', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasPermission } = usePermission()
      expect(hasPermission('user:delete')).toBe(false)
    })

    it('returns true for admin regardless of permissions list', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockAdmin)

      const { hasPermission } = usePermission()
      expect(hasPermission('any:permission')).toBe(true)
    })
  })

  describe('hasRole', () => {
    it('returns true when role matches string', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasRole } = usePermission()
      expect(hasRole('student')).toBe(true)
    })

    it('returns false when role does not match', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasRole } = usePermission()
      expect(hasRole('admin')).toBe(false)
    })

    it('returns true when role is in array', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasRole } = usePermission()
      expect(hasRole(['teacher', 'student'])).toBe(true)
    })

    it('returns false when role is not in array', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasRole } = usePermission()
      expect(hasRole(['admin', 'teacher'])).toBe(false)
    })

    it('returns false when no user is set', () => {
      const { hasRole } = usePermission()
      expect(hasRole('student')).toBe(false)
    })
  })

  describe('hasAnyPermission', () => {
    it('returns true when user has at least one of the permissions', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasAnyPermission } = usePermission()
      expect(hasAnyPermission(['reservation:create', 'user:delete'])).toBe(true)
    })

    it('returns false when user has none of the permissions', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasAnyPermission } = usePermission()
      expect(hasAnyPermission(['user:delete', 'admin:settings'])).toBe(false)
    })

    it('returns true for admin for any permissions', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockAdmin)

      const { hasAnyPermission } = usePermission()
      expect(hasAnyPermission(['anything', 'doesNotMatter'])).toBe(true)
    })

    it('returns false for empty permissions array (non-admin)', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const { hasAnyPermission } = usePermission()
      expect(hasAnyPermission([])).toBe(false)
    })
  })
})
