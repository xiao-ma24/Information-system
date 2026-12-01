// 统一请求层：页面只调 api/index.js，不直接写 URL
// - token 模式：自动带 Authorization: Bearer <token>（组内自测用）
// - cookie 模式：浏览器自动带 Session Cookie，不在页面/请求头里出现令牌（统一登录用）
// - 401 统一清登录态并跳登录入口；非 2xx 抛 Error(message)

const CAMPUS_MODE = import.meta.env.MODE === 'campus'
const BASE = CAMPUS_MODE ? import.meta.env.BASE_URL + 'api' : import.meta.env.VITE_API_BASE || '/api'
const TOKEN_KEY = import.meta.env.VITE_TOKEN_KEY || 'fs_token'
const AUTH_MODE = CAMPUS_MODE ? 'cookie' : (import.meta.env.VITE_AUTH_MODE || 'token').toLowerCase()
const LOGIN_URL = CAMPUS_MODE ? '/' : window.__FS_LOGIN_URL__ || import.meta.env.VITE_LOGIN_URL || '#/login'

export const authConfig = { campus: CAMPUS_MODE, mode: AUTH_MODE, loginUrl: LOGIN_URL }

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY) || '',
  set: (t) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY)
}

function qs(params) {
  const p = new URLSearchParams()
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v !== '' && v !== null && v !== undefined) p.append(k, v)
  })
  const s = p.toString()
  return s ? '?' + s : ''
}

export function goLogin() {
  const from = location.hash.slice(1).split('?')[0] || '/dashboard'
  if (LOGIN_URL.startsWith('#')) {
    if (from !== '/login') location.replace(LOGIN_URL + '?redirect=' + encodeURIComponent(from))
    return
  }
  location.assign(LOGIN_URL)
}

class ApiError extends Error {
  constructor(status, message) {
    super(message)
    this.status = status
  }
}

export async function request(method, path, { params, data } = {}) {
  if (import.meta.env.MODE !== 'campus' && String(import.meta.env.VITE_USE_MOCK ?? 'true') === 'true') {
    const { mockRequest } = await import('./mock')
    return mockRequest(method, path, { params, data, token: tokenStore.get() })
  }

  const token = AUTH_MODE === 'token' ? tokenStore.get() : ''
  const res = await fetch(BASE + path + qs(params), {
    method,
    credentials: AUTH_MODE === 'cookie' ? 'include' : 'same-origin',
    headers: {
      'Content-Type': 'application/json',
      ...(CAMPUS_MODE && method !== 'GET' && method !== 'HEAD' ? { 'X-M05-Request': '1' } : {}),
      ...(token ? { Authorization: 'Bearer ' + token } : {})
    },
    body: data ? JSON.stringify(data) : undefined
  })

  const body = res.status === 204 ? null : await res.json().catch(() => null)

  if (res.status === 401) {
    // 登录接口的 401 是账号密码错误，不触发统一登录跳转
    if (path === '/auth/login') {
      throw new ApiError(res.status, body?.message || '账号或密码不正确')
    }
    tokenStore.clear()
    localStorage.removeItem('fs_user')
    goLogin()
    throw new ApiError(res.status, body?.message || '登录状态已过期，请重新登录')
  }

  if (!res.ok) {
    throw new ApiError(res.status, body?.message || body?.msg || '请求失败（' + res.status + '）')
  }
  // 兼容两种后端风格：直接返回业务数据，或 { code, message, data } 包裹
  if (body && typeof body === 'object' && 'code' in body && 'data' in body) {
    if (body.code !== 0 && body.code !== 200) {
      throw new Error(body.message || body.msg || '请求失败（' + body.code + '）')
    }
    return body.data
  }
  return body
}
