// 登录账号规则（开发期）：
//   U + 学号 → 本校学生（student, type=local）
//   I + 学号 → 留学生（student, type=intl，仅 HSK）
//   E + 工号 → 教职工（E + 4位入职年份 + 4位入职顺序）
// 密码开发期统一 admin。

const KEY = 'd15_user'

// 教职工：工号 → 角色（工号形式相同，角色由岗位分配，开发期用映射表模拟）
const STAFF = {
  E20180301: { role: 'jiaowu', name: '张老师' },
  E20170215: { role: 'approver', name: '赵老师' },
  E20190601: { role: 'archivist', name: '陈老师' },
  E20200301: { role: 'intl', name: '刘老师' },
  E20190512: { role: 'teacher', name: '李老师' },
}

export const DEMO_ACCOUNTS = [
  { account: 'U202441119', role: '本校学生' },
  { account: 'I202600001', role: '留学生（仅 HSK）' },
  { account: 'E20190512', role: '教师' },
  { account: 'E20180301', role: '教务处' },
  { account: 'E20170215', role: '审批人员' },
  { account: 'E20190601', role: '归档人员' },
  { account: 'E20200301', role: '留学生管理人员' },
]

export function detectRole(account) {
  const a = String(account || '').trim().toUpperCase()
  if (a.startsWith('U')) return { role: 'student', type: 'local', name: '本校学生' }
  if (a.startsWith('I')) return { role: 'student', type: 'intl', name: '留学生' }
  if (a.startsWith('E')) {
    const s = STAFF[a]
    return s ? { role: s.role, type: 'staff', name: s.name } : { role: 'teacher', type: 'staff', name: '教师' }
  }
  return null
}

export function login(account, password) {
  if (password !== 'admin') return { ok: false, msg: '密码错误（开发期统一为 admin）' }
  const info = detectRole(account)
  if (!info) return { ok: false, msg: '账号不存在：学号 U/I 开头、工号 E 开头' }
  const user = { account: String(account).trim(), ...info }
  localStorage.setItem(KEY, JSON.stringify(user))
  return { ok: true, user }
}

export function currentUser() {
  try { return JSON.parse(localStorage.getItem(KEY) || 'null') } catch { return null }
}

export function logout() {
  localStorage.removeItem(KEY)
}