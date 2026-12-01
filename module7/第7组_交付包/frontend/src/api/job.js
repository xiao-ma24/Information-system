import request from './request'

/**
 * 办公工位接口（成员 1）
 * 对应后端 /api/job/**
 */

/** 分页查询工位 */
export function pageJobs(params) {
  return request.get('/job/list', { params })
}

/** 楼栋列表 */
export function jobBuildings() {
  return request.get('/job/buildings')
}

/** 工位统计 */
export function jobStat() {
  return request.get('/job/stat')
}

/** 工位占用记录分页 */
export function jobUsage(params) {
  return request.get('/job/usage', { params })
}

/** 查某人占用的工位 */
export function jobsByEmployee(empId) {
  return request.get(`/job/by-employee/${empId}`)
}

/** 分配工位 */
export function assignJob(roomId, empId, startDate) {
  return request.post('/job/assign', null, {
    params: { roomId, empId, startDate }
  })
}

/** 批量分配工位 */
export function batchAssignJobs(roomIds, empId, startDate) {
  return request.post('/job/batch-assign', { roomIds, empId, startDate })
}

/** 释放工位 */
export function releaseJob(usageId, endDate) {
  return request.post(`/job/usage/${usageId}/release`, null, {
    params: { endDate }
  })
}

/** 人员调动：释放其名下全部工位 */
export function releaseByEmployee(empId, changeDate) {
  return request.post('/job/release-by-employee', null, {
    params: { empId, changeDate }
  })
}