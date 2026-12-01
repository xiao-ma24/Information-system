// 本地预览已上传的文件（PDF/图片，浏览器打开）
export function previewFile(file) {
  const raw = file && (file.raw || file)
  if (!raw || !(raw instanceof Blob)) return
  const url = URL.createObjectURL(raw)
  window.open(url, '_blank')
}