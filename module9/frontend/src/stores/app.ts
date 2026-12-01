import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useAppStore = defineStore('app', () => {
  let storedDark = false
  try { storedDark = localStorage.getItem('dark-mode') === 'true' } catch {}
  let storedSidebarCollapsed = false
  try { storedSidebarCollapsed = localStorage.getItem('sidebar-collapsed') === 'true' } catch {}
  const isDark = ref(storedDark)
  const sidebarCollapsed = ref(storedSidebarCollapsed)

  // Apply initial dark class
  document.documentElement.classList.toggle('dark', isDark.value)

  function toggleDark() {
    isDark.value = !isDark.value
    document.documentElement.classList.toggle('dark', isDark.value)
    try { localStorage.setItem('dark-mode', String(isDark.value)) } catch {}
  }

  function toggleSidebar() {
    sidebarCollapsed.value = !sidebarCollapsed.value
    try { localStorage.setItem('sidebar-collapsed', String(sidebarCollapsed.value)) } catch {}
  }

  function setSidebarCollapsed(collapsed: boolean) {
    sidebarCollapsed.value = collapsed
    try { localStorage.setItem('sidebar-collapsed', String(sidebarCollapsed.value)) } catch {}
  }

  return {
    isDark,
    sidebarCollapsed,
    toggleDark,
    toggleSidebar,
    setSidebarCollapsed,
  }
})
