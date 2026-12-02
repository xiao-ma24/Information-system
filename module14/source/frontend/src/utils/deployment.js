export const campusMode = import.meta.env.MODE === 'campus'
export const moduleBase = import.meta.env.BASE_URL

export function redirectToLogin() {
  if (campusMode) {
    window.location.replace('/')
    return
  }

  const { pathname, search, hash } = window.location
  if (pathname !== '/login') {
    const query = new URLSearchParams({ redirect: pathname + search + hash })
    window.location.replace(`/login?${query}`)
  }
}

export function attachmentUrl(path) {
  if (!path) return ''
  const relative = (path.startsWith(moduleBase) ? path.slice(moduleBase.length) : path).replace(/^\/+/, '')
  return /^(uploads|files)\//.test(relative)
    ? `${moduleBase}api/files/content?path=${encodeURIComponent('/' + relative)}`
    : path
}

export function isInlineAttachment(fileType) {
  const type = String(fileType || '').toLowerCase()
  return ['pdf', 'png', 'jpg', 'jpeg', 'gif', 'webp', 'txt', 'md', 'text', 'log'].includes(type)
}
