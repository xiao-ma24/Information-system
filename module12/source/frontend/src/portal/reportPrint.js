const esc = (value) => String(value ?? '—').replace(/[&<>"']/g, (ch) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch]))

const stamp = () => {
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}`
}

const items = [
  ['height', '身高', 'cm'], ['weight', '体重', 'kg'], ['pressure', '血压', 'mmHg'], ['vision', '视力', ''],
  ['blood_test', '血常规', ''], ['liver', '肝功能', ''], ['ecg', '心电图', ''], ['urine', '尿常规', ''], ['chest', '胸部 X 光', ''],
]

export const sheetStyles = `
*{box-sizing:border-box} .sheet{margin:0 auto;padding:12mm;background:#fff;color:#1d2b32;font-family:"Microsoft YaHei","PingFang SC",-apple-system,sans-serif;width:100%}
.sheet .head{display:flex;align-items:flex-end;justify-content:space-between;border-bottom:3px double #10394a;padding-bottom:6mm}
.sheet .head h1{margin:0;font-size:20px;letter-spacing:4px;color:#10394a}
.sheet .head p{margin:5px 0 0;font-size:11px;color:#5b7079;letter-spacing:1px}
.sheet .head h2{margin:0;font-size:22px;letter-spacing:6px;color:#0f766e;text-align:right}
.sheet .meta{margin:6mm 0 4mm;display:grid;grid-template-columns:repeat(3,1fr);gap:2.4mm 6mm;font-size:12.5px}
.sheet .meta span{color:#70848c;margin-right:6px}
.sheet .meta strong{font-weight:600}
.sheet table{width:100%;border-collapse:collapse;font-size:12.5px}
.sheet th,.sheet td{border:1px solid #cfd9de;padding:2.2mm 3mm;text-align:left}
.sheet th{background:#eef4f5;color:#10394a;font-weight:600;letter-spacing:1px}
.sheet h3{margin:6mm 0 2.5mm;font-size:14px;color:#10394a;border-left:4px solid #0f766e;padding-left:3mm}
.sheet .block{border:1px solid #cfd9de;border-radius:2mm;padding:3mm;font-size:13px;line-height:1.85;min-height:18mm;white-space:pre-wrap}
.sheet .note{color:#5b7079;font-size:11.5px;line-height:1.8;margin:5mm 0 0}
.sheet .foot{margin-top:8mm;display:flex;justify-content:space-between;font-size:11.5px;color:#5b7079;border-top:1px dashed #cfd9de;padding-top:4mm}
.sheet .seal{margin-top:6mm;text-align:right;font-size:12px;color:#10394a}
.sheet .seal i{display:inline-block;margin-top:3mm;font-style:normal;color:#b03a2e;border:2px solid #b03a2e;border-radius:50%;width:30mm;height:30mm;line-height:28mm;text-align:center;transform:rotate(-12deg);letter-spacing:1px;font-size:11px}
@media print{ body{background:#fff} .sheet{width:auto;padding:8mm} @page{size:A4;margin:8mm} }
`

const full = (title, body) => `<!doctype html><html lang="zh-CN"><head><meta charset="utf-8" /><title>${esc(title)}</title>
<style>body{margin:0;background:#f2f4f5}${sheetStyles}</style></head><body>${body}</body></html>`

const preview = (body) => `<style>${sheetStyles}</style>${body}`

const header = (title) => `<header class="head"><div><h1>校医院</h1><p>CAMPUS CLINIC · 健康管理中心</p></div><h2>${esc(title)}</h2></header>`

export function examReportBody(exam, patient, profile = {}) {
  const details = exam.details || {}
  const rows = items.map(([key, label, unit]) => `<tr><th style="width:34%">${label}</th><td>${details[key] ? esc(details[key]) + (unit ? ' ' + unit : '') : '—'}</td></tr>`).join('')
  const meta = `<section class="meta">
    <div><span>姓名</span><strong>${esc(patient?.name)}</strong></div>
    <div><span>性别</span><strong>${esc(profile.gender)}</strong></div>
    <div><span>年龄</span><strong>${profile.age ? esc(profile.age) + ' 岁' : '—'}</strong></div>
    <div><span>患者编号</span><strong>${esc(patient?.campus_id)}</strong></div>
    <div><span>体检日期</span><strong>${esc(exam.day)}</strong></div>
    <div><span>体检套餐</span><strong>${esc(details.package || '健康体检')}</strong></div>
  </section>`
  return `<main class="sheet">${header('健康体检报告')}${meta}
  <table><thead><tr><th>检查项目</th><th>检查结果</th></tr></thead><tbody>${rows}</tbody></table>
  <h3>总检结论</h3><div class="block">${esc(exam.conclusion || '未见明显异常')}</div>
  <h3>健康建议</h3><div class="block">${esc(exam.advice || '保持规律作息，均衡饮食，适量运动。')}</div>
  <p class="note">说明：本报告仅反映本次体检项目结果，如有异常请结合临床进一步检查。</p>
  <div class="foot"><span>体检医生：${esc(exam.doctor || '校医院体检中心')}</span><span>报告时间：${esc(stamp())}</span></div>
  <div class="seal">校医院体检中心<i>体检专用章</i></div></main>`
}

export function checkReportBody(report, patient) {
  const meta = `<section class="meta">
    <div><span>姓名</span><strong>${esc(report.patient_name || patient?.name)}</strong></div>
    <div><span>患者编号</span><strong>${esc(patient?.campus_id)}</strong></div>
    <div><span>检查日期</span><strong>${esc(report.day)}</strong></div>
    <div><span>检查科室</span><strong>${esc(report.department)}</strong></div>
    <div><span>报告编号</span><strong>${esc(report.id)}</strong></div>
    <div><span>报告状态</span><strong>${report.result ? '已发布' : '待审核'}</strong></div>
  </section>`
  return `<main class="sheet">${header('检查报告')}${meta}
  <h3>${esc(report.name)}</h3>
  <div class="block">${esc(report.result || '报告待审核，审核完成后可查看结果。')}</div>
  <h3>医师备注</h3><div class="block">${esc(report.remark || '—')}</div>
  <p class="note">说明：检查结果仅供临床参考，请携带本报告至接诊医生处复诊。</p>
  <div class="foot"><span>报告医生：${esc(report.doctor || '校医院检查科室')}</span><span>打印时间：${esc(stamp())}</span></div>
  <div class="seal">校医院<i>检查报告专用章</i></div></main>`
}

export const examPreviewHtml = (exam, patient, profile) => preview(examReportBody(exam, patient, profile))
export const examPrintHtml = (exam, patient, profile) => full('健康体检报告', examReportBody(exam, patient, profile))
export const checkPreviewHtml = (report, patient) => preview(checkReportBody(report, patient))
export const checkPrintHtml = (report, patient) => full('检查报告', checkReportBody(report, patient))

export function printReport(title, html) {
  const frame = document.createElement('iframe')
  frame.style.position = 'fixed'
  frame.style.right = '0'
  frame.style.bottom = '0'
  frame.style.width = '0'
  frame.style.height = '0'
  frame.style.border = '0'
  document.body.append(frame)
  frame.contentDocument.open()
  frame.contentDocument.write(html)
  frame.contentDocument.close()
  frame.contentWindow.addEventListener('afterprint', () => frame.remove(), { once: true })
  setTimeout(() => {
    frame.contentWindow.focus()
    frame.contentWindow.print()
  }, 120)
  setTimeout(() => frame.remove(), 120_000)
}
