import { createRouter, createWebHistory } from 'vue-router'
import { h } from 'vue'
import { getMe } from '@/api/auth'
import { TOKEN_KEY, USER_KEY } from '@/api/request'

/**
 * 路由配置
 *
 * 权限约定：
 *   meta.public      = true  无需登录，如登录页
 *   meta.managerOnly = true  仅管理人员可访问，普通教师会被拦回「我的资产」
 *   未标注的页面（如 /my）      登录后即可访问
 *
 * 两类角色：
 *   管理人员（role_id 1/2/3/5）—— 可使用全部功能，含审核
 *   普通教师（role_id 4）      —— 只能进入「我的资产」，提交申请在对应模块内完成
 */

// ---- 公共 ----
const commonRoutes = [
  {
    path: '/login',
    name: 'Login',
    component: () => h('main', { style: { padding: '24px' } }, [
      h('p', '暂时无法进入固定资产管理。'),
      h('a', { href: '/portal.html' }, '返回统一门户')
    ]),
    meta: { title: '登录', public: true }
  },
  { path: '/', redirect: '/my' },
  {
    path: '/my',
    name: 'MyAssets',
    component: () => import('@/views/MyAssets.vue'),
    meta: { title: '我的资产' }
  },
  {
    path: '/my-apply',
    name: 'MyApply',
    component: () => import('@/views/MyApply.vue'),
    meta: { title: '我的申请' }
  },
  {
    path: '/audit',
    name: 'AuditCenter',
    component: () => import('@/views/AuditCenter.vue'),
    meta: { title: '审核中心', managerOnly: true }
  },
  {
    path: '/person',
    name: 'Person',
    component: () => import('@/views/person/PersonList.vue'),
    meta: { title: '人员信息', managerOnly: true }
  },
  {
    path: '/asset',
    name: 'PersonalAsset',
    component: () => import('@/views/asset/PersonalAsset.vue'),
    meta: { title: '个人资产视图', managerOnly: true }
  },
  {
    path: '/equipment',
    name: 'Equipment',
    component: () => import('@/views/equipment/EquipmentList.vue'),
    meta: { title: '设备资产', managerOnly: true }
  }
]

// ---- 成员 1：办公工位 ----
const jobRoutes = [
  {
    path: '/job',
    name: 'Job',
    component: () => import('@/views/job/JobList.vue'),
    meta: { title: '办公工位', managerOnly: true }
  }
]

// ---- 成员 2：办公用房 ----
const officeRoutes = [
  {
    path: '/office',
    name: 'Office',
    component: () => import('@/views/office/OfficeList.vue'),
    meta: { title: '办公用房', managerOnly: true }
  }
]

// ---- 成员 3：周转住房 ----
const leaseRoutes = [
  {
    path: '/lease',
    component: () => import('@/views/lease/LeaseLayout.vue'),
    redirect: '/lease/dashboard',
    meta: { managerOnly: true },
    children: [
      {
        path: 'dashboard',
        name: 'LeaseDashboard',
        component: () => import('@/views/lease/Dashboard.vue'),
        meta: { title: '周转住房 · 管理工作台', managerOnly: true }
      },
      {
        path: 'spaces',
        name: 'LeaseSpaces',
        component: () => import('@/views/lease/Spaces.vue'),
        meta: { title: '周转住房 · 房源台账', managerOnly: true }
      },
      {
        path: 'pricing',
        name: 'LeasePricing',
        component: () => import('@/views/lease/Pricing.vue'),
        meta: { title: '周转住房 · 房屋计价', managerOnly: true }
      },
      {
        path: 'talent',
        name: 'LeaseTalent',
        component: () => import('@/views/lease/Talent.vue'),
        meta: { title: '周转住房 · 人才资格核验', managerOnly: true }
      },
      {
        path: 'allocation',
        name: 'LeaseAllocation',
        component: () => import('@/views/lease/Allocation.vue'),
        meta: { title: '周转住房 · 住房分配登记', managerOnly: true }
      },
      {
        path: 'leases',
        name: 'LeaseLeases',
        component: () => import('@/views/lease/Leases.vue'),
        meta: { title: '周转住房 · 租约与合同', managerOnly: true }
      },
      {
        path: 'rent',
        name: 'LeaseRent',
        component: () => import('@/views/lease/Rent.vue'),
        meta: { title: '周转住房 · 租金核算与预警', managerOnly: true }
      },
      {
        path: 'bills',
        name: 'LeaseBills',
        component: () => import('@/views/lease/Bills.vue'),
        meta: { title: '周转住房 · 租金账单', managerOnly: true }
      },
      {
        path: 'checkout',
        name: 'LeaseCheckout',
        component: () => import('@/views/lease/Checkout.vue'),
        meta: { title: '周转住房 · 退租办理', managerOnly: true }
      }
    ]
  }
]

// ---- 成员 4：教学场地 ----
const venueRoutes = [
  {
    path: '/venue',
    name: 'Venue',
    component: () => import('@/views/venue/VenueList.vue'),
    meta: { title: '教学场地', managerOnly: true }
  }
]

const routes = [
  ...commonRoutes,
  ...jobRoutes,
  ...officeRoutes,
  ...leaseRoutes,
  ...venueRoutes,
  { path: '/:pathMatch(.*)*', redirect: '/my' }
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes
})

router.beforeEach(async to => {
  if (to.meta.title) {
    document.title = to.meta.title + ' - 固定资产管理系统'
  }

  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  if (to.meta.public) return true
  try {
    const { data: user } = await getMe()
    localStorage.setItem(USER_KEY, JSON.stringify(user))
    return to.meta.managerOnly && !user.isManager ? '/my' : true
  } catch (error) {
    if (error.response?.status === 401) return false
    return '/login'
  }
})

export default router
