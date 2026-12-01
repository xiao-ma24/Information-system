import { forceResetScrollLocks } from '@/utils/scroll-lock'
import { useOverlayScrollLock } from '../useOverlayScrollLock'

let unmountedHooks: (() => void)[] = []

vi.mock('vue', async () => {
  const actual = await vi.importActual<typeof import('vue')>('vue')
  return {
    ...actual,
    onUnmounted: (cb: () => void) => {
      unmountedHooks.push(cb)
    },
  }
})

function triggerUnmounted(index?: number) {
  if (typeof index === 'number') {
    unmountedHooks[index]?.()
    return
  }

  unmountedHooks.forEach((cb) => cb())
}

describe('useOverlayScrollLock', () => {
  beforeEach(() => {
    unmountedHooks = []
    forceResetScrollLocks()
    document.body.style.overflow = ''
  })

  afterEach(() => {
    forceResetScrollLocks()
    document.body.style.overflow = ''
  })

  it('is idempotent for repeated lock/unlock calls from one instance', () => {
    document.body.style.overflow = 'auto'
    const { lock, unlock } = useOverlayScrollLock(Symbol('overlay'))

    lock()
    lock()
    expect(document.body.style.overflow).toBe('hidden')

    unlock()
    expect(document.body.style.overflow).toBe('auto')

    unlock()
    expect(document.body.style.overflow).toBe('auto')
  })

  it('releases scroll lock automatically on unmount', () => {
    const { lock } = useOverlayScrollLock(Symbol('overlay'))

    lock()
    expect(document.body.style.overflow).toBe('hidden')

    triggerUnmounted(0)
    expect(document.body.style.overflow).toBe('')
  })

  it('unmount cleanup only unlocks its own source', () => {
    document.body.style.overflow = 'scroll'

    const first = useOverlayScrollLock(Symbol('first'))
    const second = useOverlayScrollLock(Symbol('second'))

    first.lock()
    second.lock()
    expect(document.body.style.overflow).toBe('hidden')

    triggerUnmounted(0)
    expect(document.body.style.overflow).toBe('hidden')

    triggerUnmounted(1)
    expect(document.body.style.overflow).toBe('scroll')
  })
})
