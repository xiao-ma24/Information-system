export interface Notification {
  id: number
  title: string
  content: string
  type: 'reservation' | 'review' | 'system' | 'usage' | 'fault' | 'software' | 'hardware' | 'consumable'
  read: boolean
  reservationId: number | null
  createdAt: string
}

export type NotificationEventType =
  | 'submit'
  | 'approve'
  | 'reject'
  | 'modify'
  | 'cancel'
  | 'check-in'
  | 'check-out'
  | 'lock'
  | 'unlock'

export interface NotificationSubscription {
  eventType: NotificationEventType
  enabled: boolean
}
