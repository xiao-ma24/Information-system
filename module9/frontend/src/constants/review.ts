import type { ReservationStatus } from '@/api/types/reservation'

export type ReviewStatusTagType = 'warning' | 'success' | 'error' | 'default' | 'info'

export const REVIEW_STATUS_TAG_TYPES: Record<ReservationStatus, ReviewStatusTagType> = {
  pending: 'warning',
  approved: 'success',
  rejected: 'error',
  cancelled: 'default',
  completed: 'info',
  'in-use': 'success',
}

export const REVIEW_ORDER_STEP_STATUS = ['pending', 'approved', 'in-use', 'completed'] as const
export type ReviewOrderStepStatus = (typeof REVIEW_ORDER_STEP_STATUS)[number]

export const REVIEW_ORDER_STEP_LABELS: Record<ReviewOrderStepStatus, string> = {
  pending: '提交',
  approved: '审核',
  'in-use': '使用',
  completed: '完成',
}

export const REVIEW_LIST_TEXT = {
  title: '预约审核',
  summary: {
    pending: '待审核',
    reviewed: '已审核',
    countSuffix: '条',
  },
  result: {
    loadFailedTitle: '加载失败',
    loadFailedDescription: '无法获取审核列表，请稍后重试',
  },
  table: {
    equipment: '设备',
    applicant: '申请人',
    date: '日期',
    timePeriod: '时段',
    purpose: '用途',
    status: '状态',
    actions: '操作',
  },
  actions: {
    view: '查看',
    approve: '通过',
    reject: '拒绝',
  },
  tabs: {
    pending: '待审核',
    reviewed: '已审核',
    emptyPending: '暂无待审核预约',
    emptyReviewed: '暂无已审核记录',
  },
  modal: {
    title: '审核预约',
    applyReservation: '申请预约',
    commentPlaceholder: '审核备注（可选）',
    cancel: '取消',
    confirm: '确认',
  },
  message: {
    approved: '已通过',
    rejected: '已拒绝',
    operationFailed: '操作失败',
  },
} as const

export const ORDER_DETAIL_TEXT = {
  back: '返回',
  result: {
    loadFailedTitle: '加载失败',
    loadFailedDescription: '无法获取订单详情，请稍后重试',
  },
  cards: {
    reservationDetail: '预约详情',
    orderTimeline: '订单时间线',
  },
  descriptions: {
    applicant: '申请人',
    lab: '实验室',
    reservationDate: '预约日期',
    reservationPeriod: '预约时段',
    usagePurpose: '使用目的',
    participants: '参与人数',
    participantsSuffix: '人',
    remark: '备注',
    reviewer: '审核人',
    reviewComment: '审核意见',
    submitTime: '提交时间',
    updateTime: '更新时间',
  },
  timeline: {
    operatorPrefix: '操作人：',
    commentSeparator: '·',
  },
} as const
