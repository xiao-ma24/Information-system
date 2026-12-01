import { reactive } from 'vue'
import { get, post } from './api'

export const store = reactive({
  user: null,
  profile: null,
  clearSession() {
    this.user = null
    this.profile = null
  },
  async me() {
    try {
      const data = await get('/api/auth/me')
      this.user = data.user
      this.profile = data.profile
    } catch (e) {
      this.clearSession()
    }
    return this.user
  },
  async login(account, password) {
    this.user = await post('/api/auth/login', { account, password })
    await this.me()
  },
  async logout() {
    await post('/api/auth/logout')
    this.clearSession()
  }
})

window.addEventListener('library-session-expired', () => store.clearSession())
