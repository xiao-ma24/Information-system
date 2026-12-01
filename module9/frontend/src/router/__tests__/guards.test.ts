import { describe, it, expect, beforeEach, vi } from 'vitest'
import { DEFAULT_SCROLL_MODE, SCROLL_MODE, SCROLL_MODE_CLASS_BY_VALUE } from '@/constants/scroll'

const { mockAuthStore, mockForceResetScrollLocks } = vi.hoisted(() => ({
  mockAuthStore: {
    isLoggedIn: false,
    user: null as null | { id: number; role: string },
    userRole: null as string | null,
    fetchUserInfo: vi.fn(),
    logout: vi.fn(),
    hasRole: vi.fn(),
  },
  mockForceResetScrollLocks: vi.fn(),
}))

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => mockAuthStore,
}))

vi.mock('@/utils/scroll-lock', () => ({
  forceResetScrollLocks: mockForceResetScrollLocks,
}))

import { setupGuards } from '../guards'

type Guard = (to: any, from: any, next: (value?: unknown) => void) => unknown
type AfterEachGuard = (to: any) => void

function createRouterMock() {
  let beforeEachHandler: Guard | undefined
  let afterEachHandler: AfterEachGuard | undefined

  return {
    beforeEach(handler: Guard) {
      beforeEachHandler = handler
    },
    afterEach(handler: AfterEachGuard) {
      afterEachHandler = handler
    },
    getBeforeEach() {
      if (!beforeEachHandler) {
        throw new Error('beforeEach handler not registered')
      }
      return beforeEachHandler
    },
    getAfterEach() {
      if (!afterEachHandler) {
        throw new Error('afterEach handler not registered')
      }
      return afterEachHandler
    },
  }
}

function createRoute(options?: {
  fullPath?: string
  title?: string
  guest?: boolean
  requiresAuth?: boolean
  roles?: string[]
  scrollMode?: string
  matched?: Array<{ meta: Record<string, unknown> }>
}) {
  return {
    fullPath: options?.fullPath ?? '/target',
    meta: {
      title: options?.title ?? '测试页',
      guest: options?.guest ?? false,
    },
    matched: options?.matched ?? [
      {
        meta: {
          requiresAuth: options?.requiresAuth ?? false,
          roles: options?.roles ?? [],
          scrollMode: options?.scrollMode ?? DEFAULT_SCROLL_MODE,
        },
      },
    ],
  }
}

describe('router guards', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockAuthStore.isLoggedIn = false
    mockAuthStore.user = null
    mockAuthStore.userRole = null
    mockAuthStore.fetchUserInfo.mockReset()
    mockAuthStore.logout.mockReset()
    mockAuthStore.hasRole.mockReset()
    document.body.className = ''
    document.documentElement.className = ''
    delete document.body.dataset.scrollMode
    delete document.documentElement.dataset.scrollMode
    document.body.style.overflow = ''
    document.documentElement.style.overflow = ''
    document.title = ''
  })

  it('allows public routes and applies default scroll mode + title', async () => {
    const router = createRouterMock()
    setupGuards(router as any)
    const next = vi.fn()

    await router.getBeforeEach()(createRoute({ title: '公开页' }), {}, next)

    expect(next).toHaveBeenCalledWith()
    expect(document.title).toBe(`公开页 - ${import.meta.env.VITE_APP_TITLE}`)
    expect(document.body.dataset.scrollMode).toBe(DEFAULT_SCROLL_MODE)
    expect(document.documentElement.classList.contains(SCROLL_MODE_CLASS_BY_VALUE[DEFAULT_SCROLL_MODE])).toBe(true)
  })

  it('redirects unauthenticated users to login with redirect query', async () => {
    const router = createRouterMock()
    setupGuards(router as any)
    const next = vi.fn()

    await router.getBeforeEach()(createRoute({ requiresAuth: true, fullPath: '/admin/users?page=2' }), {}, next)

    expect(next).toHaveBeenCalledWith({
      path: '/login',
      query: { redirect: '/admin/users?page=2' },
    })
  })

  it('redirects guest-only logged-in users to their dashboard after loading user info', async () => {
    mockAuthStore.isLoggedIn = true
    mockAuthStore.user = null
    mockAuthStore.userRole = 'admin'
    mockAuthStore.fetchUserInfo.mockImplementation(async () => {
      mockAuthStore.user = { id: 1, role: 'admin' }
      mockAuthStore.userRole = 'admin'
      return mockAuthStore.user
    })

    const router = createRouterMock()
    setupGuards(router as any)
    const next = vi.fn()

    await router.getBeforeEach()(createRoute({ guest: true }), {}, next)

    expect(mockAuthStore.fetchUserInfo).toHaveBeenCalled()
    expect(next).toHaveBeenCalledWith('/admin/dashboard')
  })

  it('logs out and redirects guest-only users to login when profile fetch fails', async () => {
    mockAuthStore.isLoggedIn = true
    mockAuthStore.fetchUserInfo.mockRejectedValue(new Error('boom'))

    const router = createRouterMock()
    setupGuards(router as any)
    const next = vi.fn()

    await router.getBeforeEach()(createRoute({ guest: true }), {}, next)

    expect(mockAuthStore.logout).toHaveBeenCalledWith({ redirect: false })
    expect(next).toHaveBeenCalledWith('/login')
  })

  it('logs out and redirects protected routes when user info fetch fails', async () => {
    mockAuthStore.isLoggedIn = true
    mockAuthStore.fetchUserInfo.mockRejectedValue(new Error('boom'))

    const router = createRouterMock()
    setupGuards(router as any)
    const next = vi.fn()

    await router.getBeforeEach()(createRoute({ requiresAuth: true, fullPath: '/settings' }), {}, next)

    expect(mockAuthStore.logout).toHaveBeenCalledWith({ redirect: false })
    expect(next).toHaveBeenCalledWith({
      path: '/login',
      query: { redirect: '/settings' },
    })
  })

  it('redirects role-mismatched users to their own dashboard', async () => {
    mockAuthStore.isLoggedIn = true
    mockAuthStore.user = { id: 2, role: 'student' }
    mockAuthStore.userRole = 'student'
    mockAuthStore.hasRole.mockReturnValue(false)

    const router = createRouterMock()
    setupGuards(router as any)
    const next = vi.fn()

    await router.getBeforeEach()(createRoute({ requiresAuth: true, roles: ['admin'] }), {}, next)

    expect(next).toHaveBeenCalledWith('/dashboard')
  })

  it('allows protected routes when role matches', async () => {
    mockAuthStore.isLoggedIn = true
    mockAuthStore.user = { id: 2, role: 'student' }
    mockAuthStore.userRole = 'student'
    mockAuthStore.hasRole.mockReturnValue(true)

    const router = createRouterMock()
    setupGuards(router as any)
    const next = vi.fn()

    await router.getBeforeEach()(createRoute({ requiresAuth: true, roles: ['student'] }), {}, next)

    expect(next).toHaveBeenCalledWith()
  })

  it('afterEach resets scroll locks and applies the deepest matched scroll mode', () => {
    const router = createRouterMock()
    setupGuards(router as any)

    router.getAfterEach()(createRoute({
      matched: [
        { meta: { scrollMode: SCROLL_MODE.WINDOW_SCROLL } },
        { meta: { scrollMode: SCROLL_MODE.ADMIN_CONTAINER_SCROLL } },
      ],
    }))

    expect(mockForceResetScrollLocks).toHaveBeenCalled()
    expect(document.body.dataset.scrollMode).toBe(SCROLL_MODE.ADMIN_CONTAINER_SCROLL)
    expect(document.body.style.overflow).toBe('hidden')
  })
})
