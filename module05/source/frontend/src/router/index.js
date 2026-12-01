import { createRouter, createWebHashHistory } from 'vue-router'
import { auth } from '../store/auth'
import { authConfig } from '../api/http'

const routes = [
  ...(import.meta.env.MODE === 'campus' ? [
    { path: '/unavailable', component: () => import('../views/SessionUnavailable.vue'), meta: { public: true } }
  ] : [
    { path: '/login', component: () => import('../views/Login.vue'), meta: { public: true, title: '登录' } },
    { path: '/sso', component: () => import('../views/SsoEntry.vue'), meta: { public: true, title: '正在进入财务系统' } }
  ]),
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    children: [
      { path: '', redirect: '/dashboard' },
      { path: 'dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '我的工作台' } },
      { path: 'analytics', component: () => import('../views/Analytics.vue'), meta: { title: '预算动态', perm: 'ledger.read' } },
      { path: 'unpaid', component: () => import('../views/UnpaidStudents.vue'), meta: { title: '未缴费名单', perm: 'pay.manage' } },
      ...(import.meta.env.MODE === 'campus' ? [] : [
        { path: 'demo-data', component: () => import('../views/DemoData.vue'), meta: { title: '测试数据', perm: 'pay.manage' } }
      ]),
      { path: 'bills', component: () => import('../views/MyBills.vue'), meta: { title: '我的缴费', perm: 'bill.pay' } },
      { path: 'requests', component: () => import('../views/MyRequests.vue'), meta: { title: '我的单据', perm: 'doc.read' } },
      { path: 'payslips', component: () => import('../views/MyPayslips.vue'), meta: { title: '我的工资条', perm: 'payslip.read' } },
      { path: 'payroll', component: () => import('../views/Payroll.vue'), meta: { title: '工资核算', perm: 'payroll.read.all' } },
      { path: 'payroll/rules', component: () => import('../views/PayrollRules.vue'), meta: { title: '工资规则', perm: 'payroll.rule' } },
      { path: 'payroll/confirm', component: () => import('../views/PayrollConfirm.vue'), meta: { title: '工资确认', perm: 'payroll.confirm' } },
      { path: 'payroll/payment', component: () => import('../views/PayrollPayment.vue'), meta: { title: '工资发放', perm: 'payroll.pay' } },
      { path: 'approvals', component: () => import('../views/Approvals.vue'), meta: { title: '待我签批', perm: 'approve.dept' } },
      { path: 'review', component: () => import('../views/FinanceReview.vue'), meta: { title: '报销审核', perm: 'review.finance' } },
      { path: 'payments', component: () => import('../views/Payments.vue'), meta: { title: '到账与缴费管理', perm: 'pay.manage' } },
      { path: 'accounts', component: () => import('../views/Accounts.vue'), meta: { title: '预算账号台账', perm: 'ledger.read' } },
      { path: 'budget/apply', component: () => import('../views/BudgetApply.vue'), meta: { title: '预算建账申请', perm: 'ledger.apply' } },
      { path: 'budget/review', component: () => import('../views/BudgetReview.vue'), meta: { title: '预算账号审核', perm: 'ledger.review' } },
      { path: 'users', component: () => import('../views/Users.vue'), meta: { title: '用户与权限', perm: 'admin.user' } }
    ]
  },
  { path: '/403', component: () => import('../views/Forbidden.vue'), meta: { public: true, title: '无权限' } },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  // hash 模式：打包后可直接放在任意静态目录，无需服务端做路由回退
  history: createWebHashHistory(authConfig.campus ? import.meta.env.BASE_URL : undefined),
  routes
})

function toInternalLogin(to) {
  return { path: '/login', query: { redirect: to.fullPath } }
}

router.beforeEach(async (to) => {
  if (to.meta.public) {
    // 已登录时不再停在登录页
    if (to.path === '/login' && auth.isLogin) return '/dashboard'
    return true
  }

  // 统一登录模式：没有本地令牌，先向本组后端核验 Session Cookie
  if (!auth.isLogin && auth.cookieMode) {
    try {
      await auth.restore()
    } catch (e) {
      if (authConfig.campus) {
        if (e.status === 401) return false
        return { path: '/unavailable', query: e.status === 403 ? { access: 'denied' } : {} }
      }
      if (!authConfig.loginUrl.startsWith('#')) {
        window.location.assign(authConfig.loginUrl)
        return false
      }
      return toInternalLogin(to)
    }
  }

  if (!auth.isLogin) {
    return toInternalLogin(to)
  }

  if (!auth.user) {
    try {
      await auth.restore()
    } catch (e) {
      if (!authConfig.loginUrl.startsWith('#')) {
        window.location.assign(authConfig.loginUrl)
        return false
      }
      return toInternalLogin(to)
    }
  }

  const perm = to.meta.perm
  if (perm && !auth.can(perm)) {
    return { path: '/403', query: { from: to.fullPath, perm } }
  }
  return true
})

export default router
