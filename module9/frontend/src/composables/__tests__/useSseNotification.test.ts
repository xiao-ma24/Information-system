import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore } from '@/stores/auth'

// Module-level state tracking
let eventSourceInstances: MockEventSource[] = []

class MockEventSource {
  url: string
  listeners: Record<string, Function[]> = {}
  onopen: (() => void) | null = null
  onerror: (() => void) | null = null
  close = vi.fn()

  constructor(url: string) {
    this.url = url
    eventSourceInstances.push(this)
  }

  addEventListener(event: string, handler: Function) {
    if (!this.listeners[event]) this.listeners[event] = []
    this.listeners[event].push(handler)
  }
}

vi.stubGlobal('EventSource', MockEventSource)

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual('@tanstack/vue-query')
  return { ...actual, useQueryClient: () => ({ invalidateQueries: vi.fn() }) }
})

vi.mock('@/api/query-keys', () => ({
  notificationKeys: { root: (userId: number | null) => ['notifications', userId] },
}))

vi.mock('@/api/paths', () => ({
  NOTIFICATION_API_PATHS: { stream: '/notifications/stream' },
}))

// Must mock onUnmounted since we're not in a component context
vi.mock('vue', async () => {
  const actual = await vi.importActual<typeof import('vue')>('vue')
  return { ...actual, onUnmounted: vi.fn() }
})

describe('useSseNotification', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    eventSourceInstances = []
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.clearAllMocks()
  })

  it('does not connect when no access token', async () => {
    const authStore = useAuthStore()
    authStore.accessToken = ''

    const { useSseNotification } = await import('../useSseNotification')
    useSseNotification()

    expect(eventSourceInstances).toHaveLength(0)
  })

  it('connects EventSource when access token exists', async () => {
    const authStore = useAuthStore()
    authStore.accessToken = 'test-token'

    // Re-import to get fresh module state
    vi.resetModules()
    const mod = await import('../useSseNotification')
    mod.useSseNotification()

    expect(eventSourceInstances.length).toBeGreaterThanOrEqual(1)
    const es = eventSourceInstances[eventSourceInstances.length - 1]
    expect(es.url).toContain('test-token')
  })

  it('closes EventSource on disconnect', async () => {
    const authStore = useAuthStore()
    authStore.accessToken = 'test-token'

    vi.resetModules()
    const mod = await import('../useSseNotification')
    mod.useSseNotification()

    const es = eventSourceInstances[eventSourceInstances.length - 1]
    // Simulate triggering onerror which calls disconnectSse internally
    es.onerror?.()

    expect(es.close).toHaveBeenCalled()
  })
})
