export const campusMode = import.meta.env.MODE === 'campus'
export const moduleBase = import.meta.env.BASE_URL

export function activityImageUrl(url) {
  return campusMode && url?.startsWith('/api/') ? moduleBase + url.slice(1) : url
}
