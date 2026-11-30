import http from './http'
import { campusMode } from '../utils/deployment'

export const parkingAdminApi = {
  records: (params) => http.get('/parking/admin/records', { params }),
  permits: () => http.get('/parking/admin/permits'),
  teacherVehicles: () => http.get('/parking/admin/teacher-vehicles'),
  createPermit: (body) => http.post('/parking/admin/permits', body),
  deletePermit: (id) => http.delete('/parking/admin/permits/' + id)
}

export const parkingApi = {
  overview: () => http.get('/parking'),
  records: (params) => http.get('/parking/records', { params }),
  bind: (plateNo) => http.post('/parking/vehicles', { plateNo }),
  annual: (permitId) => http.post('/parking/annual', { permitId }),
  enter: (permitId) => http.post('/parking/entries', { permitId }),
  exit: (id) => http.put(`/parking/records/${id}/exit`),
  pay: (id) => http.post(`/parking/bills/${id}/demo-payment`)
}

export const fileApi = {
  upload: (file) => {
    const fd = new FormData()
    fd.append('file', file)
    return http.post('/files/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  }
}

// ---------------- 认证 ----------------
export const authApi = {
  login: (personCode, password) => http.post('/auth/login', { personCode, password }),
  me: () => http.get('/auth/me'),
  profile: () => http.get('/auth/profile'),
  logout: () => http.post('/auth/logout', null, campusMode ? { baseURL: '/api' } : undefined)
}

// ---------------- 基础数据 ----------------
export const metaApi = {
  ping: () => http.get('/ping'),
  persons: (category) => http.get('/meta/persons', { params: { category } }),
  dictItems: (type) => http.get('/meta/dict-items', { params: { type } }),
  consumables: () => http.get('/meta/consumables'),
  departments: () => http.get('/meta/departments'),
  vehicles: () => http.get('/meta/vehicles'),
  commuteRoutes: () => http.get('/meta/commute-routes')
}

// ---------------- 报修工单 ----------------
export const repairApi = {
  list: (params) => http.get('/repair-orders', { params }),
  detail: (id) => http.get(`/repair-orders/${id}`),
  create: (body) => http.post('/repair-orders', body),
  changeStatus: (id, body) => http.put(`/repair-orders/${id}/status`, body),
  statistics: () => http.get('/repair-orders/statistics'),
  faultStatistics: () => http.get('/repair-orders/statistics/fault')
}

// ---------------- 申领单 ----------------
export const requisitionApi = {
  list: (params) => http.get('/requisitions', { params }),
  detail: (id) => http.get(`/requisitions/${id}`),
  create: (body) => http.post('/requisitions', body),
  approve: (id, body) => http.put(`/requisitions/${id}/approve`, body),
  planCheck: (id, body) => http.put(`/requisitions/${id}/plan-check`, body),
  budgetCheck: (id, body) => http.put(`/requisitions/${id}/budget-check`, body),
  issue: (id) => http.put(`/requisitions/${id}/issue`),
  cancel: (id) => http.put(`/requisitions/${id}/cancel`),
  statistics: () => http.get('/requisitions/statistics'),
  deptStatistics: () => http.get('/requisitions/statistics/dept')
}

// ---------------- 排班 ----------------
export const scheduleApi = {
  list: (params) => http.get('/schedules', { params }),
  detail: (id) => http.get(`/schedules/${id}`),
  create: (body) => http.post('/schedules', body),
  changeStatus: (id, status) => http.put(`/schedules/${id}/status`, { status }),
  remove: (id) => http.delete(`/schedules/${id}`),
  daily: (dateFrom, dateTo) => http.get('/schedules/summary/daily', { params: { dateFrom, dateTo } }),
  workload: (dateFrom, dateTo) => http.get('/schedules/summary/workload', { params: { dateFrom, dateTo } })
}

// ---------------- 通勤班车 ----------------
export const commuteApi = {
  list: (params) => http.get('/commute-schedules', { params }),
  routes: () => http.get('/commute-schedules/routes'),
  create: (body) => http.post('/commute-schedules', body),
  setStatus: (id, status) => http.put('/commute-schedules/' + id + '/status', { status }),
  reject: (id, reason) => http.put('/commute-schedules/' + id + '/reject', { reason }),
  update: (id, body) => http.put('/commute-schedules/' + id, body)
}

// ---------------- 收费缴费 ----------------
export const myBillApi = {
  list: (params) => http.get('/charges/mine', { params }),
  detail: (id) => http.get('/charges/mine/' + id),
  pay: (id, payMethod) => http.post('/charges/mine/' + id + '/pay', { payMethod })
}

export const chargeApi = {
  list: (params) => http.get('/charges', { params }),
  detail: (id) => http.get(`/charges/${id}`),
  statistics: () => http.get('/charges/statistics'),
  unpaid: (limit = 10) => http.get('/charges/unpaid', { params: { limit } }),
  feeStandards: () => http.get('/charges/fee-standards'),
  pendingReadings: () => http.get('/charges/pending/readings'),
  pendingParkings: () => http.get('/charges/pending/parkings'),
  generateByMeter: (body) => http.post('/charges/generate/meter', body),
  generateByParking: (body) => http.post('/charges/generate/parking', body),
  generateManual: (body) => http.post('/charges/generate/manual', body),
  pay: (id, body) => http.post(`/charges/${id}/payments`, body),
  void: (id) => http.put(`/charges/${id}/void`),
  summary: (params) => http.get('/charges/summary', { params })
}

// ---------------- 宿舍管理 ----------------
export const dormApi = {
  overview: () => http.get('/dorms/overview'),
  buildings: () => http.get('/dorms/buildings'),
  rooms: (params) => http.get('/dorms/rooms', { params }),
  beds: (dormId) => http.get(`/dorms/rooms/${dormId}/beds`),
  freeBeds: (buildingId) => http.get('/dorms/free-beds', { params: { buildingId } }),
  applies: (params) => http.get('/dorms/applies', { params }),
  applyDetail: (id) => http.get(`/dorms/applies/${id}`),
  submitApply: (body) => http.post('/dorms/applies', body),
  approve: (id, body) => http.put(`/dorms/applies/${id}/approve`, body),
  checkin: (id, params) => http.post(`/dorms/applies/${id}/checkin`, null, { params }),
  checkout: (id, body) => http.post(`/dorms/applies/${id}/checkout`, body),
  change: (body) => http.post('/dorms/changes', body),
  checkins: (personId) => http.get('/dorms/checkins', { params: { personId } }),
  changes: () => http.get('/dorms/changes/list'),
  checkouts: () => http.get('/dorms/checkouts')
}
// ---------------- 公告 ----------------
export const noticeApi = {
  list: (params) => http.get('/notices', { params }),
  detail: (id) => http.get(`/notices/${id}`),
  files: () => http.get('/notices/files'),
  statistics: () => http.get('/notices/statistics'),
  create: (body) => http.post('/notices', body),
  update: (id, body) => http.put('/notices/' + id, body),
  submit: (id) => http.put(`/notices/${id}/submit`),
  review: (id, body) => http.put(`/notices/${id}/review`, body),
  withdraw: (id) => http.put(`/notices/${id}/withdraw`),
  remove: (id) => http.delete(`/notices/${id}`)
}

// ---------------- 投诉 ----------------
export const complaintApi = {
  list: (params) => http.get('/complaints', { params }),
  detail: (id) => http.get(`/complaints/${id}`),
  statistics: () => http.get('/complaints/statistics'),
  create: (body) => http.post('/complaints', body),
  assign: (id, body) => http.put(`/complaints/${id}/assign`, body),
  close: (id, body) => http.put(`/complaints/${id}/close`, body)
}
