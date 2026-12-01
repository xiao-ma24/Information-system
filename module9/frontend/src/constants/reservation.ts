import type { ReservationSourceType, ReservationStatus } from '@/api/types/reservation'

export const RESERVATION_STATUS_LABELS: Record<ReservationStatus, string> = {
  pending: '待审核',
  approved: '已通过',
  rejected: '已拒绝',
  cancelled: '已取消',
  completed: '已完成',
  'in-use': '使用中',
}

export const RESERVATION_SOURCE_LABELS: Record<ReservationSourceType, string> = {
  student: '学生预约',
  teacher: '科研预约',
  shared: '开放预约',
  teaching: '教学排课',
  external: '校外租借',
}

export const RESERVATION_SLOT_LEGEND_TEXT = {
  available: '可预约',
  selected: '已选择',
  occupied: '已占用',
} as const

export const RESERVATION_CARD_TEXT = {
  detail: '详情',
  cancel: '取消',
} as const

export const RESERVATION_COMPOSABLE_TEXT = {
  submitSuccess: '预约提交成功，请等待审核',
  submitFailed: '预约失败',
} as const

export const RESERVATION_CALENDAR_TEXT = {
  selectTimeSlotWarning: '请选择预约时段',
  selectContinuousSlotError: '请选择连续的预约时段',
  back: '返回',
  loadFailedTitle: '加载失败',
  loadFailedDescription: '无法获取预约信息，请稍后重试',
  titlePrefix: '预约：',
  selectDateAndSlotTitle: '选择预约日期与时段',
  continuousSlotHint: '请仅选择连续时段，避免跨空档提交。',
  selectedSlotLabel: '已选时段',
  nextStepButton: '下一步：填写用途',
} as const

export const RESERVATION_FORM_TEXT = {
  purposeRequired: '请输入使用目的',
  participantsRequired: '请输入参与人数',
  advisorRequired: '请输入指导教师姓名',
  noSelectedPeriod: '未选择，请返回上一步选择时段',
  missingParamsWarning: '缺少必要参数，请从设备预约页面进入',
  back: '返回',
  cardTitle: '提交预约',
  selectedSlotLabel: '已选时段',
  purposeLabel: '使用目的',
  purposePlaceholder: '请描述预约用途',
  participantsLabel: '参与人数',
  advisorLabel: '指导教师',
  advisorPlaceholder: '请输入指导教师姓名（学生必填）',
  remarkLabel: '备注',
  remarkPlaceholder: '可选备注',
  submitButton: '提交预约',
  cancelButton: '取消',
} as const

export const MY_RESERVATIONS_TEXT = {
  cancelSuccess: '预约已取消',
  cancelFailed: '取消失败',
  title: '我的预约',
  statusPlaceholder: '全部状态',
  totalPrefix: '共',
  totalSuffix: '条记录',
  loadFailedTitle: '加载失败',
  loadFailedDescription: '无法获取预约列表，请稍后重试',
  emptyText: '暂无预约记录',
  toReservationButton: '去预约设备',
} as const

export const RESERVATION_CONFLICT_ALERT_TEXT = {
  title: '预约时段冲突',
  reservedText: '已预约',
} as const

export const LAB_RESERVATION_TEXT = {
  title: '实验室场地预约',
  subtitle: '学生可申请开放共享实验室，教师可申请开放共享或科研专用实验室，提交后进入统一审批流',
  back: '返回',
  identityTitle: '申请人信息',
  name: '姓名',
  studentNo: '学号',
  employeeNo: '工号',
  grade: '年级',
  department: '院系',
  notSet: '未设置',
  labLabel: '使用实验室',
  labPlaceholder: '请选择实验室',
  labLoading: '加载实验室中...',
  labEmpty: '暂无可预约的实验室',
  labHintStudent: '当前仅显示开放中的共享实验室（大三、大四且已获预约许可可提交）',
  labHintTeacher: '支持选择开放共享实验室与科研专用实验室',
  dateLabel: '预约日期',
  datePlaceholder: '请选择日期',
  timeLabel: '预约时段',
  startPlaceholder: '开始时间',
  endPlaceholder: '结束时间',
  participantsLabel: '使用人数',
  capacitySuffix: '人',
  purposeLabel: '使用用途',
  purposePlaceholder: '请描述本次实验课题或场地使用目的',
  equipmentRequirementLabel: '设备与环境需求',
  equipmentRequirementPlaceholder: '如需配套特定仪器、软件环境或耗材，请在此说明（可选）',
  advisorLabel: '指导教师',
  advisorPlaceholder: '请输入指导教师姓名（使用责任人）',
  advisorHint: '学生预约必须填写指导教师，作为本次实验室使用的安全责任人',
  approvalHint: '提交后预约状态为待审核，管理员审批通过后即可按时段使用场地',
  submitButton: '提交预约申请',
  cancelButton: '取消',
  missingLabWarning: '请选择实验室',
  missingDateWarning: '请选择预约日期',
  missingTimeWarning: '请选择完整的预约时段',
  timeOrderWarning: '结束时间必须晚于开始时间',
  submitSuccess: '预约申请已提交，请等待管理员审核',
  loadLabsFailed: '实验室列表加载失败，请稍后重试',
  maxAdvanceDays: 14,
} as const
