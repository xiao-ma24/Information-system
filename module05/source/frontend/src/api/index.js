// 页面调用的全部接口；后端按此清单实现即可对上
import { request } from './http'

export const authApi = {
  login: (username, password) => request('POST', '/auth/login', { data: { username, password } }),
  ssoLogin: (ticket) => request('POST', '/auth/sso-login', { data: { ticket } }),
  me: () => request('GET', '/auth/me'),
  logout: () => request('POST', '/auth/logout')
}

export const dashboardApi = {
  summary: () => request('GET', '/dashboard')
}

export const billApi = {
  list: (status) => request('GET', '/bills', { params: { status } }),
  pay: (id, channel) => request('POST', `/bills/${id}/pay`, { data: { channel } })
}

export const paymentApi = {
  list: () => request('GET', '/payments')
}

export const docApi = {
  list: ({ type, status } = {}) => request('GET', '/documents', { params: { type, status } }),
  detail: (id) => request('GET', `/documents/${id}`),
  create: (payload) => request('POST', '/documents', { data: payload }),
  submit: (id) => request('POST', `/documents/${id}/submit`),
  withdraw: (id) => request('POST', `/documents/${id}/withdraw`)
}

export const approvalApi = {
  pending: () => request('GET', '/approvals'),
  decide: (id, action, comment) => request('POST', `/approvals/${id}/decision`, { data: { action, comment } })
}

export const reviewApi = {
  pending: () => request('GET', '/reviews'),
  budgetCheck: (id) => request('GET', `/reviews/${id}/budget-check`),
  decide: (id, action, comment) => request('POST', `/reviews/${id}/decision`, { data: { action, comment } })
}

export const payslipApi = {
  list: (month) => request('GET', '/payslips', { params: { month } })
}

export const payrollApi = {
  items: () => request('GET', '/payroll/items'),
  rate: () => request('GET', '/payroll/rate'),
  saveRate: (payload) => request('PUT', '/payroll/rate', { data: payload }),
  standards: () => request('GET', '/payroll/standards'),
  saveStandard: (payload) => request('POST', '/payroll/standards', { data: payload }),
  grades: () => request('GET', '/payroll/grades'),
  saveGrade: (level, payload) => request('PUT', `/payroll/grades/${level}`, { data: payload }),
  batches: (status) => request('GET', '/payroll/batches', { params: { status } }),
  batch: (id) => request('GET', `/payroll/batches/${id}`),
  createBatch: (payload) => request('POST', '/payroll/batches', { data: payload }),
  calculate: (id) => request('POST', `/payroll/batches/${id}/calculate`),
  submit: (id) => request('POST', `/payroll/batches/${id}/submit`),
  deptConfirm: (id, action, comment) => request('POST', `/payroll/batches/${id}/dept-confirm`, { data: { action, comment } }),
  review: (id, action, comment) => request('POST', `/payroll/batches/${id}/review`, { data: { action, comment } }),
  approveRecord: (id, opinion, attachment) => request('POST', `/payroll/batches/${id}/approve-record`, { data: { opinion, attachment } }),
  pay: (id) => request('POST', `/payroll/batches/${id}/pay`),
  bankFile: (id) => request('GET', `/payroll/batches/${id}/bank-file`),
  archive: (id) => request('POST', `/payroll/batches/${id}/archive`),
  summary: (id) => request('GET', `/payroll/batches/${id}/summary`),
  adjustments: () => request('GET', '/payroll/adjustments'),
  createAdjustment: (payload) => request('POST', '/payroll/adjustments', { data: payload }),
  appeals: () => request('GET', '/payroll/appeals'),
  createAppeal: (payload) => request('POST', '/payroll/appeals', { data: payload }),
  replyAppeal: (id, reply) => request('POST', `/payroll/appeals/${id}/reply`, { data: { reply } })
}

export const ledgerApi = {
  accounts: () => request('GET', '/ledger/accounts'),
  applications: (status) => request('GET', '/ledger/applications', { params: { status } }),
  apply: (payload) => request('POST', '/ledger/applications', { data: payload }),
  prequota: (year, project) => request('GET', '/ledger/prequota', { params: { year, project } }),
  prequotas: (year) => request('GET', '/ledger/prequotas', { params: { year } }),
  savePrequota: (payload) => request('POST', '/ledger/prequotas', { data: payload }),
  reviewApplication: (id, action, opinion, approvedQuota) =>
    request('POST', `/ledger/applications/${id}/review`, { data: { action, opinion, approvedQuota } }),
  recon: () => request('GET', '/ledger/recon'),
  settle: (id, recordNo) => request('POST', `/ledger/recon/${id}/settle`, { data: { recordNo } })
}

export const analyticsApi = {
  budget: (year) => request('GET', '/analytics/budget', { params: { year } })
}

export const unpaidApi = {
  list: ({ keyword, overdueOnly } = {}) => request('GET', '/finance/unpaid-students', {
    params: { keyword, overdueOnly }
  })
}

export const demoApi = {
  summary: () => request('GET', '/admin/demo/summary'),
  students: () => request('GET', '/admin/demo/students'),
  bills: () => request('GET', '/admin/demo/bills'),
  generate: (students, billsPerStudent) => request('POST', '/admin/demo/generate', {
    data: { students, billsPerStudent }
  }),
  updateBill: (id, payload) => request('PUT', `/admin/demo/bills/${id}`, { data: payload }),
  deleteBill: (id) => request('DELETE', `/admin/demo/bills/${id}`),
  deleteStudent: (username) => request('DELETE', `/admin/demo/students/${username}`)
}

export const adminApi = {
  users: () => request('GET', '/admin/users')
}
