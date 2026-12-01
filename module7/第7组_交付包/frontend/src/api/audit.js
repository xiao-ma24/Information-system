import request from './request'

/**
 * 审核中心接口（仅管理人员）
 */

/** 待办汇总 */
export function auditSummary() {
  return request.get('/audit/summary')
}

/** 待审列表 */
export function auditPending(params) {
  return request.get('/audit/pending', { params })
}

/** 已审记录 */
export function auditHistory(params) {
  return request.get('/audit/history', { params })
}

/** 执行审核 */
export function doAudit(type, id, pass, remark) {
  return request.post(`/audit/${type}/${id}`, { pass, remark })
}