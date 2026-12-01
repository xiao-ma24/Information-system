import type { RentalPaymentStatus, RentalStatus } from '@/api/types/rental'

export const RENTAL_STATUS_LABELS: Record<RentalStatus, string> = {
  submitted: '待交接',
  handed_over: '使用中',
  returned: '已归还',
  cancelled: '已取消',
}

export const RENTAL_PAYMENT_LABELS: Record<RentalPaymentStatus, string> = {
  unpaid: '未付款',
  paid: '已付款',
  refunded: '已退款',
}

export const RENTAL_STATUS_TAG_TYPES: Record<RentalStatus, 'default' | 'success' | 'warning' | 'error' | 'info'> = {
  submitted: 'info',
  handed_over: 'warning',
  returned: 'success',
  cancelled: 'default',
}

export const RENTAL_PAYMENT_TAG_TYPES: Record<RentalPaymentStatus, 'default' | 'success' | 'warning' | 'error' | 'info'> = {
  unpaid: 'warning',
  paid: 'success',
  refunded: 'info',
}

export const RESERVATION_STATUS_LABELS: Record<string, string> = {
  pending: '预约待审批',
  approved: '预约已通过',
  rejected: '预约已拒绝',
  cancelled: '预约已取消',
  'in-use': '预约使用中',
  completed: '预约已完成',
}

export const RENTAL_TEXT = {
  title: '校外租借',
  subtitle: '校外机构合同登记、费用核销、设备交接与归还闭环',
  createButton: '办理租借',
  totalPrefix: '共',
  totalSuffix: '条租借记录',
  emptyText: '暂无租借记录',
  loadFailed: '租借记录加载失败',
  filter: {
    date: '使用日期',
    keyword: '机构 / 合同号',
    keywordPlaceholder: '输入机构名称或合同号',
    paymentStatus: '费用状态',
    status: '租借状态',
    reset: '重置',
  },
  table: {
    period: '使用时段',
    amount: '合同金额',
    contact: '联系人',
    actions: '操作',
    detail: '详情',
    approve: '去审批',
  },
  form: {
    title: '办理校外租借',
    sectionOrg: '机构与合同',
    sectionVenue: '场地与时段',
    sectionUse: '使用信息',
    externalOrg: '校外机构',
    contactName: '联系人',
    contactPhone: '联系电话',
    contractNo: '合同号',
    amount: '合同金额（元）',
    lab: '使用实验室',
    date: '使用日期',
    startTime: '开始时间',
    endTime: '结束时间',
    purpose: '使用目的',
    participants: '参与人数',
    remark: '备注',
    submit: '提交租借',
    cancel: '取消',
    back: '返回列表',
    createSuccess: '租借办理成功，预约待审批',
    createFailed: '租借办理失败',
  },
  detail: {
    back: '返回列表',
    notFound: '租借记录不存在',
    loadFailed: '租借详情加载失败',
    sectionBase: '合同信息',
    sectionVenue: '场地安排',
    sectionFlow: '交接与费用',
    rentalId: '租借编号',
    reservationId: '预约编号',
    createdBy: '经办人',
    createdAt: '办理时间',
    payment: '登记费用',
    pay: '登记付款',
    refund: '登记退款',
    handover: '办理交接',
    return: '办理归还',
    reschedule: '申请改期',
    cancel: '取消租借',
    approve: '去审批预约',
    paymentRemark: '费用备注',
    handoverNo: '交接单号',
    returnNo: '归还单号',
    issueNo: '问题单号',
    refresh: '刷新',
  },
  action: {
    paySuccess: '付款登记成功',
    refundSuccess: '退款登记成功',
    handoverSuccess: '设备交接成功',
    returnSuccess: '设备归还成功',
    rescheduleSuccess: '改期申请已提交，等待审批',
    cancelSuccess: '租借已取消',
    failed: '操作失败',
    confirmCancel: '确认取消该租借？若已收费，可继续登记退款。',
  },
} as const
