import { useRealtime } from '../useRealtime'

// --- Mock EventSource ---
type EventSourceListener = ((event: MessageEvent) => void) | null

interface MockEventSourceInstance {
  onopen: (() => void) | null
  onmessage: EventSourceListener
  onerror: (() => void) | null
  close: ReturnType<typeof vi.fn>
  url: string
  withCredentials: boolean
}

let mockEventSourceInstance: MockEventSourceInstance
const constructorCalls: Array<{ url: string; options?: { withCredentials?: boolean } }> = []

class MockEventSource {
  onopen: (() => void) | null = null
  onmessage: EventSourceListener = null
  onerror: (() => void) | null = null
  close = vi.fn()
  url: string
  withCredentials: boolean

  constructor(url: string, options?: { withCredentials?: boolean }) {
    this.url = url
    this.withCredentials = options?.withCredentials ?? false
    constructorCalls.push({ url, options })
    mockEventSourceInstance = this
  }
}

vi.stubGlobal('EventSource', MockEventSource)

// --- Lifecycle hook capture ---
let mountedHooks: (() => void)[] = []
let unmountedHooks: (() => void)[] = []

vi.mock('vue', async () => {
  const actual = await vi.importActual<typeof import('vue')>('vue')
  return {
    ...actual,
    onMounted: (cb: () => void) => {
      mountedHooks.push(cb)
    },
    onUnmounted: (cb: () => void) => {
      unmountedHooks.push(cb)
    },
  }
})

function triggerMounted() {
  mountedHooks.forEach((cb) => cb())
}

function triggerUnmounted() {
  unmountedHooks.forEach((cb) => cb())
}

describe('useRealtime', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.useFakeTimers()
    mountedHooks = []
    unmountedHooks = []
    constructorCalls.length = 0
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('creates EventSource with correct URL and credentials on mount', () => {
    useRealtime('http://localhost:8080/api/usage/realtime/stream')
    triggerMounted()

    expect(constructorCalls).toHaveLength(1)
    expect(constructorCalls[0]).toEqual({
      url: 'http://localhost:8080/api/usage/realtime/stream',
      options: { withCredentials: true },
    })
  })

  it('respects withCredentials parameter', () => {
    useRealtime('http://example.com/sse', false)
    triggerMounted()

    expect(constructorCalls).toHaveLength(1)
    expect(constructorCalls[0]).toEqual({
      url: 'http://example.com/sse',
      options: { withCredentials: false },
    })
  })

  it('sets connected to true on open', () => {
    const { connected } = useRealtime('http://example.com/sse')
    triggerMounted()

    expect(connected.value).toBe(false)

    mockEventSourceInstance.onopen!()

    expect(connected.value).toBe(true)
  })

  it('parses JSON data from messages', () => {
    const { data } = useRealtime('http://example.com/sse')
    triggerMounted()

    const payload = { status: 'in-use', equipmentId: 1 }
    const event = { data: JSON.stringify(payload) } as MessageEvent

    mockEventSourceInstance.onmessage!(event)

    expect(data.value).toEqual(payload)
  })

  it('stores raw data when JSON parsing fails', () => {
    const { data } = useRealtime('http://example.com/sse')
    triggerMounted()

    const event = { data: 'not-json' } as MessageEvent

    mockEventSourceInstance.onmessage!(event)

    expect(data.value).toBe('not-json')
  })

  it('sets connected to false and closes on error', () => {
    const { connected } = useRealtime('http://example.com/sse')
    triggerMounted()

    mockEventSourceInstance.onopen!()
    expect(connected.value).toBe(true)

    mockEventSourceInstance.onerror!()

    expect(connected.value).toBe(false)
    expect(mockEventSourceInstance.close).toHaveBeenCalled()
  })

  it('attempts reconnection after 5 seconds on error', () => {
    useRealtime('http://example.com/sse')
    triggerMounted()

    // Initial EventSource creation
    expect(constructorCalls).toHaveLength(1)

    // Trigger error
    mockEventSourceInstance.onerror!()

    // Not yet reconnected
    expect(constructorCalls).toHaveLength(1)

    // Advance timer by 5 seconds
    vi.advanceTimersByTime(5000)

    // Should have reconnected
    expect(constructorCalls).toHaveLength(2)
  })

  it('clears previous reconnect timer on subsequent errors', () => {
    useRealtime('http://example.com/sse')
    triggerMounted()

    // First error
    mockEventSourceInstance.onerror!()

    // Second error before reconnect timer fires
    vi.advanceTimersByTime(3000)
    mockEventSourceInstance.onerror!()

    // Advance past first timer (5s from start) - should NOT cause extra reconnect
    vi.advanceTimersByTime(2000)
    expect(constructorCalls).toHaveLength(1)

    // Advance to when second timer fires (5s from second error)
    vi.advanceTimersByTime(3000)
    expect(constructorCalls).toHaveLength(2)
  })

  it('disconnect closes EventSource and stops reconnection', () => {
    const { disconnect, connected } = useRealtime('http://example.com/sse')
    triggerMounted()

    mockEventSourceInstance.onopen!()
    expect(connected.value).toBe(true)

    disconnect()

    expect(connected.value).toBe(false)
    expect(mockEventSourceInstance.close).toHaveBeenCalled()
  })

  it('disconnect cancels pending reconnect timer', () => {
    const { disconnect } = useRealtime('http://example.com/sse')
    triggerMounted()

    // Trigger error to schedule reconnect
    mockEventSourceInstance.onerror!()

    // Disconnect before reconnect fires
    disconnect()

    // Advance timer - should NOT reconnect
    vi.advanceTimersByTime(10000)
    expect(constructorCalls).toHaveLength(1)
  })

  it('reconnect function creates new connection', () => {
    const { reconnect } = useRealtime('http://example.com/sse')
    triggerMounted()

    expect(constructorCalls).toHaveLength(1)

    reconnect()

    expect(constructorCalls).toHaveLength(2)
  })

  it('reconnect closes previous EventSource before creating new one', () => {
    const { reconnect } = useRealtime('http://example.com/sse')
    triggerMounted()

    const firstClose = mockEventSourceInstance.close

    reconnect()

    expect(firstClose).toHaveBeenCalled()
  })

  it('cleans up on unmount', () => {
    useRealtime('http://example.com/sse')
    triggerMounted()

    triggerUnmounted()

    expect(mockEventSourceInstance.close).toHaveBeenCalled()
  })

  it('returns connected, data, disconnect, and reconnect', () => {
    const result = useRealtime('http://example.com/sse')

    expect(result).toHaveProperty('connected')
    expect(result).toHaveProperty('data')
    expect(result).toHaveProperty('disconnect')
    expect(result).toHaveProperty('reconnect')
  })
})
