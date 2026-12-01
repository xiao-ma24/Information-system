import request from './request'

/**
 * 认证接口
 */

/** 登录 */
export function login(empId, password) {
  return request.post('/auth/login', { empId, password })
}

/** 登出 */
export async function logout() {
  const response = await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' })
  if (!response.ok && response.status !== 401) throw new Error('退出失败')
}

/** 当前登录用户 */
export function getMe() {
  return request.get('/auth/me')
}

/** 修改密码 */
export function changePassword(oldPassword, newPassword) {
  return request.post('/auth/change-password', { oldPassword, newPassword })
}
