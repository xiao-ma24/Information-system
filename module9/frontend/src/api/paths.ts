export const AUTH_API_PATHS = {
  login: '/auth/login',
  register: '/auth/register',
  refresh: '/auth/refresh',
  me: '/auth/me',
  logout: '/auth/logout',
} as const

export const AUTH_NON_REFRESH_PATHS = [
  AUTH_API_PATHS.login,
  AUTH_API_PATHS.register,
  AUTH_API_PATHS.refresh,
  AUTH_API_PATHS.logout,
] as const

export const USER_API_PATHS = {
  list: '/users',
  detail: (id: number) => `/users/${id}`,
  profile: '/users/profile',
  password: '/users/password',
  adminPassword: (id: number) => `/users/${id}/password`,
  avatar: '/users/avatar',
  credits: (userId: number) => `/users/${userId}/credits`,
  myStats: '/users/my-stats',
} as const

export const USER_REVIEW_API_PATHS = {
  pending: '/user-reviews/pending',
  submit: '/user-reviews',
} as const

export const LAB_API_PATHS = {
  list: '/labs',
  search: '/labs/search',
  detail: (id: number) => `/labs/${id}`,
  availability: (id: number) => `/labs/${id}/availability`,
  slots: (id: number) => `/labs/${id}/slots`,
  calendar: (id: number) => `/labs/${id}/calendar`,
  closures: (id: number) => `/labs/${id}/closures`,
  cancelClosure: (closureId: number) => `/lab-closures/${closureId}/cancel`,
} as const

export const EQUIPMENT_API_PATHS = {
  list: '/equipment',
  dueReplacements: '/equipment/due-replacements',
  detail: (id: number) => `/equipment/${id}`,
  image: (id: number) => `/equipment/${id}/image`,
  config: (id: number) => `/equipment/${id}/config`,
  state: (id: number) => `/equipment/${id}/state`,
} as const

export const RESERVATION_API_PATHS = {
  list: '/reservations',
  detail: (id: number) => `/reservations/${id}`,
  cancel: (id: number) => `/reservations/${id}/cancel`,
  orderByReservation: (reservationId: number) => `/reservations/${reservationId}/order`,
  equipmentSlots: (equipmentId: number) => `/equipment/${equipmentId}/slots`,
  reschedules: (id: number) => `/reservations/${id}/reschedules`,
  rescheduleList: '/reschedules',
  rescheduleReview: (id: number) => `/reschedules/${id}/review`,
  rescheduleWithdraw: (id: number) => `/reschedules/${id}/withdraw`,
} as const

export const REVIEW_API_PATHS = {
  pending: '/reviews/pending',
  completed: '/reviews/completed',
  submit: '/reviews',
  order: (id: number) => `/orders/${id}`,
} as const

export const RULE_API_PATHS = {
  list: '/rules',
  detail: (id: number) => `/rules/${id}`,
  toggle: (id: number) => `/rules/${id}/toggle`,
} as const

export const USAGE_API_PATHS = {
  list: '/usage',
  action: '/usage/action',
  realtime: '/usage/realtime',
} as const

export const DASHBOARD_API_PATHS = {
  statistics: '/dashboard/statistics',
} as const

export const NOTIFICATION_API_PATHS = {
  list: '/notifications',
  unreadCount: '/notifications/unread-count',
  markRead: (id: number) => `/notifications/${id}/read`,
  markAllRead: '/notifications/read-all',
  subscriptions: '/notification-subscriptions',
  stream: '/notifications/stream',
} as const

export const RENTAL_API_PATHS = {
  list: '/rentals',
  detail: (id: number) => `/rentals/${id}`,
  payment: (id: number) => `/rentals/${id}/payment`,
  handover: (id: number) => `/rentals/${id}/handover`,
  returnRental: (id: number) => `/rentals/${id}/return`,
  reschedules: (id: number) => `/rentals/${id}/reschedules`,
  cancel: (id: number) => `/rentals/${id}/cancel`,
} as const

export const TEACHING_API_PATHS = {
  courses: '/teaching/courses',
  courseDetail: (id: number) => `/teaching/courses/${id}`,
  deactivateCourse: (id: number) => `/teaching/courses/${id}/deactivate`,
  activateCourse: (id: number) => `/teaching/courses/${id}/activate`,
  courseSessions: (id: number) => `/teaching/courses/${id}/sessions`,
  courseSessionBatches: (id: number) => `/teaching/courses/${id}/session-batches`,
  sessions: '/teaching/sessions',
  sessionDetail: (id: number) => `/teaching/sessions/${id}`,
  sessionReschedules: (id: number) => `/teaching/sessions/${id}/reschedules`,
  sessionCancel: (id: number) => `/teaching/sessions/${id}/cancel`,
} as const

export const MAINTENANCE_API_PATHS = {
  faults: '/maintenance/faults',
  faultDetail: (id: number) => `/maintenance/faults/${id}`,
  faultLogs: (id: number) => `/maintenance/faults/${id}/logs`,
  faultTriage: (id: number) => `/maintenance/faults/${id}/triage`,
  faultRepair: (id: number) => `/maintenance/faults/${id}/repair`,
  faultComplete: (id: number) => `/maintenance/faults/${id}/complete`,
  faultAccept: (id: number) => `/maintenance/faults/${id}/accept`,
  faultClosure: (id: number) => `/maintenance/faults/${id}/closure`,
  equipmentScrap: (equipmentId: number) => `/maintenance/equipment/${equipmentId}/scrap`,
  scraps: '/maintenance/scraps',
  consumables: '/maintenance/consumables',
  consumableDetail: (id: number) => `/maintenance/consumables/${id}`,
  consumableLowStock: '/maintenance/consumables/low-stock',
  consumableStockIn: (id: number) => `/maintenance/consumables/${id}/stock-in`,
  consumableStockOut: (id: number) => `/maintenance/consumables/${id}/stock-out`,
  consumableMovements: (id: number) => `/maintenance/consumables/${id}/movements`,
  materialRequests: '/maintenance/material-requests',
  myMaterialRequests: '/maintenance/material-requests/mine',
  withdrawMaterialRequest: (id: number) => `/maintenance/material-requests/${id}/withdraw`,
  linkMaterialRequest: (id: number) => `/maintenance/material-requests/${id}/link`,
  issueMaterialRequest: (id: number) => `/maintenance/material-requests/${id}/issue`,
  completeMaterialRequest: (id: number) => `/maintenance/material-requests/${id}/complete`,
} as const

export const SOFTWARE_API_PATHS = {
  list: '/software',
  dueUpdates: '/software/due-updates',
  detail: (id: number) => `/software/${id}`,
  completeUpdate: (id: number) => `/software/${id}/complete-update`,
} as const
