export const LAB_STATUS_FILTERS = [
  { label: '全部', value: null },
  { label: '开放中', value: 'open' },
  { label: '已关闭', value: 'closed' },
  { label: '维护中', value: 'maintenance' },
] as const

export const LAB_TYPE_LABELS: Record<string, string> = {
  shared: '开放共享',
  research: '科研专用',
  teaching: '教学专用',
}

export const LAB_TYPE_OPTIONS = [
  { label: '开放共享实验室', value: 'shared' },
  { label: '科研专用实验室', value: 'research' },
  { label: '教学专用实验室', value: 'teaching' },
] as const

export const LAB_STATUS_BADGE: Record<string, { text: string; cls: string; dot: string }> = {
  open: {
    text: '开放中',
    cls: 'bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-500/15 dark:text-emerald-300 dark:border-emerald-500/30 font-medium rounded-full',
    dot: 'bg-emerald-500',
  },
  closed: {
    text: '已关闭',
    cls: 'bg-rose-50 text-rose-700 border border-rose-200 dark:bg-rose-500/15 dark:text-rose-300 dark:border-rose-500/30 font-medium rounded-full',
    dot: 'bg-rose-500',
  },
  maintenance: {
    text: '维护中',
    cls: 'bg-amber-50 text-amber-700 border border-amber-200 dark:bg-amber-500/15 dark:text-amber-300 dark:border-amber-500/30 font-medium rounded-full',
    dot: 'bg-amber-500',
  },
}

export const LAB_MESSAGE = {
  updateSuccess: '更新成功',
  createSuccess: '创建成功',
  operationFailed: '操作失败，请重试',
} as const

export const LAB_FORM_RULES_MESSAGE = {
  nameRequired: '请输入实验室名称',
  buildingRequired: '请输入楼栋',
  roomNumberRequired: '请输入房间号',
  capacityRequired: '请输入容纳人数',
  openTimeRequired: '请输入开放时间',
  closeTimeRequired: '请输入关闭时间',
} as const
