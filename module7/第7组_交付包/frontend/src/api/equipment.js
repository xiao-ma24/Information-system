import request from './request'

/**
 * 设备资产接口
 * 对应后端 /api/equipment/**
 */

/** 资产台账分页 */
export function pageAssets(params) {
  return request.get('/equipment/assets', { params })
}

/** 资产类别统计 */
export function assetStat() {
  return request.get('/equipment/assets/stat')
}

/** 资产详情（含借用历史） */
export function assetDetail(assetId) {
  return request.get(`/equipment/assets/${assetId}`)
}

/** 借用记录分页 */
export function pageBorrows(params) {
  return request.get('/equipment/borrows', { params })
}

/** 借用登记 */
export function borrowAsset(assetId, empId, borrowDate, dueDate, purpose) {
  return request.post('/equipment/borrow', null, {
    params: { assetId, empId, borrowDate, dueDate, purpose }
  })
}

/** 归还登记 */
export function returnAsset(borrowId, returnDate) {
  return request.post(`/equipment/borrows/${borrowId}/return`, null, {
    params: { returnDate }
  })
}

/** 借用统计 */
export function borrowStat() {
  return request.get('/equipment/borrows/stat')
}

/** 刷新逾期状态 */
export function refreshOverdue() {
  return request.post('/equipment/borrows/refresh-overdue')
}

/** 校外借用申请 */
export function applyOffsiteAsset(assetId, empId, borrowerUnit, borrowerContact,
                                  borrowDate, dueDate, purpose, contractNo) {
  return request.post('/equipment/borrow/offsite', null, {
    params: { assetId, empId, borrowerUnit, borrowerContact,
              borrowDate, dueDate, purpose, contractNo }
  })
}

/** 校外借用审核：stage 1 初审 / 2 终审；result 1 通过 / 2 驳回 */
export function auditBorrow(borrowId, stage, result, auditorId, opinion) {
  return request.post(`/equipment/borrows/${borrowId}/audit`, null, {
    params: { stage, result, auditorId, opinion }
  })
}

/** 租金试算 */
export function previewRent(assetId, borrowDate, dueDate) {
  return request.get('/equipment/rent/preview', {
    params: { assetId, borrowDate, dueDate }
  })
}

/** 租金费率表 */
export function rentRates() {
  return request.get('/equipment/rent/rates')
}
