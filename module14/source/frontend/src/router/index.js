import { createRouter, createWebHistory } from 'vue-router'
import { authApi } from '../api'
import { campusMode, moduleBase } from '../utils/deployment'
import { clearUser, session, setUser } from '../utils/session'
import { INTERNAL_ROLES, REQUISITION_ROLES, SCHEDULE_ROLES } from '../utils/dict'

export { REQUISITION_ROLES, SCHEDULE_ROLES }

/** 收费缴费：财务室人员 + 系统管理员 */
export const canUseCharge = (u) =>
  u?.role === '系统管理员' || (INTERNAL_ROLES.includes(u?.role) && (u.department || '').includes('财务室'))

/** 宿舍管理（台账 / 审批 / 调换 / 记录）：宿管岗 + 系统管理员 */
export const canUseDorm = (u) => {
  if (!u) return false
  if (u.role === '系统管理员') return true
  return INTERNAL_ROLES.includes(u.role) && (u.department || '').includes('物业服务中心') && /负责人|宿管/.test(u.position || '')
}

/** 住宿服务（申请住宿 / 退宿）：只面向学生 */
export const canUseMyDorm = (u) => !!u && u.role === '学生'

/** 投诉建议：学生、老师与办公室（其他人没有这个功能） */
export const canUseComplaint = (u) => !!u && (u.role === '学生' || u.role === '教职工' || u.role === '后勤员工' || ((u.department || '').includes('办公室') && u.role !== '系统管理员'))

/** 校内停车：只面向老师（系统角色「教职工」） */
export const canUseTeacherParking = (u) => !!u && u.role === '教职工'

/** 车辆管理：办公室可查看全校车辆出入/缴费并维护包年车辆 */
export const canUseParkingAdmin = (u) => !!u && u.role === '部门管理员' && (u.department || '').includes('车辆管理中心')

/**
 * 侧边菜单。
 *   roles —— 角色白名单
 *   check —— 更细的判定（部门 / 岗位），与 roles 同时生效
 * 布局组件和路由守卫共用这一份定义，不会两处不一致。
 */
export const MENU = [
  { path: '/', title: '首页概览', icon: 'Odometer', roles: null },
  { path: '/repair', title: '报修管理', icon: 'Tools', roles: null },
  { path: '/my-dorm', title: '住宿服务', icon: 'OfficeBuilding', roles: null, check: canUseMyDorm },
  { path: '/parking', title: '校内停车', icon: 'Van', roles: null, check: canUseTeacherParking },
  { path: '/parking-admin', title: '车辆管理', icon: 'Van', roles: null, check: canUseParkingAdmin },
  { path: '/requisition', title: '物资申领', icon: 'DocumentAdd', roles: REQUISITION_ROLES },
  { path: '/schedule', title: '人员排班', icon: 'Calendar', roles: SCHEDULE_ROLES },
  { path: '/dorm', title: '宿舍管理', icon: 'House', roles: null, check: canUseDorm },
  { path: '/notices', title: '公告通知', icon: 'Bell', roles: null },
  { path: '/complaints', title: '投诉建议', icon: 'ChatDotSquare', roles: null, check: canUseComplaint },
  { path: '/charge', title: '收费缴费', icon: 'Money', roles: null, check: canUseCharge },
  { path: '/my-bills', title: '我的账单', icon: 'Tickets', roles: null },
  { path: '/commute', title: '通勤班车', icon: 'Van', roles: null },
  { path: '/profile', title: '个人中心', icon: 'User', roles: null }
]

export function menuFor(user) {
  const role = user?.role
  return MENU.filter((m) => {
    if (m.roles && !m.roles.includes(role)) return false
    if (m.check && !m.check(user)) return false
    return true
  })
}

const authRoutes = campusMode ? [
  { path: '/login', redirect: '/' },
  {
    path: '/session-unavailable',
    name: 'sessionUnavailable',
    component: () => import('../views/SessionUnavailable.vue'),
    meta: { public: true, title: '暂时无法连接' }
  }
] : [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/Login.vue'),
    meta: { public: true }
  }
]

const routes = [
  ...authRoutes,
  {
    path: '/',
    component: () => import('../layout/AppLayout.vue'),
    children: [
      {
        path: '',
        name: 'overview',
        component: () => import('../views/Overview.vue'),
        meta: { title: '首页概览' }
      },
      {
        path: 'repair',
        name: 'repair',
        component: () => import('../views/RepairOrders.vue'),
        meta: { title: '报修管理' }
      },
      {
        path: 'my-dorm',
        name: 'myDorm',
        component: () => import('../views/MyDorm.vue'),
        meta: { title: '住宿服务', check: canUseMyDorm }
      },
      {
        path: 'parking',
        name: 'teacherParking',
        component: () => import('../views/TeacherParking.vue'),
        meta: { title: '校内停车', check: canUseTeacherParking }
      },
      {
        path: 'parking-admin',
        name: 'parkingAdmin',
        component: () => import('../views/ParkingAdmin.vue'),
        meta: { title: '车辆管理', check: canUseParkingAdmin }
      },
      {
        path: 'requisition',
        name: 'requisition',
        component: () => import('../views/Requisitions.vue'),
        meta: { title: '物资申领', roles: REQUISITION_ROLES }
      },
      {
        path: 'schedule',
        name: 'schedule',
        component: () => import('../views/Schedules.vue'),
        meta: { title: '人员排班', roles: SCHEDULE_ROLES }
      },
      {
        path: 'dorm',
        name: 'dorm',
        component: () => import('../views/Dorm.vue'),
        meta: { title: '宿舍管理', check: canUseDorm }
      },
      {
        path: 'notices',
        name: 'notices',
        component: () => import('../views/Notices.vue'),
        meta: { title: '公告通知' }
      },
      {
        path: 'complaints',
        name: 'complaints',
        component: () => import('../views/Complaints.vue'),
        meta: { title: '投诉建议', check: canUseComplaint }
      },
      {
        path: 'charge',
        name: 'charge',
        component: () => import('../views/Charge.vue'),
        meta: { title: '收费缴费', check: canUseCharge }
      },
      {
        path: 'charge-summary',
        name: 'chargeSummary',
        component: () => import('../views/ChargeSummary.vue'),
        meta: { title: '应收汇总', check: canUseCharge }
      },
      {
        path: 'my-bills',
        name: 'myBills',
        component: () => import('../views/MyBills.vue'),
        meta: { title: '我的账单' }
      },
      {
        path: 'commute',
        name: 'commute',
        component: () => import('../views/CommuteSchedule.vue'),
        meta: { title: '通勤班车' }
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('../views/Profile.vue'),
        meta: { title: '个人中心' }
      }
    ]
  },
  {
    path: '/403',
    name: 'forbidden',
    component: () => import('../views/Forbidden.vue'),
    meta: { public: campusMode, title: '无权访问' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'notFound',
    component: () => import('../views/NotFound.vue'),
    meta: { public: true }
  }
]

const router = createRouter({
  history: createWebHistory(moduleBase),
  routes
})

router.beforeEach(async (to) => {
  if (to.meta.public) return true

  if (campusMode) {
    try {
      setUser(await authApi.me())
    } catch (error) {
      clearUser()
      if (error.status === 401) return false
      const name = error.status === 403 ? 'forbidden' : 'sessionUnavailable'
      return { name, query: { from: to.fullPath } }
    }
  } else if (!session.user) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  // 角色白名单不满足
  if (to.meta.roles && !to.meta.roles.includes(session.user.role)) {
    return { path: '/403', query: { from: to.fullPath } }
  }

  // 部门 / 岗位判定不满足
  if (to.meta.check && !to.meta.check(session.user)) {
    return { path: '/403', query: { from: to.fullPath } }
  }

  return true
})

router.afterEach((to) => {
  const title = to.meta?.title
  document.title = title ? `${title} · 后勤管理系统` : '后勤管理系统'
})

export default router
