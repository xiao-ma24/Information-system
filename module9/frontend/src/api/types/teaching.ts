export type TeachingCourseStatus = 'active' | 'inactive'

export interface TeachingCourse {
  id: number
  courseCode: string
  courseName: string
  teacherId: number
  teacherName: string
  semester: string
  status: TeachingCourseStatus
  remark?: string
  sessionCount: number
  activeSessionCount: number
  createdBy: number
  createdAt: string
  updatedAt: string
}

export interface TeachingCourseSaveParams {
  courseCode: string
  courseName: string
  teacherId?: number
  semester: string
  remark?: string
}

export interface TeachingCourseQuery {
  semester?: string
  status?: TeachingCourseStatus
  keyword?: string
  teacherId?: number
  page: number
  size: number
}

export interface TeachingSession {
  id: number
  courseId: number
  courseCode: string
  courseName: string
  semester: string
  teacherId: number
  teacherName: string
  weekNo: number
  batchNo?: string
  reservationId: number
  labId: number
  labName: string
  equipmentId?: number
  equipmentName?: string
  date: string
  startTime: string
  endTime: string
  purpose?: string
  participants?: number
  remark?: string
  reservationStatus: string
  rescheduleStatus?: string
  createdAt: string
}

export interface TeachingSessionCreateParams {
  labId: number
  equipmentId?: number
  date: string
  startTime: string
  endTime: string
  weekNo: number
  participants?: number
  purpose?: string
  remark?: string
}

export interface TeachingSessionBatchCreateParams {
  sessions: TeachingSessionCreateParams[]
}

export interface TeachingSessionQuery {
  courseId?: number
  semester?: string
  weekNo?: number
  dateFrom?: string
  dateTo?: string
  status?: string
  page: number
  size: number
}

export interface TeachingSessionRescheduleParams {
  labId: number
  equipmentId?: number
  date: string
  startTime: string
  endTime: string
  reason: string
}
