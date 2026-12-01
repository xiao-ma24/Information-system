import { watch, computed, onUnmounted } from 'vue'
import { useQueryClient } from '@tanstack/vue-query'
import { useAuthStore } from '@/stores/auth'
import {
  notificationKeys,
  reservationKeys,
  orderKeys,
  reviewKeys,
  dashboardKeys,
} from '@/api/query-keys'
import { NOTIFICATION_API_PATHS } from '@/api/paths'

const INITIAL_DELAY_MS = 1000
const MAX_DELAY_MS = 60000
const SLOW_RECONNECT_MS = 60000
const MAX_CONSECUTIVE_FAILURES = 5
const DEBOUNCE_MS = 300

let eventSource: EventSource | null = null
let reconnectTimer: ReturnType<typeof setTimeout> | null = null
let consecutiveFailures = 0
let currentDelay = INITIAL_DELAY_MS

function resetBackoff() {
  consecutiveFailures = 0
  currentDelay = INITIAL_DELAY_MS
}

function nextDelay(): number {
  const delay = currentDelay
  currentDelay = Math.min(currentDelay * 2, MAX_DELAY_MS)
  return delay
}

export function useSseNotification() {
  const authStore = useAuthStore()
  const queryClient = useQueryClient()
  const currentUserId = computed(() => authStore.user?.id ?? null)
  const campusAuth = import.meta.env.VITE_CAMPUS_AUTH === 'true'

  let debounceTimer: ReturnType<typeof setTimeout> | null = null

  function invalidateAll() {
    queryClient.invalidateQueries({ queryKey: notificationKeys.root(currentUserId.value) })
    queryClient.invalidateQueries({ queryKey: [...reservationKeys.root] })
    queryClient.invalidateQueries({ queryKey: [...orderKeys.root] })
    queryClient.invalidateQueries({ queryKey: [...reviewKeys.root] })
    queryClient.invalidateQueries({ queryKey: [...dashboardKeys.root] })
  }

  function debouncedInvalidateAll() {
    if (debounceTimer) clearTimeout(debounceTimer)
    debounceTimer = setTimeout(invalidateAll, DEBOUNCE_MS)
  }

  function connectSse() {
    if (!authStore.isLoggedIn) return
    disconnectSse()

    const baseUrl = import.meta.env.VITE_API_BASE_URL as string
    const endpoint = `${baseUrl}${NOTIFICATION_API_PATHS.stream}`
    const url = campusAuth ? endpoint : `${endpoint}?token=${encodeURIComponent(authStore.accessToken ?? '')}`
    eventSource = new EventSource(url)

    eventSource.addEventListener('notification', debouncedInvalidateAll)

    eventSource.onopen = () => {
      resetBackoff()
    }

    eventSource.onerror = () => {
      disconnectSse()
      consecutiveFailures++

      if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
        reconnectTimer = setTimeout(() => {
          resetBackoff()
          connectSse()
        }, SLOW_RECONNECT_MS)
        return
      }

      const delay = nextDelay()
      reconnectTimer = setTimeout(connectSse, delay)
    }
  }

  function disconnectSse() {
    if (debounceTimer) {
      clearTimeout(debounceTimer)
      debounceTimer = null
    }
    if (reconnectTimer) {
      clearTimeout(reconnectTimer)
      reconnectTimer = null
    }
    if (eventSource) {
      eventSource.close()
      eventSource = null
    }
  }

  watch(
    () => [authStore.isLoggedIn, authStore.accessToken] as const,
    ([loggedIn]) => {
      if (loggedIn) {
        resetBackoff()
        connectSse()
      } else {
        disconnectSse()
        resetBackoff()
      }
    },
  )

  if (authStore.isLoggedIn) {
    connectSse()
  }

  onUnmounted(() => {
    disconnectSse()
    resetBackoff()
  })
}
