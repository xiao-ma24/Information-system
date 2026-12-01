function esc(value) {
  return String(value ?? '').replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]))
}

export function printReceipt(title, rows) {
  const html = `<!doctype html><html><head><meta charset="utf-8"><title>${esc(title)}</title><style>
body{font-family:"Microsoft YaHei",sans-serif;padding:24px;color:#222}
h1{font-size:18px;text-align:center;margin:0 0 4px}
p.sub{text-align:center;color:#666;font-size:12px;margin:0 0 16px}
table{width:100%;border-collapse:collapse;font-size:13px}
td{border:1px solid #999;padding:8px 10px}
td.k{width:120px;background:#f5f5f5}
.foot{margin-top:18px;font-size:12px;color:#555;display:flex;justify-content:space-between}
</style></head><body><h1>北京科技大学图书馆</h1><p class="sub">${esc(title)}</p>
<table>${rows.map(([k, v]) => `<tr><td class="k">${esc(k)}</td><td>${esc(v)}</td></tr>`).join('')}</table>
<div class="foot"><span>打印时间：${esc(new Date().toLocaleString())}</span><span>本凭条由系统生成</span></div></body></html>`
  const iframe = document.createElement('iframe')
  iframe.style.cssText = 'position:fixed;right:100%;width:0;height:0;border:0'
  document.body.appendChild(iframe)
  iframe.onload = () => {
    iframe.contentWindow.focus()
    iframe.contentWindow.print()
    setTimeout(() => iframe.remove(), 1000)
  }
  iframe.srcdoc = html
}
