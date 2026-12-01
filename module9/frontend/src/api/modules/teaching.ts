import client from '../client'
import { TEACHING_API_PATHS } from '../paths'
import type { ApiResponse, PageResponse } from '../types/common'
import type { RescheduleRequest } from '../types/reservation'
import type {
  TeachingCourse,
  TeachingCourseQuery,
  TeachingCourseSaveParams,
  TeachingSession,
  TeachingSessionBatchCreateParams,
  TeachingSessionCreateParams,
  TeachingSessionQuery,
  TeachingSessionRescheduleParams,
} from '../types/teaching'

export function getTeachingCourseList(params: TeachingCourseQuery) {
  return client.get<PageResponse<TeachingCourse>>(TEACHING_API_PATHS.courses, { params })
}

export function getTeachingCourse(id: number) {
  return client.get<ApiResponse<TeachingCourse>>(TEACHING_API_PATHS.courseDetail(id))
}

export function createTeachingCourse(params: TeachingCourseSaveParams) {
  return client.post<ApiResponse<TeachingCourse>>(TEACHING_API_PATHS.courses, params)
}

export function updateTeachingCourse(id: number, params: TeachingCourseSaveParams) {
  return client.put<ApiResponse<TeachingCourse>>(TEACHING_API_PATHS.courseDetail(id), params)
}

export function deactivateTeachingCourse(id: number) {
  return client.post<ApiResponse<TeachingCourse>>(TEACHING_API_PATHS.deactivateCourse(id))
}

export function activateTeachingCourse(id: number) {
  return client.post<ApiResponse<TeachingCourse>>(TEACHING_API_PATHS.activateCourse(id))
}

export function createTeachingSession(courseId: number, params: TeachingSessionCreateParams) {
  return client.post<ApiResponse<TeachingSession>>(TEACHING_API_PATHS.courseSessions(courseId), params)
}

export function createTeachingSessionBatch(courseId: number, params: TeachingSessionBatchCreateParams) {
  return client.post<ApiResponse<TeachingSession[]>>(TEACHING_API_PATHS.courseSessionBatches(courseId), params)
}

export function getTeachingSessionList(params: TeachingSessionQuery) {
  return client.get<PageResponse<TeachingSession>>(TEACHING_API_PATHS.sessions, { params })
}

export function getTeachingSession(id: number) {
  return client.get<ApiResponse<TeachingSession>>(TEACHING_API_PATHS.sessionDetail(id))
}

export function rescheduleTeachingSession(id: number, params: TeachingSessionRescheduleParams) {
  return client.post<ApiResponse<RescheduleRequest>>(TEACHING_API_PATHS.sessionReschedules(id), params)
}

export interface AvailableTeachingLab {
  id: number
  name: string
  capacity: number
  configuration?: string
}

export function getAvailableTeachingLabs(id: number, params: {date: string; startTime: string; endTime: string}) {
  return client.get<ApiResponse<AvailableTeachingLab[]>>(`${TEACHING_API_PATHS.sessionDetail(id)}/available-labs`, { params })
}

export function cancelTeachingSession(id: number, reason: string) {
  return client.post<ApiResponse<void>>(TEACHING_API_PATHS.sessionCancel(id), { reason })
}
