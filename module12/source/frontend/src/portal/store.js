import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { api, apiBase } from '../clinic'
import { campusMode, sessionKey, setSession, token } from './session'

export const data = ref(null)
export const loadError = ref('')
export const pending = ref(false)
export const methods = ['校园卡', '微信', '支付宝']
export const cash = (cents) => (cents / 100).toFixed(2) + ' 元'
export const available = (row) => row && !row.closed ? Math.max(0, row.capacity - row.booked - row.frozen) : 0
export const billStatus = { pending: '待支付', paid: '已支付', refunded: '已退费' }
export const visitStatus = { waiting: '待就诊', active: '就诊中', completed: '已完成', cancelled: '已取消' }
export const number = (value) => String(value).padStart(3, '0')

let sequence = 0
let applied = 0
watch(token, () => { data.value = null; loadError.value = '' }, { flush: 'sync' })
watch(data, (snapshot) => {
  window.dispatchEvent(new CustomEvent('clinic:snapshot', { detail: { data: snapshot, token: sessionKey() } }))
}, { flush: 'sync' })
export async function load() {
  if (!campusMode && !token.value) return
  const request = ++sequence
  const current = sessionKey()
  try {
    const result = await api('/portal/data')
    if (request < applied || current !== sessionKey()) return
    applied = request
    data.value = result
    loadError.value = ''
  } catch (error) {
    if (request < applied || current !== sessionKey()) return
    applied = request
    if (campusMode && (error.status === 401 || error.status === 403)) data.value = null
    if (error.code === 'UNAUTHENTICATED') setSession()
    else loadError.value = error.status === 403 ? error.message : '暂时无法加载校医院数据'
  }
}

export function refreshOnChange() {
  const stream = new EventSource(apiBase + '/events')
  stream.addEventListener('refresh', load)
  const timer = setInterval(load, 30_000)
  return () => { stream.close(); clearInterval(timer) }
}

export async function act(name, body, message) {
  if (pending.value) return null
  pending.value = true
  try {
    const result = await api('/portal/actions/' + name, body)
    await load()
    if (message) ElMessage.success(message)
    return result
  } catch (error) {
    if (error.code === 'UNAUTHENTICATED') setSession()
    ElMessage({
      type: 'error',
      message: error.message || '操作失败，请重试',
      appendTo: document.querySelector('.portal-modal[open]') || document.body,
    })
    return null
  } finally {
    pending.value = false
  }
}

export function downloadCsv(filename, headers, rows) {
  const cell = (value) => {
    const text = String(value ?? '')
    return '"' + (/^[\s]*[=+\-@]/.test(text) ? "'" : '') + text.replaceAll('"', '""') + '"'
  }
  const file = new Blob(['\ufeff' + [headers, ...rows].map((row) => row.map(cell).join(',')).join('\r\n')], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(file)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename + '.csv'
  anchor.click()
  setTimeout(() => URL.revokeObjectURL(url), 5000)
}

export function printDocument(title, rows) {
  const frame = document.createElement('iframe')
  frame.className = 'portal-print-frame'
  frame.title = title
  document.body.append(frame)
  const doc = frame.contentDocument
  doc.title = title
  doc.documentElement.lang = 'zh-CN'
  const heading = doc.createElement('h1')
  heading.textContent = title
  doc.body.append(heading)
  for (const row of rows) {
    const line = doc.createElement('p')
    line.textContent = row
    line.style.whiteSpace = 'pre-wrap'
    doc.body.append(line)
  }
  frame.contentWindow.addEventListener('afterprint', () => frame.remove(), { once: true })
  frame.contentWindow.focus()
  frame.contentWindow.print()
  setTimeout(() => frame.remove(), 60_000)
}

export function receiptLines(receipt) {
  return [
    '凭证编号　' + (receipt.code || receipt.id), '支付日期　' + receipt.day, '支付方式　' + receipt.method,
    ...receipt.items.map((row) => row.department + '　' + row.item + '　' + cash(row.amount) +
      (row.status === 'refunded' ? '（已退费）' : '')),
    '费用合计　' + cash(receipt.amount),
    ...(receipt.insurance ? ['医保报销　' + cash(receipt.insurance)] : []),
    '个人支付　' + cash(receipt.amount - receipt.insurance), '校医院本地演示凭证',
    ...(receipt.refunded ? ['已退费用　' + cash(receipt.refunded), '个人退款　' + cash(receipt.refund_personal), '个人净支付　' + cash(receipt.net_personal)] : []),
  ]
}
