export function money(value, withSymbol = true) {
  if (value === null || value === undefined || value === '') return '—'
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  const text = num.toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
  return withSymbol ? `¥ ${text}` : text
}

export function moneyShort(value) {
  if (value === null || value === undefined) return '—'
  const num = Number(value)
  if (Math.abs(num) >= 10000) {
    return `${(num / 10000).toFixed(1)} 万`
  }
  return num.toLocaleString('zh-CN', { maximumFractionDigits: 0 })
}

export function plain(value) {
  if (value === null || value === undefined || value === '') return '—'
  return Number(value).toLocaleString('zh-CN', { maximumFractionDigits: 2 })
}

export function date(value) {
  if (!value) return '—'
  return String(value).slice(0, 10)
}

export function dateTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

export function yearOf(value) {
  if (!value) return null
  return Number(String(value).slice(0, 4))
}

export function leaseYearsText(years) {
  if (years === null || years === undefined) return '—'
  if (years <= 0) return '入住当年'
  return `${years} 年`
}
