import request from './request'

/**
 * 人员接口（公共模块）
 * 对应后端 /api/person/**
 */

/** 查询全部在职人员 */
export function listEmployees() {
  return request.get('/person/list')
}

/** 按工号查询 */
export function getEmployee(empId) {
  return request.get(`/person/${empId}`)
}