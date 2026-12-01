import request from './request'

/**
 * 我的申请接口
 */

/** 我的申请列表 */
export function myApplies(params) {
  return request.get('/my-apply', { params })
}

/** 我的申请统计 */
export function myApplyStat(params) {
  return request.get('/my-apply/stat', { params })
}

/** 可借场地 */
export function venueOptions(params) {
  return request.get('/my-apply/venue-options', { params })
}

/** 可借设备 */
export function assetOptions(params) {
  return request.get('/my-apply/asset-options', { params })
}