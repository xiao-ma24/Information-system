// Unified request wrapper per DBA integration note: cookie carried by browser, 401 -> login.
export async function request(path, options = {}) {
  const response = await fetch(path.startsWith('/api/') ? `/m11${path}` : path, {
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json' },
    ...options
  })
  if (response.status === 401) {
    if (location.hash !== '#/login') {
      window.dispatchEvent(new Event('library-session-expired'))
      location.hash = '#/login'
    }
    const body = await response.json().catch(() => ({}))
    throw new Error(body.msg || '未登录')
  }
  if (response.status === 403) {
    const body = await response.json().catch(() => ({}))
    throw new Error(body.msg || '无权限')
  }
  if (!response.ok) {
    const body = await response.json().catch(() => ({}))
    throw new Error(body.msg || ('请求失败 ' + response.status))
  }
  const type = response.headers.get('content-type') || ''
  if (type.includes('csv') || type.includes('pdf') || type.includes('spreadsheet') || type.includes('octet-stream')) return response
  const json = await response.json()
  if (json.code !== 0) throw new Error(json.msg || '业务错误')
  return json.data
}

export const get = (p) => request(p)
export const post = (p, data) => request(p, { method: 'POST', body: JSON.stringify(data || {}) })
export const put = (p, data) => request(p, { method: 'PUT', body: JSON.stringify(data || {}) })
export const del = (p) => request(p, { method: 'DELETE' })
