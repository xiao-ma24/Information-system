import { setActivePinia, createPinia } from 'pinia'
import { useAuthStore } from '../auth'
import type { UserInfo } from '@/api/types/user'

// Mock the auth API module
vi.mock('@/api/modules/auth', () => ({
  getCurrentUser: vi.fn(),
  refreshToken: vi.fn(),
  logout: vi.fn().mockResolvedValue({}),
}))

vi.mock('@/query-client', () => ({
  clearNotificationQueryCache: vi.fn(),
}))

// Mock the router
vi.mock('@/router', () => ({
  default: { push: vi.fn() },
}))

const mockUser: UserInfo = {
  id: 1,
  username: 'testuser',
  realName: 'Test User',
  email: 'test@example.com',
  phone: '13800138000',
  role: 'student',
  department: 'Computer Science',
  creditScore: 100,
  status: 'active',
  createdAt: '2026-01-01T00:00:00',
  permissions: ['reservation:create', 'reservation:cancel'],
}

describe('useAuthStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    sessionStorage.clear()
    vi.clearAllMocks()
  })

  describe('initial state', () => {
    it('has null tokens and user by default', () => {
      const store = useAuthStore()
      expect(store.accessToken).toBeNull()
      expect(store.user).toBeNull()
      expect(store.permissions).toEqual([])
    })

    it('reads tokens from sessionStorage on init', () => {
      sessionStorage.setItem('access_token', 'stored-access')
      sessionStorage.setItem('refresh_token', 'stored-refresh')
      // Re-create pinia so the store re-initializes
      setActivePinia(createPinia())
      const store = useAuthStore()
      expect(store.accessToken).toBe('stored-access')
    })
  })

  describe('isLoggedIn', () => {
    it('returns false when no access token', () => {
      const store = useAuthStore()
      expect(store.isLoggedIn).toBe(false)
    })

    it('returns true when access token exists', () => {
      const store = useAuthStore()
      store.setTokens('access', 'refresh')
      expect(store.isLoggedIn).toBe(true)
    })
  })

  describe('userRole', () => {
    it('returns null when no user', () => {
      const store = useAuthStore()
      expect(store.userRole).toBeNull()
    })

    it('returns the user role', () => {
      const store = useAuthStore()
      store.setUser(mockUser)
      expect(store.userRole).toBe('student')
    })
  })

  describe('setTokens', () => {
    it('stores tokens in state and sessionStorage', () => {
      const store = useAuthStore()
      store.setTokens('my-access', 'my-refresh')
      expect(store.accessToken).toBe('my-access')
      expect(sessionStorage.getItem('access_token')).toBe('my-access')
      expect(sessionStorage.getItem('refresh_token')).toBe('my-refresh')
    })
  })

  describe('setUser', () => {
    it('sets user and extracts permissions', () => {
      const store = useAuthStore()
      store.setUser(mockUser)
      expect(store.user).toEqual(mockUser)
      expect(store.permissions).toEqual(['reservation:create', 'reservation:cancel'])
    })

    it('sets empty permissions when user has none', () => {
      const store = useAuthStore()
      const userWithoutPerms = { ...mockUser, permissions: undefined }
      store.setUser(userWithoutPerms)
      expect(store.permissions).toEqual([])
    })

    it('clears notification cache when user changes', async () => {
      const { clearNotificationQueryCache } = await import('@/query-client')
      const store = useAuthStore()

      store.setUser(mockUser)
      store.setUser({ ...mockUser, id: 2, username: 'another-user' })

      expect(clearNotificationQueryCache).toHaveBeenCalledTimes(1)
    })
  })

  describe('setPermissions', () => {
    it('sets permissions array', () => {
      const store = useAuthStore()
      store.setPermissions(['perm1', 'perm2'])
      expect(store.permissions).toEqual(['perm1', 'perm2'])
    })
  })

  describe('hasPermission', () => {
    it('returns true for admin regardless of permissions list', () => {
      const store = useAuthStore()
      store.setUser({ ...mockUser, role: 'admin' })
      expect(store.hasPermission('any:permission')).toBe(true)
    })

    it('returns true when permission is in list', () => {
      const store = useAuthStore()
      store.setUser(mockUser)
      expect(store.hasPermission('reservation:create')).toBe(true)
    })

    it('returns false when permission is not in list', () => {
      const store = useAuthStore()
      store.setUser(mockUser)
      expect(store.hasPermission('user:delete')).toBe(false)
    })
  })

  describe('hasRole', () => {
    it('returns false when no user', () => {
      const store = useAuthStore()
      expect(store.hasRole('admin')).toBe(false)
    })

    it('returns true when role matches string', () => {
      const store = useAuthStore()
      store.setUser(mockUser)
      expect(store.hasRole('student')).toBe(true)
    })

    it('returns true when role is in array', () => {
      const store = useAuthStore()
      store.setUser(mockUser)
      expect(store.hasRole(['teacher', 'student'])).toBe(true)
    })

    it('returns false when role does not match', () => {
      const store = useAuthStore()
      store.setUser(mockUser)
      expect(store.hasRole('admin')).toBe(false)
    })
  })

  describe('fetchUserInfo', () => {
    it('calls getCurrentUser and sets user', async () => {
      const { getCurrentUser } = await import('@/api/modules/auth')
      vi.mocked(getCurrentUser).mockResolvedValue({
        data: { code: 200, message: 'ok', data: mockUser },
      } as any)

      const store = useAuthStore()
      const result = await store.fetchUserInfo()
      expect(getCurrentUser).toHaveBeenCalled()
      expect(store.user).toEqual(mockUser)
      expect(result).toEqual(mockUser)
    })
  })

  describe('refreshAccessToken', () => {
    it('throws when no refresh token', async () => {
      const store = useAuthStore()
      await expect(store.refreshAccessToken()).rejects.toThrow('No refresh token')
    })

    it('refreshes token and updates state', async () => {
      const { refreshToken } = await import('@/api/modules/auth')
      vi.mocked(refreshToken).mockResolvedValue({
        data: { code: 200, message: 'ok', data: { accessToken: 'new-access' } },
      } as any)

      const store = useAuthStore()
      store.setTokens('old-access', 'my-refresh')
      const newToken = await store.refreshAccessToken()
      expect(newToken).toBe('new-access')
      expect(store.accessToken).toBe('new-access')
      expect(sessionStorage.getItem('access_token')).toBe('new-access')
    })
  })

  describe('logout', () => {
    it('clears auth state and navigates to login', async () => {
      const router = (await import('@/router')).default
      const { clearNotificationQueryCache } = await import('@/query-client')
      const store = useAuthStore()
      store.setTokens('access', 'refresh')
      store.setUser(mockUser)

      store.logout()

      expect(store.accessToken).toBeNull()
      expect(store.user).toBeNull()
      expect(store.permissions).toEqual([])
      expect(sessionStorage.getItem('access_token')).toBeNull()
      expect(router.push).toHaveBeenCalledWith('/login')
      expect(clearNotificationQueryCache).toHaveBeenCalled()
    })

    it('does not redirect when redirect is false', async () => {
      const router = (await import('@/router')).default
      const store = useAuthStore()
      store.setTokens('access', 'refresh')

      store.logout({ redirect: false })

      expect(router.push).not.toHaveBeenCalled()
    })
  })
})
