import { ref, onMounted, onUnmounted } from 'vue'

export function useRealtime(url: string, withCredentials = true) {
  const connected = ref(false)
  const data = ref<unknown>(null)
  let eventSource: EventSource | null = null
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null

  function connect() {
    if (eventSource) eventSource.close()

    eventSource = new EventSource(url, { withCredentials })

    eventSource.onopen = () => {
      connected.value = true
    }

    eventSource.onmessage = (event) => {
      try {
        data.value = JSON.parse(event.data)
      } catch {
        data.value = event.data
      }
    }

    eventSource.onerror = () => {
      connected.value = false
      eventSource?.close()
      if (reconnectTimer) clearTimeout(reconnectTimer)
      reconnectTimer = setTimeout(connect, 5000)
    }
  }

  function disconnect() {
    if (reconnectTimer) clearTimeout(reconnectTimer)
    eventSource?.close()
    eventSource = null
    connected.value = false
  }

  onMounted(connect)
  onUnmounted(disconnect)

  return { connected, data, disconnect, reconnect: connect }
}
