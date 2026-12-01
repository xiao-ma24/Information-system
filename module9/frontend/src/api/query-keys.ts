export const reviewKeys = {
  root: ['reviews'] as const,
}

export const reservationKeys = {
  root: ['reservations'] as const,
}

export const rescheduleKeys = {
  root: ['reschedules'] as const,
}

export const orderKeys = {
  root: ['order'] as const,
}

export const dashboardKeys = {
  root: ['dashboard'] as const,
}

export const rentalKeys = {
  root: ['rentals'] as const,
}

export const teachingKeys = {
  courses: ['teaching-courses'] as const,
  sessions: ['teaching-sessions'] as const,
}

export const maintenanceKeys = {
  faults: ['maintenance-faults'] as const,
  scraps: ['maintenance-scraps'] as const,
  consumables: ['maintenance-consumables'] as const,
  materialRequests: ['maintenance-material-requests'] as const,
}

export const softwareKeys = {
  root: ['software'] as const,
  dueUpdates: ['software', 'due-updates'] as const,
}

export const notificationKeys = {
  root: (userId: number | null) => ['notifications', userId] as const,
  list: (userId: number | null) => [...notificationKeys.root(userId), 'list'] as const,
  unreadCount: (userId: number | null) =>
    [...notificationKeys.root(userId), 'unreadCount'] as const,
  page: (userId: number | null, params: Record<string, unknown>) =>
    [...notificationKeys.root(userId), 'page', params] as const,
  subscriptions: (userId: number | null) =>
    [...notificationKeys.root(userId), 'subscriptions'] as const,
}
