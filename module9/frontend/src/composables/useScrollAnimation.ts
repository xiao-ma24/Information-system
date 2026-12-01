import { onMounted, onUnmounted, onUpdated, type Ref } from 'vue'

export function useScrollAnimation(containerRef?: Ref<HTMLElement | null>) {
  let observer: IntersectionObserver | null = null
  const observedElements = new WeakSet<Element>()

  function ensureObserver() {
    if (observer) return

    if (typeof window === 'undefined' || !('IntersectionObserver' in window)) {
      return
    }

    observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-visible')
            observer?.unobserve(entry.target)
            observedElements.delete(entry.target)
          }
        })
      },
      { threshold: 0.1, rootMargin: '0px 0px -50px 0px' }
    )
  }

  function init() {
    ensureObserver()
    const root = containerRef?.value ?? document
    const elements = root.querySelectorAll('.scroll-reveal')

    if (!observer) {
      elements.forEach((el) => el.classList.add('is-visible'))
      return
    }

    elements.forEach((el) => {
      if (el.classList.contains('is-visible') || observedElements.has(el)) {
        return
      }
      observer.observe(el)
      observedElements.add(el)
    })
  }

  function scheduleInit() {
    requestAnimationFrame(() => {
      init()
    })
  }

  onMounted(() => {
    scheduleInit()
  })

  onUpdated(() => {
    scheduleInit()
  })

  onUnmounted(() => {
    observer?.disconnect()
    observer = null
  })

  return { init }
}
