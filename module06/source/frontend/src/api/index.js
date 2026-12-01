import { campusMode, moduleBase } from '../utils/deployment'

const useMock = import.meta.env.MODE !== 'campus' && import.meta.env.VITE_USE_MOCK !== 'false'
const baseURL = campusMode ? `${moduleBase}api` : (import.meta.env.VITE_API_BASE_URL || '/api')

function queryString(params = {}) {
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, value)
    }
  })
  const value = search.toString()
  return value ? `?${value}` : ''
}

async function request(method, path, data = null, base = baseURL) {
  if (useMock) {
    const { mockRequest } = await import('../mock/server')
    return mockRequest(method, path, data)
  }

  const studentId = campusMode ? null : localStorage.getItem('club_demo_user_id')
  const response = await fetch(`${base}${path}`, {
    method,
    credentials: 'same-origin',
    headers: {
      'Content-Type': 'application/json',
      ...(studentId ? { 'X-Student-Id': studentId } : {}),
    },
    ...(data ? { body: JSON.stringify(data) } : {}),
  })
  const payload = await response.json().catch(() => ({}))
  if (!response.ok || (payload.code && payload.code !== 200)) {
    if (response.status === 401) {
      if (campusMode) {
        window.location.replace('/')
      } else {
        localStorage.removeItem('club_current_user')
        localStorage.removeItem('club_demo_user_id')
        if (window.location.pathname !== '/select-identity') {
          const redirect = `${window.location.pathname}${window.location.search}`
          window.location.assign(`/select-identity?redirect=${encodeURIComponent(redirect)}`)
        }
      }
    }
    const error = new Error(payload.message || `请求失败（${response.status}）`)
    error.status = response.status
    throw error
  }
  return payload.data ?? payload
}

export const api = {
  selectIdentity: (payload) => request('POST', '/auth/select', payload),
  me: () => request('GET', '/auth/me'),
  logout: () => request('POST', '/auth/logout', null, '/api'),
  resetDemo: () => request('POST', '/demo/reset'),
  dashboard: () => request('GET', '/dashboard'),
  notifications: () => request('GET', '/notifications'),

  hobbies: {
    get: () => request('GET', '/hobbies'),
    update: (tags) => request('PUT', '/hobbies', { tags }),
  },

  clubs: {
    list: (params) => request('GET', `/clubs${queryString(params)}`),
    get: (id) => request('GET', `/clubs/${id}`),
    register: (payload) => request('POST', '/clubs/register', payload),
    update: (id, payload) => request('PUT', `/clubs/${id}`, payload),
    cancel: (id, payload) => request('POST', `/clubs/${id}/cancel`, payload),
    members: (id, params) =>
      request('GET', `/clubs/${id}/members${queryString(params)}`),
    assessments: (id) => request('GET', `/clubs/${id}/assessments`),
    completedActivities: (id) =>
      request('GET', `/clubs/${id}/completed-activities`),
    reviewMember: (clubId, memberId, payload) =>
      request('PUT', `/clubs/${clubId}/members/${memberId}`, payload),
    join: (id, payload) => request('POST', `/clubs/${id}/join`, payload),
    exit: (id) => request('POST', `/clubs/${id}/exit`),
    myMemberships: () => request('GET', '/memberships/mine'),
    myApplications: () => request('GET', '/club-applications/mine'),
  },

  activities: {
    list: (params) => request('GET', `/activities${queryString(params)}`),
    create: (payload) => request('POST', '/activities', payload),
    registrations: (type, id) =>
      request('GET', `/activities/${type}/${id}/registrations`),
    register: (type, id) =>
      request('POST', `/activities/${type}/${id}/registrations`),
    cancelRegistration: (type, id) =>
      request('POST', `/registrations/${type}/${id}/cancel`),
    myRegistrations: () => request('GET', '/registrations/mine'),
    signIn: (type, id, payload) =>
      request('POST', `/activities/${type}/${id}/signins`, payload),
    saveSummary: (type, id, payload) =>
      request('PUT', `/activities/${type}/${id}/summary`, payload),
    finish: (type, id, payload) =>
      request('POST', `/activities/${type}/${id}/finish`, payload),
    activityHours: (id) =>
      request('GET', `/activities/volunteer/${id}/hours`),
    activityRating: (id) =>
      request('GET', `/activities/sports/${id}/rating`),
    rateActivity: (id, score) =>
      request('PUT', `/activities/sports/${id}/rating`, { score }),
    reviewHour: (activityId, hourId, payload) =>
      request('PUT', `/activities/volunteer/${activityId}/hours/${hourId}`, payload),
    myRecords: () => request('GET', '/activity-records/mine'),
  },

  activityPlaza: {
    posts: () => request('GET', '/activity-plaza/posts'),
    createPost: (payload) => request('POST', '/activity-plaza/posts', payload),
    toggleLike: (postId) =>
      request('POST', `/activity-plaza/posts/${postId}/likes`),
    createReply: (postId, content) =>
      request('POST', `/activity-plaza/posts/${postId}/replies`, { content }),
    deletePost: (postId) =>
      request('DELETE', `/activity-plaza/posts/${postId}`),
    deleteReply: (postId, replyId) =>
      request('DELETE', `/activity-plaza/posts/${postId}/replies/${replyId}`),
  },

  volunteerHours: {
    mine: () => request('GET', '/volunteer-hours/mine'),
    ranking: () => request('GET', '/volunteer-hours/ranking'),
    toggleLike: (studentId) =>
      request('POST', `/volunteer-hours/ranking/${studentId}/like`),
  },

  audits: {
    list: (params) => request('GET', `/audits${queryString(params)}`),
    review: (id, payload) =>
      request('POST', `/audits/${id}/review`, payload),
  },

  assessments: {
    list: () => request('GET', '/assessments'),
    review: (id, payload) =>
      request('PUT', `/assessments/${id}/review`, payload),
  },
}

export { useMock }
