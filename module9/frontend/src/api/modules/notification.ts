import client from '../client'
import { NOTIFICATION_API_PATHS } from '../paths'
import type { ApiResponse, PageParams, PageResponse } from '../types/common'
import type { Notification, NotificationSubscription } from '../types/notification'

export interface NotificationQueryParams extends PageParams {
  type?: Notification['type']
  read?: boolean
}

export function getNotifications(params: NotificationQueryParams) {
  return client.get<PageResponse<Notification>>(NOTIFICATION_API_PATHS.list, { params })
}

export function getUnreadCount() {
  return client.get<ApiResponse<number>>(NOTIFICATION_API_PATHS.unreadCount)
}

export function markNotificationRead(id: number) {
  return client.put<ApiResponse<void>>(NOTIFICATION_API_PATHS.markRead(id))
}

export function markAllNotificationsRead() {
  return client.put<ApiResponse<void>>(NOTIFICATION_API_PATHS.markAllRead)
}

export function getNotificationSubscriptions() {
  return client.get<ApiResponse<NotificationSubscription[]>>(NOTIFICATION_API_PATHS.subscriptions)
}

export function updateNotificationSubscriptions(params: NotificationSubscription[]) {
  return client.put<ApiResponse<NotificationSubscription[]>>(NOTIFICATION_API_PATHS.subscriptions, params)
}
