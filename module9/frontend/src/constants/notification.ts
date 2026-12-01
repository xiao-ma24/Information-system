import type { Notification } from '@/api/types/notification'

export type NotificationType = Notification['type']

export const NOTIFICATION_TYPE_LABELS: Record<NotificationType, string> = {
  reservation: '预约审核',
  review: '审核结果',
  fault: '故障报修',
  software: '软件更新',
  hardware: '硬件更换',
  consumable: '耗材预警',
  usage: '设备状态',
  system: '系统通知',
} as const

export const NOTIFICATION_TYPE_OPTIONS: { label: string; value: NotificationType }[] = [
  { label: '预约待审通知', value: 'reservation' },
  { label: '故障报修通知', value: 'fault' },
  { label: '软件更新预警', value: 'software' },
  { label: '硬件更换预警', value: 'hardware' },
  { label: '耗材预警与申购', value: 'consumable' },
  { label: '审核结果通知', value: 'review' },
  { label: '设备运行通知', value: 'usage' },
  { label: '系统通知', value: 'system' },
]

export const NOTIFICATION_TYPE_COLORS: Record<NotificationType, { bg: string; text: string }> = {
  reservation: { bg: 'bg-teal-50 dark:bg-teal-500/15', text: 'text-teal-700 dark:text-teal-300' },
  review: { bg: 'bg-emerald-50 dark:bg-emerald-500/15', text: 'text-emerald-700 dark:text-emerald-300' },
  fault: { bg: 'bg-rose-50 dark:bg-rose-500/15', text: 'text-rose-700 dark:text-rose-300' },
  software: { bg: 'bg-amber-50 dark:bg-amber-500/15', text: 'text-amber-700 dark:text-amber-300' },
  hardware: { bg: 'bg-red-50 dark:bg-red-500/15', text: 'text-red-700 dark:text-red-300' },
  consumable: { bg: 'bg-orange-50 dark:bg-orange-500/15', text: 'text-orange-700 dark:text-orange-300' },
  system: { bg: 'bg-sky-50 dark:bg-sky-500/15', text: 'text-sky-700 dark:text-sky-300' },
  usage: { bg: 'bg-indigo-50 dark:bg-indigo-500/15', text: 'text-indigo-700 dark:text-indigo-300' },
}

export const NOTIFICATION_TEXT = {
  title: '消息通知',
  subtitle: '',
  filter: {
    allTypes: '全部通知类型',
    allStatus: '全部状态',
    unread: '未读',
    read: '已读',
  },
  summary: {
    totalPrefix: '共',
    totalSuffix: '条通知',
  },
  actions: {
    markAllRead: '全部已读',
    markRead: '标记已读',
  },
  empty: {
    title: '暂无通知',
    description: '没有找到符合条件的通知',
    allRead: '所有消息都已读',
  },
  result: {
    loadFailedTitle: '加载失败',
    loadFailedDescription: '无法获取通知列表，请稍后重试',
  },
  bell: {
    title: '消息通知',
    markAllRead: '全部已读',
    empty: '暂无新消息',
    viewAll: '全部通知',
  },
} as const
