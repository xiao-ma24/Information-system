import request from './request'

/**
 * 教学场地接口（成员 4）
 * 对应后端 /api/venue/**
 */

/** 查询教学场地（subtype 为空则查全部） */
export function listVenues(subtype) {
  return request.get('/venue/rooms', { params: subtype ? { subtype } : {} })
}

/** 分页查询教学场地 */
export function pageVenues(params) {
  return request.get('/venue/rooms/page', { params })
}

/** 楼栋列表 */
export function listBuildings() {
  return request.get('/venue/buildings')
}

/** 教室类型统计 */
export function venueStat() {
  return request.get('/venue/rooms/stat')
}

/** 实验室专业类别统计 */
export function labStat() {
  return request.get('/venue/labs/stat')
}

/** 查询某场地某日已被占用的时段 */
export function listOccupied(roomId, date) {
  return request.get('/venue/occupied', { params: { roomId, date } })
}

/** 提交借用申请 */
export function applyBorrow(data) {
  return request.post('/venue/borrow', data)
}

/** 借用记录分页查询 */
export function pageBorrow(params) {
  return request.get('/venue/borrow/page', { params })
}

/** 审核借用申请：result 1通过 2退回；退回时传 reason */
export function auditBorrow(borrowId, result, auditorId, reason) {
  const params = { result, auditorId }
  if (reason) params.reason = reason
  return request.post(`/venue/borrow/${borrowId}/audit`, null, { params })
}

/** 撤销待审申请 */
export function cancelBorrow(borrowId) {
  return request.delete(`/venue/borrow/${borrowId}`)
}

/** 查询场地设备清单 */
export function listDevices(roomId) {
  return request.get(`/venue/rooms/${roomId}/devices`)
}

/** 查询可用资产 */
export function listAssets(keyword) {
  return request.get('/venue/assets', { params: keyword ? { keyword } : {} })
}

/** 新增或更新设备关联 */
export function saveDevice(roomId, assetId, quantity) {
  return request.post(`/venue/rooms/${roomId}/devices`, null, {
    params: { assetId, quantity }
  })
}

/** 撤除设备关联 */
export function removeDevice(relId) {
  return request.delete(`/venue/devices/${relId}`)
}