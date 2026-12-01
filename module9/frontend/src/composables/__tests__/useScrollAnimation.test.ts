import { ref, type Ref } from 'vue'
import { useScrollAnimation } from '../useScrollAnimation'

// Track IntersectionObserver instances and callbacks
let observerCallback: IntersectionObserverCallback
let observerOptions: IntersectionObserverInit | undefined
const observeMock = vi.fn()
const unobserveMock = vi.fn()
const disconnectMock = vi.fn()

class MockIntersectionObserver {
  constructor(callback: IntersectionObserverCallback, options?: IntersectionObserverInit) {
    observerCallback = callback
    observerOptions = options
    return {
      observe: observeMock,
      unobserve: unobserveMock,
      disconnect: disconnectMock,
    } as unknown as IntersectionObserver
  }
}

// Mock requestAnimationFrame to execute synchronously
vi.stubGlobal('requestAnimationFrame', (cb: FrameRequestCallback) => {
  cb(0)
  return 0
})

vi.stubGlobal('IntersectionObserver', MockIntersectionObserver)

// Helper to simulate lifecycle hooks
let mountedHooks: (() => void)[] = []
let unmountedHooks: (() => void)[] = []
let updatedHooks: (() => void)[] = []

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
    onUpdated: (cb: () => void) => {
      updatedHooks.push(cb)
    },
  }
})

function triggerMounted() {
  mountedHooks.forEach((cb) => cb())
}

function triggerUnmounted() {
  unmountedHooks.forEach((cb) => cb())
}

function triggerUpdated() {
  updatedHooks.forEach((cb) => cb())
}

describe('useScrollAnimation', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mountedHooks = []
    unmountedHooks = []
    updatedHooks = []
    observerCallback = null as unknown as IntersectionObserverCallback
    observerOptions = undefined
  })

  it('creates IntersectionObserver on mount with correct options', () => {
    useScrollAnimation()
    triggerMounted()

    expect(observerOptions).toEqual({
      threshold: 0.1,
      rootMargin: '0px 0px -50px 0px',
    })
  })

  it('observes all .scroll-reveal elements in document', () => {
    const el1 = document.createElement('div')
    el1.classList.add('scroll-reveal')
    const el2 = document.createElement('div')
    el2.classList.add('scroll-reveal')
    document.body.appendChild(el1)
    document.body.appendChild(el2)

    useScrollAnimation()
    triggerMounted()

    expect(observeMock).toHaveBeenCalledTimes(2)
    expect(observeMock).toHaveBeenCalledWith(el1)
    expect(observeMock).toHaveBeenCalledWith(el2)

    document.body.removeChild(el1)
    document.body.removeChild(el2)
  })

  it('observes elements within provided container ref', () => {
    const container = document.createElement('div')
    const el = document.createElement('div')
    el.classList.add('scroll-reveal')
    container.appendChild(el)

    // Also add one outside the container to ensure it's not observed
    const outsideEl = document.createElement('div')
    outsideEl.classList.add('scroll-reveal')
    document.body.appendChild(outsideEl)
    document.body.appendChild(container)

    const containerRef: Ref<HTMLElement | null> = ref(container)
    useScrollAnimation(containerRef)
    triggerMounted()

    // Should only observe the element inside the container
    expect(observeMock).toHaveBeenCalledTimes(1)
    expect(observeMock).toHaveBeenCalledWith(el)

    document.body.removeChild(container)
    document.body.removeChild(outsideEl)
  })

  it('adds is-visible class and unobserves when element intersects', () => {
    const el = document.createElement('div')
    el.classList.add('scroll-reveal')
    document.body.appendChild(el)

    useScrollAnimation()
    triggerMounted()

    // Simulate intersection
    const entry = {
      isIntersecting: true,
      target: el,
    } as unknown as IntersectionObserverEntry

    observerCallback([entry], {} as IntersectionObserver)

    expect(el.classList.contains('is-visible')).toBe(true)
    expect(unobserveMock).toHaveBeenCalledWith(el)

    document.body.removeChild(el)
  })

  it('does not add is-visible when element is not intersecting', () => {
    const el = document.createElement('div')
    el.classList.add('scroll-reveal')
    document.body.appendChild(el)

    useScrollAnimation()
    triggerMounted()

    const entry = {
      isIntersecting: false,
      target: el,
    } as unknown as IntersectionObserverEntry

    observerCallback([entry], {} as IntersectionObserver)

    expect(el.classList.contains('is-visible')).toBe(false)
    expect(unobserveMock).not.toHaveBeenCalled()

    document.body.removeChild(el)
  })

  it('disconnects observer on unmount', () => {
    useScrollAnimation()
    triggerMounted()
    triggerUnmounted()

    expect(disconnectMock).toHaveBeenCalled()
  })

  it('returns init function that can be called manually', () => {
    const { init } = useScrollAnimation()
    expect(typeof init).toBe('function')
  })

  it('observes newly rendered .scroll-reveal elements on update', () => {
    const first = document.createElement('div')
    first.classList.add('scroll-reveal')
    document.body.appendChild(first)

    useScrollAnimation()
    triggerMounted()

    expect(observeMock).toHaveBeenCalledTimes(1)
    expect(observeMock).toHaveBeenCalledWith(first)

    const second = document.createElement('div')
    second.classList.add('scroll-reveal')
    document.body.appendChild(second)

    triggerUpdated()

    expect(observeMock).toHaveBeenCalledTimes(2)
    expect(observeMock).toHaveBeenLastCalledWith(second)

    document.body.removeChild(first)
    document.body.removeChild(second)
  })
})
