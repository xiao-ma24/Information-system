import dayjs from 'dayjs'

export function formatDate(value, pattern = 'YYYY-MM-DD') {
  return value ? dayjs(value).format(pattern) : '—'
}

export function formatDateTime(value) {
  return value ? dayjs(value).format('YYYY-MM-DD HH:mm') : '—'
}

export function formatShortDate(value) {
  return value ? dayjs(value).format('MM月DD日') : '—'
}

export function formatTimeRange(start, end) {
  if (!start) return '—'
  const startDate = dayjs(start)
  const endDate = dayjs(end)
  if (!endDate.isValid()) return startDate.format('MM月DD日 HH:mm')
  if (startDate.isSame(endDate, 'day')) {
    return `${startDate.format('MM月DD日 HH:mm')}–${endDate.format('HH:mm')}`
  }
  return `${startDate.format('MM月DD日 HH:mm')}–${endDate.format('MM月DD日 HH:mm')}`
}

export function formatCurrency(value) {
  if (value === null || value === undefined || value === '') return '—'
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    maximumFractionDigits: 0,
  }).format(value)
}

export function percentage(value) {
  if (value === null || value === undefined || value === '') return '—'
  return `${Number(value).toFixed(1)}%`
}

export function initials(name = '') {
  return name.trim().slice(-2) || '用户'
}

export function durationHours(start, end) {
  if (!start || !end) return 0
  return Math.max(0, dayjs(end).diff(dayjs(start), 'minute') / 60)
}
