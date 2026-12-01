import { forceResetScrollLocks, lockScroll, unlockScroll } from '../scroll-lock'

describe('scroll-lock', () => {
  beforeEach(() => {
    forceResetScrollLocks()
    document.body.style.overflow = ''
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    forceResetScrollLocks()
    document.body.style.overflow = ''
  })

  it('locks and unlocks with reference counting across different sources', () => {
    document.body.style.overflow = 'auto'
    const sourceA = Symbol('source-a')
    const sourceB = Symbol('source-b')

    lockScroll(sourceA)
    expect(document.body.style.overflow).toBe('hidden')

    lockScroll(sourceB)
    expect(document.body.style.overflow).toBe('hidden')

    unlockScroll(sourceA)
    expect(document.body.style.overflow).toBe('hidden')

    unlockScroll(sourceB)
    expect(document.body.style.overflow).toBe('auto')
  })

  it('deduplicates repeated lock/unlock for the same source', () => {
    document.body.style.overflow = 'scroll'
    const source = Symbol('same-source')

    lockScroll(source)
    lockScroll(source)
    expect(document.body.style.overflow).toBe('hidden')

    unlockScroll(source)
    expect(document.body.style.overflow).toBe('scroll')

    unlockScroll(source)
    expect(document.body.style.overflow).toBe('scroll')
  })

  it('forceResetScrollLocks restores overflow and clears all active locks', () => {
    document.body.style.overflow = 'clip'
    const sourceA = Symbol('source-a')
    const sourceB = Symbol('source-b')

    lockScroll(sourceA)
    lockScroll(sourceB)
    expect(document.body.style.overflow).toBe('hidden')

    forceResetScrollLocks()
    expect(document.body.style.overflow).toBe('clip')

    unlockScroll(sourceA)
    unlockScroll(sourceB)
    expect(document.body.style.overflow).toBe('clip')
  })

  it('is SSR-safe and does not throw when window/document are unavailable', () => {
    vi.stubGlobal('window', undefined)
    vi.stubGlobal('document', undefined)

    const source = Symbol('ssr-source')

    expect(() => lockScroll(source)).not.toThrow()
    expect(() => unlockScroll(source)).not.toThrow()
    expect(() => forceResetScrollLocks()).not.toThrow()
  })

  it('falls back to clean state when DOM style operations throw', () => {
    const throwingStyle = {
      get overflow(): string {
        throw new Error('style read failed')
      },
      set overflow(_value: string) {
        throw new Error('style write failed')
      },
    }

    vi.stubGlobal('window', {} as Window & typeof globalThis)
    vi.stubGlobal(
      'document',
      {
        body: {
          style: throwingStyle,
        },
      } as unknown as Document
    )

    const badSource = Symbol('bad-source')
    expect(() => lockScroll(badSource)).not.toThrow()
    expect(() => unlockScroll(badSource)).not.toThrow()
    expect(() => forceResetScrollLocks()).not.toThrow()

    vi.unstubAllGlobals()

    document.body.style.overflow = 'auto'
    const goodSource = Symbol('good-source')
    lockScroll(goodSource)
    expect(document.body.style.overflow).toBe('hidden')
    unlockScroll(goodSource)
    expect(document.body.style.overflow).toBe('auto')
  })
})
