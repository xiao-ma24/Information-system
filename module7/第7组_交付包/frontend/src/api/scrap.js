import request from './request'

/**
 * 资产报废接口
 *
 * 流程分工：
 *   设备使用人（普通教师）→ 申请报废
 *   资产管理人员          → 审批报废
 */

/** 报废统计（管理端） */
export function scrapStat() {
  return request.get('/equipment/scrap/stat')
}

/** 报废记录分页（管理端） */
export function pageScraps(params) {
  return request.get('/equipment/scrap/page', { params })
}

/** 我提交的报废申请（教师端） */
export function pageMyScraps(params) {
  return request.get('/equipment/scrap/mine', { params })
}

/** 可申请报废的资产 */
export function scrapableAssets(keyword) {
  return request.get('/equipment/scrap/scrapable', { params: { keyword } })
}

/** 提交报废申请（教师） */
export function applyScrap(assetId, reason) {
  return request.post('/equipment/scrap/apply', null, {
    params: { assetId, reason }
  })
}

/** 审批报废申请（管理员） */
export function auditScrap(scrapId, pass, opinion) {
  return request.post(`/equipment/scrap/${scrapId}/audit`, null, {
    params: { pass, opinion }
  })
}