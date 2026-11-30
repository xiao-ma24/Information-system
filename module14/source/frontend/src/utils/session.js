import { reactive } from 'vue'
import { campusMode } from './deployment'

const KEY = 'lg_current_user'

function read() {
  try {
    return JSON.parse(localStorage.getItem(KEY) || 'null')
  } catch {
    return null
  }
}

/**
 * 当前登录用户。
 * 统一登录从后端获取用户。本地演示模式保留浏览器缓存。
 */
export const session = reactive({
  user: campusMode ? null : read()
})

export function setUser(user) {
  session.user = user
  if (campusMode) return
  if (user) {
    localStorage.setItem(KEY, JSON.stringify(user))
  } else {
    localStorage.removeItem(KEY)
  }
}

export function clearUser() {
  setUser(null)
}

export function isLoggedIn() {
  return !!session.user
}
