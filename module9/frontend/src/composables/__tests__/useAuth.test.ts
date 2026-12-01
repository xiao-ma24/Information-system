import { setActivePinia, createPinia } from 'pinia'
import { useAuth } from '../useAuth'
import { useAuthStore } from '@/stores/auth'
import type { UserInfo, LoginResult } from '@/api/types/user'

const mockPush = vi.fn()
const mockCurrentRoute = { value: { query: {} as Record<string, unknown> } }

// Mock vue-router with vi.fn() so we can override per test
const mockUseRouter = vi.fn(() => ({
  push: mockPush,
  currentRoute: mockCurrentRoute,
}))

vi.mock('vue-router', () => ({
  useRouter: (...args: unknown[]) => mockUseRouter(...args),
}))

// Mock the auth API module
vi.mock('@/api/modules/auth', () => ({
  login: vi.fn(),
  getCurrentUser: vi.fn(),
  refreshToken: vi.fn(),
  logout: vi.fn().mockResolvedValue({}),
}))

// Mock the router (required by auth store's logout)
vi.mock('@/router', () => ({
  default: { push: vi.fn() },
}))

const mockStudentUser: UserInfo = {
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
  permissions: ['reservation:create'],
}

const mockAdminUser: UserInfo = {
  ...mockStudentUser,
  id: 2,
  username: 'admin1',
  role: 'admin',
}

function makeLoginResponse(user: UserInfo): { data: { code: number; message: string; data: LoginResult } } {
  return {
    data: {
      code: 200,
      message: 'ok',
      data: {
        accessToken: 'test-access-token',
        refreshToken: 'test-refresh-token',
        user,
      },
    },
  }
}

describe('useAuth', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    sessionStorage.clear()
    vi.clearAllMocks()
    // Reset the route query to empty for each test
    mockCurrentRoute.value = { query: {} }
    // Restore default useRouter behavior
    mockUseRouter.mockImplementation(() => ({
      push: mockPush,
      currentRoute: mockCurrentRoute,
    }))
  })

  describe('login', () => {
    it('sets tokens and user on the auth store after login', async () => {
      const { login: loginApi } = await import('@/api/modules/auth')
      vi.mocked(loginApi).mockResolvedValue(makeLoginResponse(mockStudentUser) as any)

      const { login } = useAuth()
      await login({ username: 'student1', password: 'password' })

      const authStore = useAuthStore()
      expect(authStore.accessToken).toBe('test-access-token')
      expect(authStore.user).toEqual(mockStudentUser)
    })

    it('redirects student to /dashboard by default', async () => {
      const { login: loginApi } = await import('@/api/modules/auth')
      vi.mocked(loginApi).mockResolvedValue(makeLoginResponse(mockStudentUser) as any)

      const { login } = useAuth()
      await login({ username: 'student1', password: 'password' })

      expect(mockPush).toHaveBeenCalledWith('/dashboard')
    })

    it('redirects admin to /admin/dashboard by default', async () => {
      const { login: loginApi } = await import('@/api/modules/auth')
      vi.mocked(loginApi).mockResolvedValue(makeLoginResponse(mockAdminUser) as any)

      const { login } = useAuth()
      await login({ username: 'admin1', password: 'password' })

      expect(mockPush).toHaveBeenCalledWith('/admin/dashboard')
    })
  })

  describe('login with redirect query', () => {
    it('redirects to safe redirect path from query', async () => {
      mockCurrentRoute.value = { query: { redirect: '/my-reservations' } }

      const { login: loginApi } = await import('@/api/modules/auth')
      vi.mocked(loginApi).mockResolvedValue(makeLoginResponse(mockStudentUser) as any)

      const { login } = useAuth()
      await login({ username: 'student1', password: 'password' })

      expect(mockPush).toHaveBeenCalledWith('/my-reservations')
    })

    it('ignores redirect that does not start with /', async () => {
      mockCurrentRoute.value = { query: { redirect: 'http://evil.com' } }

      const { login: loginApi } = await import('@/api/modules/auth')
      vi.mocked(loginApi).mockResolvedValue(makeLoginResponse(mockStudentUser) as any)

      const { login } = useAuth()
      await login({ username: 'student1', password: 'password' })

      expect(mockPush).toHaveBeenCalledWith('/dashboard')
    })

    it('ignores redirect starting with // (protocol-relative)', async () => {
      mockCurrentRoute.value = { query: { redirect: '//evil.com' } }

      const { login: loginApi } = await import('@/api/modules/auth')
      vi.mocked(loginApi).mockResolvedValue(makeLoginResponse(mockStudentUser) as any)

      const { login } = useAuth()
      await login({ username: 'student1', password: 'password' })

      expect(mockPush).toHaveBeenCalledWith('/dashboard')
    })
  })

  describe('logout', () => {
    it('delegates to authStore.logout', () => {
      const authStore = useAuthStore()
      authStore.setTokens('access', 'refresh')
      authStore.setUser(mockStudentUser)

      const { logout } = useAuth()
      logout()

      expect(authStore.accessToken).toBeNull()
      expect(authStore.user).toBeNull()
    })
  })
})
