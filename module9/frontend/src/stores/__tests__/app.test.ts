import { setActivePinia, createPinia } from 'pinia'
import { useAppStore } from '../app'

describe('useAppStore', () => {
  beforeEach(() => {
    localStorage.removeItem('dark-mode')
    localStorage.removeItem('sidebar-collapsed')
    setActivePinia(createPinia())
    document.documentElement.classList.remove('dark')
  })

  describe('initial state', () => {
    it('has isDark as false', () => {
      const store = useAppStore()
      expect(store.isDark).toBe(false)
    })

    it('has sidebarCollapsed as false', () => {
      const store = useAppStore()
      expect(store.sidebarCollapsed).toBe(false)
    })
  })

  describe('toggleDark', () => {
    it('toggles isDark from false to true', () => {
      const store = useAppStore()
      store.toggleDark()
      expect(store.isDark).toBe(true)
    })

    it('toggles isDark back to false', () => {
      const store = useAppStore()
      store.toggleDark()
      store.toggleDark()
      expect(store.isDark).toBe(false)
    })

    it('adds dark class to document when toggled on', () => {
      const store = useAppStore()
      store.toggleDark()
      expect(document.documentElement.classList.contains('dark')).toBe(true)
    })

    it('removes dark class when toggled off', () => {
      const store = useAppStore()
      store.toggleDark() // on
      store.toggleDark() // off
      expect(document.documentElement.classList.contains('dark')).toBe(false)
    })

    it('persists dark mode to localStorage', () => {
      const store = useAppStore()
      store.toggleDark()
      expect(localStorage.getItem('dark-mode')).toBe('true')
      store.toggleDark()
      expect(localStorage.getItem('dark-mode')).toBe('false')
    })

    it('restores dark mode from localStorage on init', () => {
      localStorage.setItem('dark-mode', 'true')
      setActivePinia(createPinia())
      const store = useAppStore()
      expect(store.isDark).toBe(true)
      expect(document.documentElement.classList.contains('dark')).toBe(true)
    })
  })

  describe('toggleSidebar', () => {
    it('toggles sidebarCollapsed from false to true', () => {
      const store = useAppStore()
      store.toggleSidebar()
      expect(store.sidebarCollapsed).toBe(true)
    })

    it('toggles sidebarCollapsed back to false', () => {
      const store = useAppStore()
      store.toggleSidebar()
      store.toggleSidebar()
      expect(store.sidebarCollapsed).toBe(false)
    })

    it('persists sidebarCollapsed to localStorage', () => {
      const store = useAppStore()
      store.toggleSidebar()
      expect(localStorage.getItem('sidebar-collapsed')).toBe('true')
      store.toggleSidebar()
      expect(localStorage.getItem('sidebar-collapsed')).toBe('false')
    })

    it('restores sidebarCollapsed from localStorage on init', () => {
      localStorage.setItem('sidebar-collapsed', 'true')
      setActivePinia(createPinia())
      const store = useAppStore()
      expect(store.sidebarCollapsed).toBe(true)
    })
  })

  describe('setSidebarCollapsed', () => {
    it('sets sidebarCollapsed to true', () => {
      const store = useAppStore()
      store.setSidebarCollapsed(true)
      expect(store.sidebarCollapsed).toBe(true)
    })

    it('sets sidebarCollapsed to false', () => {
      const store = useAppStore()
      store.setSidebarCollapsed(true)
      store.setSidebarCollapsed(false)
      expect(store.sidebarCollapsed).toBe(false)
    })

    it('persists explicit sidebarCollapsed value to localStorage', () => {
      const store = useAppStore()
      store.setSidebarCollapsed(true)
      expect(localStorage.getItem('sidebar-collapsed')).toBe('true')
      store.setSidebarCollapsed(false)
      expect(localStorage.getItem('sidebar-collapsed')).toBe('false')
    })
  })
})
