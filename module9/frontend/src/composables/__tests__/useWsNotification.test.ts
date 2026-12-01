import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore } from '@/stores/auth'
import type { UserInfo } from '@/api/types/user'

let webSocketInstances: MockWebSocket[] = []
let pageQueryKeys: unknown[][] = []

const mockSetQueryData = vi.fn()
const mockInvalidateQueries = vi.fn()
const mockFindAll = vi.fn(() => pageQueryKeys.map((queryKey) => ({ queryKey })))

class MockWebSocket {
  url: string
  onopen: (() => void) | null = null
  onmessage: ((event: MessageEvent) => void) | null = null
  onerror: ((event: Event) => void) | null = null
  onclose: ((event: CloseEvent) => void) | null = null
  close = vi.fn()

  constructor(url: string) {
    this.url = url
    webSocketInstances.push(this)
  }
}

vi.stubGlobal('WebSocket', MockWebSocket)

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({
      setQueryData: mockSetQueryData,
      invalidateQueries: mockInvalidateQueries,
      getQueryCache: () => ({
        findAll: mockFindAll,
      }),
    }),
  }
})

vi.mock('@/api/query-keys', () => ({
  notificationKeys: {
    root: (userId: number | null) => ['notifications', userId],
    list: (userId: number | null) => ['notifications', userId, 'list'],
    unreadCount: (userId: number | null) => ['notifications', userId, 'unreadCount'],
    page: (userId: number | null, params: Record<string, unknown>) =>
      ['notifications', userId, 'page', params],
  },
  reservationKeys: { root: ['reservations'] },
  orderKeys: { root: ['order'] },
  reviewKeys: { root: ['reviews'] },
  dashboardKeys: { root: ['dashboard'] },
}))

vi.mock('vue', async () => {
  const actual = await vi.importActual<typeof import('vue')>('vue')
  return { ...actual, onUnmounted: vi.fn() }
})

function createUser(id: number): UserInfo {
  return {
    id,
    username: `user-${id}`,
    realName: `User ${id}`,
    email: `user${id}@example.com`,
    phone: '13800138000',
    role: 'student',
    department: 'Computer Science',
    creditScore: 100,
    status: 'active',
    createdAt: '2026-01-01T00:00:00',
    permissions: [],
  }
}

describe('useWsNotification', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    webSocketInstances = []
    pageQueryKeys = []
    vi.useFakeTimers()
    vi.clearAllMocks()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('does not connect when no access token', async () => {
    const authStore = useAuthStore()
    authStore.accessToken = null

    vi.resetModules()
    const { useWsNotification } = await import('../useWsNotification')
    useWsNotification()

    expect(webSocketInstances).toHaveLength(0)
  })

  it('connects WebSocket when access token exists', async () => {
    const authStore = useAuthStore()
    authStore.accessToken = 'test-token'
    authStore.setUser(createUser(101))

    vi.resetModules()
    const { useWsNotification } = await import('../useWsNotification')
    useWsNotification()

    expect(webSocketInstances.length).toBeGreaterThanOrEqual(1)
    expect(webSocketInstances[0].url).toContain('/notifications/ws?token=test-token')
  })

  it('does not connect when access token exists but user not ready', async () => {
    const authStore = useAuthStore()
    authStore.accessToken = 'test-token'
    authStore.user = null

    vi.resetModules()
    const { useWsNotification } = await import('../useWsNotification')
    useWsNotification()

    expect(webSocketInstances).toHaveLength(0)
  })

  it('updates notification cache and invalidates queries after receiving notification message', async () => {
    const authStore = useAuthStore()
    authStore.accessToken = 'test-token'
    authStore.setUser(createUser(101))
    pageQueryKeys = [['notifications', 101, 'page', { page: 1, size: 12 }]]

    vi.resetModules()
    const { useWsNotification } = await import('../useWsNotification')
    useWsNotification()

    const ws = webSocketInstances[0]
    ws.onmessage?.({
      data: JSON.stringify({
        type: 'notification',
        data: {
          id: 99,
          title: 'Test',
          content: 'Payload',
          type: 'system',
          read: false,
          reservationId: null,
          createdAt: '2026-03-07T00:00:00',
        },
      }),
    } as MessageEvent)

    expect(mockSetQueryData).toHaveBeenCalledWith(
      ['notifications', 101, 'list'],
      expect.any(Function),
    )
    expect(mockSetQueryData).toHaveBeenCalledWith(
      ['notifications', 101, 'unreadCount'],
      expect.any(Function),
    )
    expect(mockSetQueryData).toHaveBeenCalledWith(
      ['notifications', 101, 'page', { page: 1, size: 12 }],
      expect.any(Function),
    )

    expect(mockInvalidateQueries).not.toHaveBeenCalled()
    vi.advanceTimersByTime(300)

    expect(mockInvalidateQueries).toHaveBeenCalledWith({ queryKey: ['notifications', 101] })
  })

  it('closes websocket and reconnects after onerror', async () => {
    const authStore = useAuthStore()
    authStore.accessToken = 'test-token'
    authStore.setUser(createUser(102))

    vi.resetModules()
    const { useWsNotification } = await import('../useWsNotification')
    useWsNotification()

    const ws = webSocketInstances[0]
    ws.onerror?.(new Event('error'))

    expect(ws.close).toHaveBeenCalled()
    expect(webSocketInstances).toHaveLength(1)

    vi.advanceTimersByTime(1000)

    expect(webSocketInstances).toHaveLength(2)
  })
})
