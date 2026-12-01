/**
 * 部门关系接口
 */
import request from './request'

/** 二级单位列表（学院级） */
export function listColleges() {
  return request.get('/org/colleges')
}

/** 某人的可分配房间范围 */
export function empScope(empId) {
  return request.get('/org/emp-scope', { params: { empId } })
}

/** 某房间可分配的人员范围 */
export function roomScope(roomId) {
  return request.get('/org/room-scope', { params: { roomId } })
}