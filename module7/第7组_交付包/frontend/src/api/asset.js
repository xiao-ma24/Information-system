import request from './request'

/**
 * 个人资产视图接口（跨模块）
 * 对应后端 /api/asset/**
 */

/** 查询某人占用的全部资产：工位 / 办公室 / 周转房 / 场地借用 */
export function personalAssets(empId) {
  return request.get(`/asset/personal/${empId}`)
}

/** 全校资产占用概览 */
export function assetOverview() {
  return request.get('/asset/overview')
}

/** 操作日志分页 */
export function pageLogs(params) {
  return request.get('/log/page', { params })
}

/** 操作类型选项 */
export function logTypes() {
  return request.get('/log/types')
}