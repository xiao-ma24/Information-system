import request from './request'

/**
 * 办公场地接口（成员 2：办公用房 + 办公工位）
 * 对应后端 /api/office/**
 */

/** 分页查询空间 roomType: 01 用房 / 02 工位 */
export function pageSpaces(params) {
  return request.get('/office/spaces', { params })
}

/** 楼栋列表 */
export function listBuildings() {
  return request.get('/office/buildings')
}

/** 空间类型统计 */
export function officeStat() {
  return request.get('/office/stat')
}

/** 当前占用登记分页 */
export function pageUsage(params) {
  return request.get('/office/usage', { params })
}

/** 分配 */
export function assign(roomId, empId, usageType, startDate) {
  return request.post('/office/assign', null, {
    params: { roomId, empId, usageType, startDate }
  })
}

/** 释放 */
export function release(usageId, endDate) {
  return request.post(`/office/usage/${usageId}/release`, null, {
    params: { endDate }
  })
}

/** 变更 */
export function transfer(usageId, newRoomId, changeDate) {
  return request.post(`/office/usage/${usageId}/transfer`, null, {
    params: { newRoomId, changeDate }
  })
}

/** 面积标准列表 */
export function listStandards() {
  return request.get('/office/standards')
}

/** 保存面积标准 */
export function saveStandard(title, requiredArea, validFrom, remark) {
  return request.post('/office/standards', null, {
    params: { title, requiredArea, validFrom, remark }
  })
}

/** 计费单分页 */
export function pageFees(params) {
  return request.get('/office/fees', { params })
}

/** 单条计费 */
export function calcFee(usageId, year) {
  return request.post('/office/fees/calc', null, {
    params: { usageId, year }
  })
}

/** 批量计费 */
export function batchCalc(year) {
  return request.post('/office/fees/batch', null, { params: { year } })
}

/** 缴费登记 */
export function payFee(feeId) {
  return request.post(`/office/fees/${feeId}/pay`)
}

/** 计费统计 */
export function feeStat() {
  return request.get('/office/fees/stat')
}

/** 单价 */
export function unitPrice() {
  return request.get('/office/unit-price')
}