import http from './leaseHttp'

// 认证
export const login = (data) => http.post('/auth/login', data)
export const logout = () => http.post('/auth/logout')

// 工作台
export const getOverview = () => http.get('/dashboard/overview')

// 房源
export const getSpaces = (params) => http.get('/spaces', { params })
export const getVacantSpaces = () => http.get('/spaces/vacant')
export const getBuildings = () => http.get('/spaces/buildings')
export const createSpace = (data) => http.post('/spaces', data)
export const updateSpace = (id, data) => http.put(`/spaces/${id}`, data)

// 计价
export const getPrices = (year) => http.get('/prices', { params: { year } })
export const getPriceCalc = (year) => http.get('/prices/calc', { params: { year } })
export const getRegions = () => http.get('/prices/regions')
export const savePrice = (data) => http.post('/prices', data)

// 人才
export const getTalents = (params) => http.get('/talent/applications', { params })
export const getTalentDetail = (empId) => http.get(`/talent/${empId}`)
export const verifyTalent = (empId, data) => http.post(`/talent/${empId}/verify`, data)
export const getTalentPolicies = () => http.get('/talent/policies')

// 教师
export const getEmployeeProfile = (empId) => http.get(`/employees/${empId}/profile`)
export const getEligibleEmployees = () => http.get('/employees/eligible')

// 租约
export const getLeases = (params) => http.get('/leases', { params })
export const getLeaseDetail = (id) => http.get(`/leases/${id}`)
export const allocateLease = (data) => http.post('/leases/allocate', data)
export const checkoutLease = (id, data) => http.post(`/leases/${id}/checkout`, data)

// 账单
export const getBills = (params) => http.get('/bills', { params })
export const getBillSummary = (year) => http.get('/bills/summary', { params: { year } })
export const generateBills = (year) => http.post('/bills/generate', { year })
export const payBill = (id) => http.post(`/bills/${id}/pay`)
export const getTiers = () => http.get('/tiers')

// 轮候
export const getWaitlist = () => http.get('/waitlist')
export const addWaitlist = (data) => http.post('/waitlist', data)
