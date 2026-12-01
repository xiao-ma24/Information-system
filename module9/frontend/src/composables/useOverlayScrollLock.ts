import { onUnmounted } from 'vue'
import { lockScroll, unlockScroll } from '@/utils/scroll-lock'

export function useOverlayScrollLock(source: unknown = Symbol('overlay-scroll-lock')) {
  let isLocked = false

  function lock(): void {
    if (isLocked) {
      return
    }

    lockScroll(source)
    isLocked = true
  }

  function unlock(): void {
    if (!isLocked) {
      return
    }

    unlockScroll(source)
    isLocked = false
  }

  onUnmounted(() => {
    unlock()
  })

  return { lock, unlock }
}
