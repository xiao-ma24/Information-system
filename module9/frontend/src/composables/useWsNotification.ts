import { watch, computed, onUnmounted } from 'vue'
import { useQueryClient } from '@tanstack/vue-query'
import type { Notification } from '@/api/types/notification'
import { useAuthStore } from '@/stores/auth'
import {
  notificationKeys,
  reservationKeys,
  orderKeys,
  reviewKeys,
  dashboardKeys,
} from '@/api/query-keys'

const INITIAL_DELAY_MS = 1000
const MAX_DELAY_MS = 60000
const SLOW_RECONNECT_MS = 60000
const MAX_CONSECUTIVE_FAILURES = 5
const DEBOUNCE_MS = 300
const DEFAULT_PAGE_SIZE = 10

let webSocket: WebSocket | null = null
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

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function hasRecords(value: unknown): value is Record<string, unknown> & { records: Notification[] } {
  return isRecord(value) && Array.isArray(value.records)
}

function createDefaultPageResult(notification: Notification, size = DEFAULT_PAGE_SIZE) {
  return {
    records: [notification],
    total: 1,
    page: 1,
    size,
    pages: 1,
  }
}

function patchPageResult(
  pageResult: Record<string, unknown> & { records: Notification[] },
  notification: Notification,
  page = 1,
  size = DEFAULT_PAGE_SIZE,
) {
  const existingRecords = pageResult.records
  const exists = existingRecords.some((item) => item.id === notification.id)
  const mergedRecords = [notification, ...existingRecords.filter((item) => item.id !== notification.id)]
  const nextRecords = page === 1 ? mergedRecords.slice(0, size) : existingRecords
  const baseTotal = typeof pageResult.total === 'number' ? pageResult.total : existingRecords.length
  const nextTotal = exists ? baseTotal : baseTotal + 1
  const nextPages =
    typeof pageResult.pages === 'number' && size > 0
      ? Math.max(1, Math.ceil(nextTotal / size))
      : pageResult.pages

  return {
    ...pageResult,
    records: nextRecords,
    total: nextTotal,
    ...(typeof nextPages === 'number' ? { pages: nextPages } : {}),
  }
}

function updateListCache(oldData: unknown, notification: Notification): unknown {
  if (oldData === undefined) {
    return {
      data: {
        code: 200,
        message: 'ok',
        data: createDefaultPageResult(notification),
      },
    }
  }

  if (!isRecord(oldData)) return oldData

  const data = oldData.data
  if (isRecord(data)) {
    const nestedData = data.data
    if (hasRecords(nestedData)) {
      const size =
        typeof nestedData.size === 'number' && nestedData.size > 0
          ? nestedData.size
          : DEFAULT_PAGE_SIZE
      return {
        ...oldData,
        data: {
          ...data,
          data: patchPageResult(nestedData, notification, 1, size),
        },
      }
    }
    if (hasRecords(data)) {
      const size =
        typeof data.size === 'number' && data.size > 0 ? data.size : DEFAULT_PAGE_SIZE
      return {
        ...oldData,
        data: patchPageResult(data, notification, 1, size),
      }
    }
  }

  if (hasRecords(oldData)) {
    const size =
      typeof oldData.size === 'number' && oldData.size > 0
        ? oldData.size
        : DEFAULT_PAGE_SIZE
    return patchPageResult(oldData, notification, 1, size)
  }

  return oldData
}

function updateUnreadCache(oldData: unknown, notification: Notification): unknown {
  if (notification.read) return oldData

  if (oldData === undefined) {
    return {
      data: {
        code: 200,
        message: 'ok',
        data: 1,
      },
    }
  }

  if (typeof oldData === 'number') {
    return oldData + 1
  }

  if (!isRecord(oldData)) return oldData

  const data = oldData.data
  if (isRecord(data) && typeof data.data === 'number') {
    return {
      ...oldData,
      data: {
        ...data,
        data: data.data + 1,
      },
    }
  }

  if (typeof data === 'number') {
    return {
      ...oldData,
      data: data + 1,
    }
  }

  return oldData
}

function getPageAndSize(params: unknown, notification: Notification) {
  if (!isRecord(params)) {
    return { page: 1, size: DEFAULT_PAGE_SIZE, match: true }
  }

  const page = typeof params.page === 'number' && params.page > 0 ? params.page : 1
  const size = typeof params.size === 'number' && params.size > 0 ? params.size : DEFAULT_PAGE_SIZE
  const typeMatches = typeof params.type === 'string' ? params.type === notification.type : true
  const readMatches = typeof params.read === 'boolean' ? params.read === notification.read : true

  return { page, size, match: typeMatches && readMatches }
}

function parseNotificationMessage(raw: unknown): Notification | null {
  if (typeof raw !== 'string') return null

  try {
    const parsed = JSON.parse(raw) as { type?: unknown; data?: unknown }
    if (parsed.type !== 'notification' || !isRecord(parsed.data)) return null
    if (typeof parsed.data.id !== 'number') return null
    return parsed.data as Notification
  } catch {
    return null
  }
}

function buildWebSocketUrl(token: string | null) {
  const baseUrl = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '/api'
  const normalizedBase = baseUrl.endsWith('/') ? baseUrl.slice(0, -1) : baseUrl
  const endpoint = new URL(`${normalizedBase}/notifications/ws`, window.location.origin)
  endpoint.protocol = endpoint.protocol === 'https:' ? 'wss:' : 'ws:'
  if (token) endpoint.searchParams.set('token', token)
  return endpoint.toString()
}

export function useWsNotification() {
  const authStore = useAuthStore()
  const queryClient = useQueryClient()
  const currentUserId = computed(() => authStore.user?.id ?? null)
  const ready = computed(() => authStore.isLoggedIn && currentUserId.value !== null)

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

  function updateNotificationCaches(notification: Notification) {
    const userId = currentUserId.value
    const rootKey = notificationKeys.root(userId)

    queryClient.setQueryData(notificationKeys.list(userId), (oldData: unknown) =>
      updateListCache(oldData, notification),
    )
    queryClient.setQueryData(notificationKeys.unreadCount(userId), (oldData: unknown) =>
      updateUnreadCache(oldData, notification),
    )

    const pageQueries = queryClient.getQueryCache().findAll({ queryKey: rootKey, exact: false })
    for (const query of pageQueries) {
      const key = query.queryKey
      if (!Array.isArray(key) || key[2] !== 'page') continue

      const { page, size, match } = getPageAndSize(key[3], notification)
      if (!match) continue

      queryClient.setQueryData(key, (oldData: unknown) => {
        if (oldData === undefined) {
          return page === 1 ? createDefaultPageResult(notification, size) : oldData
        }

        if (hasRecords(oldData)) {
          return patchPageResult(oldData, notification, page, size)
        }

        if (isRecord(oldData) && hasRecords(oldData.data)) {
          return {
            ...oldData,
            data: patchPageResult(oldData.data, notification, page, size),
          }
        }

        if (isRecord(oldData) && isRecord(oldData.data) && hasRecords(oldData.data.data)) {
          return {
            ...oldData,
            data: {
              ...oldData.data,
              data: patchPageResult(oldData.data.data, notification, page, size),
            },
          }
        }

        return oldData
      })
    }
  }

  function disconnectWebSocket() {
    if (debounceTimer) {
      clearTimeout(debounceTimer)
      debounceTimer = null
    }
    if (reconnectTimer) {
      clearTimeout(reconnectTimer)
      reconnectTimer = null
    }
    if (webSocket) {
      webSocket.close()
      webSocket = null
    }
  }

  function connectWebSocket() {
    if (!ready.value) return

    disconnectWebSocket()

    const ws = new WebSocket(buildWebSocketUrl(import.meta.env.VITE_CAMPUS_AUTH === 'true' ? null : authStore.accessToken))
    webSocket = ws

    const handleConnectionFailure = () => {
      if (webSocket !== ws) return

      disconnectWebSocket()
      consecutiveFailures++

      if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
        reconnectTimer = setTimeout(() => {
          resetBackoff()
          connectWebSocket()
        }, SLOW_RECONNECT_MS)
        return
      }

      const delay = nextDelay()
      reconnectTimer = setTimeout(connectWebSocket, delay)
    }

    ws.onopen = () => {
      if (webSocket !== ws) return
      resetBackoff()
    }

    ws.onmessage = (event) => {
      if (webSocket !== ws) return

      const notification = parseNotificationMessage(event.data)
      if (!notification) return

      updateNotificationCaches(notification)
      debouncedInvalidateAll()
    }

    ws.onerror = handleConnectionFailure
    ws.onclose = handleConnectionFailure
  }

  watch(
    () => [ready.value, authStore.accessToken, currentUserId.value] as const,
    ([connected]) => {
      if (connected) {
        resetBackoff()
        connectWebSocket()
      } else {
        disconnectWebSocket()
        resetBackoff()
      }
    },
  )

  if (ready.value) {
    connectWebSocket()
  }

  onUnmounted(() => {
    disconnectWebSocket()
    resetBackoff()
  })
}
