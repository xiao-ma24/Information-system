import { reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { campusMode, setSession, token } from './portal/session'

export const apiBase = import.meta.env.BASE_URL + 'api'

const routes = {
  overview: '/overview',
  patients: '/clinical/patients',
  visits: '/clinical/encounters',
  drugs: '/pharmacy-billing/drugs',
  prescriptions: '/pharmacy-billing/prescriptions',
  batches: '/pharmacy-billing/stock',
  health: '/health/records',
  schedules: '/operations/schedules',
  audit: '/operations/audit',
}

export const state = reactive({
  overview: null, patients: [], visits: [], drugs: [], prescriptions: [], batches: [], health: [], schedules: [], audit: [],
  online: false, error: '', version: 0,
})

export async function api(path, body) {
  const headers = {}
  if (!campusMode && token.value) headers.Authorization = 'Bearer ' + token.value
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    if (campusMode) headers['X-M12-Request'] = '1'
  }
  let response
  try {
    response = await fetch(apiBase + path, {
      credentials: 'same-origin',
      headers, ...(body === undefined ? {} : { method: 'POST', body: JSON.stringify(body) }),
    })
  } catch {
    throw new Error('暂时无法连接校医院服务，请稍后重试。')
  }
  const result = await response.json().catch(() => null)
  if (!response.ok) {
    if (campusMode && response.status === 401) window.location.assign('/')
    throw Object.assign(new Error(result?.message || '校医院请求失败'), {
      status: response.status, code: result?.code || result?.error, data: result?.data,
    })
  }
  if (!result) throw new Error('校医院服务返回了无法读取的数据')
  return result.data
}

export async function signOut() {
  if (campusMode) {
    const response = await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' })
    if (!response.ok && response.status !== 401) throw new Error('统一退出失败，请重试')
    window.location.assign('/')
  } else {
    await api('/portal/logout', {})
    setSession()
  }
}

let currentRefresh = 0
export async function refresh() {
  const request = ++currentRefresh
  try {
    const values = await Promise.all(Object.entries(routes).map(async ([key, path]) => {
      try {
        return [key, await api(path)]
      } catch (error) {
        if (key !== 'overview' && error.status === 403) return [key, []]
        throw error
      }
    }))
    if (request !== currentRefresh) return
    Object.assign(state, Object.fromEntries(values))
    state.error = ''
    state.version += 1
  } catch {
    if (request === currentRefresh) state.error = '暂时无法连接数据服务'
  }
}

export function connect() {
  const stream = new EventSource(apiBase + '/events')
  stream.addEventListener('refresh', refresh)
  stream.onopen = () => { state.online = true }
  stream.onerror = () => { state.online = false }
  const timer = setInterval(refresh, 30_000)
  return () => {
    stream.close()
    clearInterval(timer)
  }
}

export async function submit(path, body, message) {
  try {
    await api(path, body)
    await refresh()
    ElMessage.success(message)
    return true
  } catch (error) {
    ElMessage.error(error.message || '操作失败，请重试')
    await refresh()
    return false
  }
}

const dayFormatter = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' })
const timeFormatter = new Intl.DateTimeFormat('zh-CN', {
  timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false,
})
export const today = () => dayFormatter.format(Date.now())
export const timestamp = (value) => value ? timeFormatter.format(value) : '—'
export const money = (cents) => `¥${(cents / 100).toFixed(2)}`
export const ticket = (visit) => `${visit.shift === '上午' ? 'A' : 'B'}${String(visit.sequence).padStart(3, '0')}`
export const visitStatus = { waiting: '候诊中', active: '接诊中', completed: '已就诊' }
export const prescriptionStatus = {
  review: '待审方', payment: '待收费', paid: '待取药', dispensed: '已发药', cancelled: '已撤销', refunded: '已退费',
}
