/**
 * 状态码 → 文案 + 颜色。
 * 取值与数据字典「取值范围/约束」列完全一致，不在前端另造词。
 */

// 报修状态 lg_repair_order.repair_status
export const REPAIR_STATUS = {
  0: { label: '待受理', type: 'warning' },
  1: { label: '处理中', type: 'primary' },
  2: { label: '已完成', type: 'success' },
  3: { label: '已取消', type: 'info' }
}

// 申领状态 lg_requisition.requisition_status
// 注意：2 = 已生成最终申领单（终态）。单据生成后移交物资管理组处理出库发放，
// 本系统不做"发放"动作。
export const REQUISITION_STATUS = {
  0: { label: '待审批', type: 'warning' },
  1: { label: '已批准', type: 'primary' },
  2: { label: '已生成最终单', type: 'success' },
  3: { label: '已驳回', type: 'danger' },
  4: { label: '已取消', type: 'info' }
}

// 排班状态 lg_schedule.schedule_status
export const SCHEDULE_STATUS = {
  0: { label: '待确认', type: 'warning' },
  1: { label: '已确认', type: 'success' },
  2: { label: '已取消', type: 'info' }
}

// 核对状态（申领的计划/预算核对）
export const CHECK_STATUS = {
  0: { label: '待核对', type: 'info' },
  1: { label: '已通过', type: 'success' },
  2: { label: '已退回', type: 'danger' }
}

// 紧急程度 lg_repair_order.urgency
export const URGENCY = {
  1: { label: '一般', color: '#909399' },
  2: { label: '紧急', color: '#e6a23c' },
  3: { label: '特急', color: '#f56c6c' }
}

// 支付方式 lg_payment_bill.pay_method
export const PAY_METHOD = {
  1: '现金',
  2: '银行卡',
  3: '微信',
  4: '支付宝',
  5: '转账'
}

// 收费状态 lg_charge_bill.charge_status
export const CHARGE_STATUS = {
  0: { label: '待缴', type: 'warning' },
  1: { label: '部分缴', type: 'primary' },
  2: { label: '已缴', type: 'success' },
  3: { label: '已作废', type: 'info' },
  4: { label: '已退款', type: 'info' }
}

// 住宿/退宿申请审批状态 lg_dorm_apply.approve_status
export const APPLY_STATUS = {
  0: { label: '待审批', type: 'warning' },
  1: { label: '已通过', type: 'success' },
  2: { label: '已驳回', type: 'danger' },
  3: { label: '已撤回', type: 'info' }
}

// 申请类型 lg_dorm_apply.apply_type
export const APPLY_TYPE = {
  1: '住宿申请',
  2: '退宿申请'
}

export const SHIFTS = ['早班', '中班', '晚班']

/**
 * 系统面向角色共 5 个，与数据字典 lg_query_auth.role_code 一致。
 * 「财务」「宿管」这类细差别不另立角色，由 department / position 在系统内部判断。
 */
export const ROLES = ['学生', '教职工', '后勤员工', '部门管理员', '系统管理员']

/** 后勤内部人员（可进入申领、排班等内部模块） */
export const INTERNAL_ROLES = ['后勤员工', '部门管理员', '系统管理员']

/** 可查看全校报修工单的角色 */
export const REPAIR_VIEW_ALL_ROLES = ['部门管理员', '系统管理员']

export const REQUISITION_ROLES = INTERNAL_ROLES
export const SCHEDULE_ROLES = INTERNAL_ROLES

// 房间状态 lg_dormitory.dorm_status
export const DORM_STATUS = {
  0: { label: '正常', type: 'success' },
  1: { label: '维修', type: 'warning' },
  2: { label: '停用', type: 'info' }
}

// 床位状态 lg_bed.bed_status
export const BED_STATUS = {
  0: { label: '空闲', type: 'success' },
  1: { label: '已入住', type: 'primary' },
  2: { label: '维修', type: 'warning' },
  3: { label: '停用', type: 'info' }
}

// 物品交还核验 lg_dorm_checkout.item_check_result
export const ITEM_CHECK = {
  0: { label: '待核验', type: 'warning' },
  1: { label: '通过', type: 'success' },
  2: { label: '需补办', type: 'danger' }
}
// 公告状态 lg_notice.notice_status
export const NOTICE_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '待审核', type: 'warning' },
  2: { label: '已发布', type: 'success' },
  3: { label: '已退回', type: 'danger' },
  4: { label: '已撤回', type: 'info' }
}

// 公告类型
export const NOTICE_TYPES = ['通知', '公示', '制度', '其他']

// 投诉状态 lg_complaint_order.complaint_status
export const COMPLAINT_STATUS = {
  0: { label: '待受理', type: 'warning' },
  1: { label: '处理中', type: 'primary' },
  2: { label: '已办结', type: 'success' },
  3: { label: '已关闭', type: 'info' }
}

// 投诉类型
export const COMPLAINT_TYPES = ['服务态度', '食品安全', '环境卫生', '收费争议', '维修质量', '其他']

// 通勤排班状态 lg_vehicle_schedule.schedule_status
export const VEHICLE_SCHEDULE_STATUS = {
  0: { label: '待确认', type: 'warning' },
  1: { label: '已确认', type: 'primary' },
  2: { label: '已公示', type: 'success' },
  3: { label: '已取消', type: 'info' },
  4: { label: '已驳回', type: 'danger' }
}

// 入住记录状态 lg_dorm_checkin.status
export const DORM_CHECKIN_STATUS = {
  0: { label: '已取消', type: 'info' },
  1: { label: '有效', type: 'success' },
  2: { label: '已退宿', type: 'primary' }
}

// 缴费记录状态 lg_payment_bill.payment_status
export const PAYMENT_STATUS = {
  0: { label: '待确认', type: 'warning' },
  1: { label: '成功', type: 'success' },
  2: { label: '失败', type: 'danger' },
  3: { label: '已退款', type: 'info' }
}

// 账单来源 lg_charge_bill.source_type
export const CHARGE_SOURCE = {
  METER: '抄表生成',
  PARKING: '停车记录生成',
  PARK_ANNUAL: '停车包年',
  PARK_ENTRY: '停车单次'
}

/**
 * 通用查询：字段名 → 状态字典。
 * 同时用于「条件列渲染成下拉」和「结果列把 0/1/2 显示成文字」。
 * 注意 schedule_status 在人员排班和通勤排班里含义不同，查询结果里按主题区分，
 * 这里放的是人员排班的默认值。
 */
export const STATUS_FIELD_OPTIONS = {
  repair_status: REPAIR_STATUS,
  requisition_status: REQUISITION_STATUS,
  schedule_status: SCHEDULE_STATUS,
  charge_status: CHARGE_STATUS,
  approve_status: APPLY_STATUS,
  complaint_status: COMPLAINT_STATUS,
  notice_status: NOTICE_STATUS,
  dorm_status: DORM_STATUS,
  bed_status: BED_STATUS,
  item_check_result: ITEM_CHECK,
  payment_status: PAYMENT_STATUS,
  urgency: URGENCY
}