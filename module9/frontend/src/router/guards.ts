import type { RouteLocationNormalized, Router } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getDashboardPathByRole } from '@/constants/roles'
import {
  ALL_SCROLL_MODE_CLASSES,
  DEFAULT_SCROLL_MODE,
  SCROLL_MODE,
  SCROLL_MODE_CLASS_BY_VALUE,
  SCROLL_MODE_DATASET_KEY,
  type ScrollMode,
} from '@/constants/scroll'
import { forceResetScrollLocks } from '@/utils/scroll-lock'

function canUseDOM(): boolean {
  return typeof document !== 'undefined' && document.body !== null
}

function isScrollMode(value: unknown): value is ScrollMode {
  return value === SCROLL_MODE.ADMIN_CONTAINER_SCROLL || value === SCROLL_MODE.WINDOW_SCROLL
}

function resolveRouteScrollMode(to: RouteLocationNormalized): ScrollMode {
  for (let index = to.matched.length - 1; index >= 0; index -= 1) {
    const scrollMode = to.matched[index].meta.scrollMode
    if (isScrollMode(scrollMode)) {
      return scrollMode
    }
  }

  return DEFAULT_SCROLL_MODE
}

function setElementScrollMode(target: HTMLElement, mode: ScrollMode): void {
  for (const className of ALL_SCROLL_MODE_CLASSES) {
    target.classList.remove(className)
  }

  target.classList.add(SCROLL_MODE_CLASS_BY_VALUE[mode])
  target.dataset[SCROLL_MODE_DATASET_KEY] = mode
}

function applyScrollMode(mode: ScrollMode): void {
  if (!canUseDOM()) {
    return
  }

  const { documentElement, body } = document
  const overflow = mode === SCROLL_MODE.ADMIN_CONTAINER_SCROLL ? 'hidden' : ''

  setElementScrollMode(documentElement, mode)
  setElementScrollMode(body, mode)

  documentElement.style.overflow = overflow
  body.style.overflow = overflow
}

export function setupGuards(router: Router) {
  router.beforeEach(async (to, _from, next) => {
    const authStore = useAuthStore()
    const requiresAuth = to.matched.some((r) => r.meta.requiresAuth)
    const isGuestOnly = to.meta.guest === true

    applyScrollMode(resolveRouteScrollMode(to))
    document.title = `${to.meta.title ?? ''} - ${import.meta.env.VITE_APP_TITLE}`

    if (import.meta.env.VITE_CAMPUS_AUTH === 'true' && (requiresAuth || isGuestOnly)) {
      if (!authStore.user) {
        try {
          await authStore.fetchUserInfo()
        } catch (error) {
          const response = (error as { response?: { status: number; data?: { message?: string } } }).response
          if (response?.status === 401) {
            location.assign('/')
          } else {
            window.alert(response?.data?.message || '实验室系统暂不可用')
            location.assign('/portal.html')
          }
          next(false)
          return
        }
      }
      if (isGuestOnly) {
        next(getDashboardPathByRole(authStore.userRole))
        return
      }
    }

    if (isGuestOnly && authStore.isLoggedIn) {
      if (!authStore.user) {
        try {
          await authStore.fetchUserInfo()
        } catch {
          authStore.logout({ redirect: false })
          next('/login')
          return
        }
      }
      const role = authStore.userRole
      next(getDashboardPathByRole(role))
      return
    }

    if (!requiresAuth) {
      next()
      return
    }

    if (!authStore.isLoggedIn) {
      next({ path: '/login', query: { redirect: to.fullPath } })
      return
    }

    if (!authStore.user) {
      try {
        await authStore.fetchUserInfo()
      } catch {
        authStore.logout({ redirect: false })
        next({ path: '/login', query: { redirect: to.fullPath } })
        return
      }
    }

    const requiredRoles = to.matched
      .flatMap((r) => (r.meta.roles as string[]) ?? [])
      .filter(Boolean)

    if (requiredRoles.length > 0 && !authStore.hasRole(requiredRoles)) {
      const role = authStore.userRole
      next(getDashboardPathByRole(role))
      return
    }

    next()
  })

  router.afterEach((to) => {
    forceResetScrollLocks()
    applyScrollMode(resolveRouteScrollMode(to))
  })
}
