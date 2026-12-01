// 状态码 → 中文
export const statusText = {
  '00': '草稿', '01': '待审核', '02': '审核中', '03': '已通过', '04': '已退回',
  '11': '待备案', '12': '已备案', '21': '待归档', '22': '已归档',
}
export function st(code) { return statusText[code] || code || '—' }

// 出访/返校状态（出境中、已返回等，非审核）
export const tripStatusText = {
  '01': '待出境', '02': '出境中', '03': '已返回',
}
export function tripSt(code) { return tripStatusText[code] || code || '—' }