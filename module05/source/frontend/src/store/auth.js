import { reactive } from 'vue'
import { authApi } from '../api'
import { authConfig, tokenStore } from '../api/http'

const CACHE_USER = 'fs_user'
const COOKIE_MODE = authConfig.mode === 'cookie'

function readUser() {
  if (COOKIE_MODE) return null
  try {
    return JSON.parse(localStorage.getItem(CACHE_USER) || 'null')
  } catch {
    return null
  }
}

const state = reactive({
  token: COOKIE_MODE ? '' : tokenStore.get(),
  user: readUser(),
  loading: false,
  ready: false,
  authenticated: COOKIE_MODE ? false : !!tokenStore.get()
})

export const auth = {
  state,
  get isLogin() {
    return COOKIE_MODE ? state.authenticated : !!state.token
  },
  get user() {
    return state.user
  },
  get cookieMode() {
    return COOKIE_MODE
  },
  perms() {
    return state.user?.perms || []
  },
  /** 权限判断：菜单、按钮、路由都用同一套权限码 */
  can(perm) {
    if (!perm) return true
    const list = this.perms()
    if (list.includes('*') || list.includes(perm)) return true
    // 支持通配：doc.* 命中 doc.read / doc.create
    return list.some((p) => p.endsWith('*') && perm.startsWith(p.slice(0, -1)))
  },
  async login(username, password) {
    state.loading = true
    try {
      const { token, user } = await authApi.login(username, password)
      // 统一登录模式下凭证是 HttpOnly Cookie，token 字段仅用于组内自测
      if (!COOKIE_MODE && token) {
        state.token = token
        tokenStore.set(token)
      }
      state.user = user
      state.authenticated = true
      state.ready = true
      if (!authConfig.campus) localStorage.setItem(CACHE_USER, JSON.stringify(user))
      return user
    } finally {
      state.loading = false
    }
  },
  async ssoLogin(ticket) {
    state.loading = true
    try {
      const result = await authApi.ssoLogin(ticket)
      if (!COOKIE_MODE && result.token) {
        state.token = result.token
        tokenStore.set(result.token)
      }
      state.user = result.user
      state.authenticated = true
      state.ready = true
      if (!authConfig.campus) localStorage.setItem(CACHE_USER, JSON.stringify(result.user))
      if (result.returnUrl) sessionStorage.setItem('fs_return_url', result.returnUrl)
      return result
    } finally {
      state.loading = false
    }
  },
  async restore() {
    if (!COOKIE_MODE && !state.token) {
      state.ready = true
      return null
    }
    try {
      const { user } = await authApi.me()
      state.user = user
      state.authenticated = true
      state.ready = true
      if (!authConfig.campus) localStorage.setItem(CACHE_USER, JSON.stringify(user))
      return user
    } catch (e) {
      state.user = null
      state.authenticated = false
      state.ready = true
      throw e
    }
  },
  async logout() {
    if (authConfig.campus) {
      const response = await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' })
      if (!response.ok && response.status !== 401) throw new Error('统一退出失败，请重试')
    } else {
      try {
        await authApi.logout()
      } catch {
        // 独立模式仍可清除本地登录状态。
      }
    }
    state.token = ''
    state.user = null
    state.authenticated = false
    state.ready = false
    tokenStore.clear()
    localStorage.removeItem(CACHE_USER)
    sessionStorage.removeItem('fs_return_url')
  }
}
