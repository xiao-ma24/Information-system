import { onUnmounted, ref } from 'vue'
import { attachmentUrl, redirectToLogin } from './deployment'

// Fetch from the module page so the campus session worker can attach this tab's session.
// A PDF iframe or image request is a separate browser client and may lack that binding.
export function useAttachmentPreview() {
  const previewUrl = ref('')
  const previewError = ref('')
  const previewLoading = ref(false)
  let controller

  function clearPreview() {
    controller?.abort()
    controller = undefined
    if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
    previewUrl.value = ''
    previewError.value = ''
    previewLoading.value = false
  }

  async function fetchAttachment(path, signal) {
    const response = await fetch(attachmentUrl(path), { credentials: 'same-origin', signal })
    if (response.status === 401) redirectToLogin()
    if (!response.ok) throw new Error(`HTTP ${response.status}`)
    return response.blob()
  }

  async function loadPreview(path) {
    clearPreview()
    if (!path) return
    const request = new AbortController()
    controller = request
    previewLoading.value = true
    try {
      const blob = await fetchAttachment(path, request.signal)
      if (!request.signal.aborted) previewUrl.value = URL.createObjectURL(blob)
    } catch (error) {
      if (!request.signal.aborted) previewError.value = `文件读取失败：${error.message}`
    } finally {
      if (controller === request) previewLoading.value = false
    }
  }

  async function downloadAttachment(path, filename) {
    const blob = await fetchAttachment(path)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = filename || '附件'
    link.click()
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  }

  onUnmounted(clearPreview)
  return { previewUrl, previewError, previewLoading, clearPreview, loadPreview, downloadAttachment }
}
