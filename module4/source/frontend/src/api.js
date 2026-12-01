import { reactive } from 'vue'

export const session = reactive({ user: null, reference: null, ready: false })
const base = import.meta.env.BASE_URL + 'api/v1'
let token

async function getToken() {
  const response = await fetch(base + '/auth/csrf', { credentials: 'same-origin' })
  if (!response.ok) throw new Error('会话初始化失败，请刷新页面。')
  token = await response.json()
  return token
}

export async function request(path, { method = 'GET', body, raw = false } = {}) {
  const headers = new Headers()
  if (!['GET', 'HEAD'].includes(method)) {
    const csrf = token || await getToken()
    headers.set(csrf.header, csrf.token)
  }
  let payload = body
  if (body !== undefined && !(body instanceof FormData) && !(body instanceof URLSearchParams)) {
    headers.set('Content-Type', 'application/json')
    payload = JSON.stringify(body)
  }
  let response
  try { response = await fetch(base + path, { method, headers, body: payload, credentials: 'same-origin' }) }
  catch { throw new Error('暂时无法连接系统，请刷新并检查服务是否在运行。') }
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}))
    if (response.status === 401 && path !== '/auth/login') {
      session.user = null
      session.reference = null
      token = null
    }
    if (response.status === 403) token = null
    throw new Error(problem.message || '请求未完成，请刷新后查看最新状态。')
  }
  if (raw) return response
  return response.status === 204 ? null : response.json()
}

export async function identify() {
  session.user = await request('/auth/me')
  if (!session.user.must_reset_password) session.reference = await request('/reference')
}

export async function login(username, password) {
  await request('/auth/login', { method: 'POST', body: new URLSearchParams({ username: username.trim().toUpperCase(), password }) })
  token = null
  await identify()
}

export async function changePassword(currentPassword, password) {
  await request('/auth/password', { method: 'POST', body: { currentPassword, password } })
  token = null
  session.user = null
  session.reference = null
}

export async function logout() {
  await request('/auth/logout', { method: 'POST' })
  session.user = null
  session.reference = null
  token = null
}

export function role(...roles) {
  return roles.some(value => session.user?.roles.includes(value))
}

export function options(type) {
  return session.reference?.dictionary.filter(item => item.dict_type === type) || []
}

export function roleLabel(code) {
  return options('ROLE').find(item => item.code === code)?.name || code || '—'
}

export function teachingPost(code) {
  return options('POST').some(item => item.code === code && item.assessment_family === 'TEACHER')
}

export function label(type, code) {
  return options(type).find(item => item.code === code)?.name || code || '—'
}

export function day(offset = 0) {
  const reference = session.reference?.today || new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai' }).format()
  const date = new Date(reference + 'T00:00:00Z')
  date.setUTCDate(date.getUTCDate() + offset)
  return date.toISOString().slice(0, 10)
}

export function displayTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

export function key() {
  if (globalThis.crypto?.randomUUID) return crypto.randomUUID()
  return Array.from(crypto.getRandomValues(new Uint8Array(20)), byte => byte.toString(16).padStart(2, '0')).join('')
}

export const types = { LEAVE: '请销假', TRAINING: '培训学时', ABROAD: '出国境', MOVE: '人员异动' }
export const metrics = { TEACH: '教学', RESEARCH: '科研', SERVICE: '公共服务', ATTEND: '考勤', DUTY: '履职' }
export const workflows = {
  EXT_PENDING: '延期待审核', PERMIT_PENDING: '待确认批件',
  DRAFT: '草稿', RETURNED: '退回补正', PENDING: '待审批', APPROVED: '已批准', CLOSE_PENDING: '待销假核验',
  CLOSED: '已办结', CANCELLED: '已撤回', REJECTED: '已驳回', REGISTERED: '待结业核验', OUT: '已出境', SCHEDULED: '待生效',
  NEW: '待计分', MISSING: '待补数据', CALCULATED: '待本人核对', CONFIRMED: '本人已确认', REVIEWED: '已复核',
  OBJECTED: '异议处理中', PROPOSED: '待审定', PUBLISHED: '公示中', ARCHIVED: '已归档', REVISION: '更正待计分',
  OPEN: '待处理', ACCEPTED: '已接收', CONFLICT: '内容冲突', QUEUED: '待发送', DELIVERED: '已模拟回执', FROZEN: '名单已冻结',
}
export const actions = {
  EXTEND:'申请延期', EXT_APPROVE:'批准延期', EXT_RETURN:'退回延期', EXT_REJECT:'驳回延期', EXT_CANCEL:'撤回延期',
  CORRECT_HOURS:'更正认定学时', CONFIRM_PERMIT:'确认模拟批件', REMIND:'催办本人核对', DELIVER_REVIEW:'记录送达并继续复核', RECALCULATE:'重新计分',
  DRAFT: '保存草稿', EDIT: '补充内容', SUBMIT: '提交办理', RETURN: '退回补正', REJECT: '驳回', APPROVE: '批准',
  CANCEL: '撤回', CLOSE_REQUEST: '申请销假', CLOSE_VERIFY: '核验销假', VERIFY: '认定学时', DEPART: '登记出境',
  BACK: '核验归国', EFFECT: '异动生效', CALCULATE: '计算得分', CONFIRM: '本人确认', OBJECT: '提出异议',
  RESOLVE: '记录复核答复', PROPOSE: '提交评议', PUBLISH: '发起公示', ARCHIVE: '归档',
  START_REVISION: '发起更正', REROUTE: '转交学院审核', REROUTE_TRAINING: '转交人事认定',
}

