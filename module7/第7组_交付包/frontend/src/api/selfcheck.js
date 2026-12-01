import request from './request'

/**
 * 系统自审查接口
 *
 * 在提交申请前调用，一次性返回所有能发现的问题。
 * 返回结构：
 *   { pass: 是否通过, errorCount, warnCount, issues: [{level, field, message}] }
 *   level: error（必须修正）/ warn（可以提交但需知悉）
 */

/** 场地借用预检 */
export function checkVenue(data) {
  return request.post('/selfcheck/venue', data)
}

/** 设备借用预检 */
export function checkAsset(data) {
  return request.post('/selfcheck/asset', data)
}

/**
 * 工位/用房分配预检
 * @param kind job=工位 office=用房
 */
export function checkAssign(kind, data) {
  return request.post(`/selfcheck/assign?kind=${kind}`, data)
}