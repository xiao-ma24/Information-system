/** 格式化工具 */

export function formatDateTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

export function formatDate(value) {
  if (!value) return '—'
  return String(value).slice(0, 10)
}

export function formatMoney(value) {
  if (value === null || value === undefined || value === '') return '—'
  const n = Number(value)
  if (Number.isNaN(n)) return String(value)
  return n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

export function formatNumber(value) {
  if (value === null || value === undefined || value === '') return '—'
  const n = Number(value)
  return Number.isNaN(n) ? String(value) : n.toLocaleString('zh-CN')
}

/** 把 {a:1,b:2} 转成 "a=1&b=2"，用于条件摘要展示 */
export function conditionText(obj) {
  const entries = Object.entries(obj || {}).filter(([, v]) => v !== '' && v !== null && v !== undefined)
  if (entries.length === 0) return '无条件'
  return entries.map(([k, v]) => `${k}=${v}`).join(' & ')
}
