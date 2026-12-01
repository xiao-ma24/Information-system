// 统一请求封装（按《给各组的接入通知》第 2 节：凭证走 Cookie，401 跳登录）
const BASE = import.meta.env.VITE_API_BASE || '/api/m15'

export async function request(path, options = {}) {
  const response = await fetch(BASE + path.replace(/^\/api/, ''), {
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  })
  if (response.status === 401) {
    location.assign('/')
    throw new Error('未登录')
  }
  if (response.status === 403) throw new Error('无操作权限')
  if (!response.ok) throw new Error(`请求失败：${response.status}`)
  return response
}

export async function get(path) {
  const res = await request(path)
  return res.json()
}

export async function post(path, data) {
  const res = await request(path, { method: 'POST', body: JSON.stringify(data) })
  return res.json()
}

export async function del(path) {
  const res = await request(path, { method: 'DELETE' })
  return res.json()
}

// 开发期：无后端时返回本地模拟数据
export async function mockData(data, delay = 300) {
  await new Promise((r) => setTimeout(r, delay))
  return JSON.parse(JSON.stringify(data))
}
