// The campus authentication service is the only source of login state.
let user = null

const STAFF_ROLES = {
  M15_JIAOWU: 'jiaowu',
  M15_APPROVER: 'approver',
  M15_ARCHIVIST: 'archivist',
  M15_INTL: 'intl',
}

function mapCampusUser(campus) {
  const account = campus.business_id || campus.user_id
  const roleCode = String(campus.role || '').toUpperCase()
  let role = STAFF_ROLES[roleCode]
  if (roleCode === 'STUDENT') role = 'student'
  if (roleCode === 'TEACHER') role = 'teacher'
  if (!role) return null
  return {
    account,
    name: campus.name,
    role,
    type: role === 'student' ? (String(account).startsWith('I') ? 'intl' : 'local') : 'staff',
  }
}

export function currentUser() { return user }

export async function loadUser() {
  const response = await fetch('/api/auth/me', { credentials: 'same-origin' })
  if (!response.ok) { user = null; return null }
  user = mapCampusUser(await response.json())
  return user
}

export async function logout() {
  await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' })
  user = null
}
