import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { ROLE } from '../constants'
import { campusMode, moduleBase } from '../utils/deployment'

const authRoutes = import.meta.env.MODE === 'campus' ? [
  { path: '/select-identity', redirect: '/dashboard' },
  { path: '/login', redirect: '/dashboard' },
  {
    path: '/session-error',
    name: 'session-error',
    component: () => import('../views/SessionErrorView.vue'),
    meta: { public: true, title: '无法进入社团管理' },
  },
] : [
  {
    path: '/select-identity',
    name: 'select-identity',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true, title: '选择身份' },
  },
  {
    path: '/login',
    redirect: '/select-identity',
  },
]

const routes = [
  ...authRoutes,
  {
    path: '/hobbies/onboarding',
    name: 'hobby-onboarding',
    component: () => import('../views/HobbyOnboardingView.vue'),
    meta: {
      title: '选择兴趣',
      roles: [ROLE.STUDENT],
      skipHobbyOnboarding: true,
    },
  },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('../views/DashboardView.vue'),
        meta: {
          title: '工作台',
          group: '概览',
          icon: 'dashboard',
          roles: [ROLE.STUDENT, ROLE.ADMIN],
        },
      },
      {
        path: 'clubs',
        name: 'clubs',
        component: () => import('../views/ClubSquareView.vue'),
        meta: {
          title: '社团广场',
          group: '社团档案',
          icon: 'clubs',
          roles: [ROLE.STUDENT, ROLE.ADMIN],
        },
      },
      {
        path: 'clubs/:clubId/apply',
        name: 'club-join-application',
        component: () => import('../views/ClubJoinApplicationView.vue'),
        meta: {
          title: '申请加入社团',
          group: '社团档案',
          icon: 'clubs',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: 'club/application',
        name: 'club-application',
        component: () => import('../views/ClubApplicationView.vue'),
        meta: {
          title: '社团申请',
          group: '社团档案',
          icon: 'document',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: 'club/manage',
        name: 'club-manage',
        component: () => import('../views/ClubManageView.vue'),
        meta: {
          title: '我的社团',
          group: '社团档案',
          icon: 'settings',
          roles: [ROLE.STUDENT],
          requiresClubResponsibility: true,
        },
      },
      {
        path: 'personal/memberships',
        name: 'memberships',
        component: () => import('../views/MembershipsView.vue'),
        meta: {
          title: '社团关系',
          group: '个人中心',
          icon: 'members',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: 'personal/records',
        name: 'activity-records',
        component: () => import('../views/ActivityRecordsView.vue'),
        meta: {
          title: '活动记录',
          group: '个人中心',
          icon: 'history',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: 'personal/hours',
        name: 'volunteer-hours',
        component: () => import('../views/VolunteerHoursView.vue'),
        meta: {
          title: '志愿工时',
          group: '个人中心',
          icon: 'clock',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: 'personal/interests',
        name: 'hobbies',
        component: () => import('../views/HobbiesView.vue'),
        meta: {
          title: '兴趣标签',
          group: '个人中心',
          icon: 'star',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: 'admin/audits/clubs',
        name: 'audit-clubs',
        component: () => import('../views/AuditClubsView.vue'),
        meta: {
          title: '社团审核',
          group: '审核与考核',
          icon: 'stamp',
          roles: [ROLE.ADMIN],
        },
      },
      {
        path: 'admin/audits/activities',
        name: 'audit-activities',
        component: () => import('../views/AuditActivitiesView.vue'),
        meta: {
          title: '活动审核',
          group: '审核与考核',
          icon: 'check',
          roles: [ROLE.ADMIN],
        },
      },
      {
        path: 'admin/assessments',
        name: 'assessments',
        component: () => import('../views/AssessmentsView.vue'),
        meta: {
          title: '社团考核',
          group: '审核与考核',
          icon: 'chart',
          roles: [ROLE.ADMIN],
        },
      },
      {
        path: 'activities/overview',
        name: 'activity-overview',
        component: () => import('../views/ActivityOverviewView.vue'),
        meta: {
          title: '活动概览',
          group: '活动管理',
          icon: 'overview',
          roles: [ROLE.ADMIN],
        },
      },
      {
        path: 'activities/sports',
        name: 'sports-activities',
        component: () => import('../views/ActivitiesView.vue'),
        props: { activityType: 'sports' },
        meta: {
          title: '文体活动',
          group: '活动管理',
          icon: 'trophy',
          roles: [ROLE.STUDENT],
          requiresClubResponsibility: true,
        },
      },
      {
        path: 'activities/volunteer',
        name: 'volunteer-activities',
        component: () => import('../views/ActivitiesView.vue'),
        props: { activityType: 'volunteer' },
        meta: {
          title: '志愿活动',
          group: '活动管理',
          icon: 'heart',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: 'activities/plaza',
        alias: 'activities/registrations',
        name: 'activity-plaza',
        component: () => import('../views/ActivityRegistrationView.vue'),
        meta: {
          title: '活动广场',
          group: '活动管理',
          icon: 'ticket',
          roles: [ROLE.STUDENT, ROLE.ADMIN],
        },
      },
      {
        path: 'activities/signin',
        name: 'activity-signin',
        component: () => import('../views/ActivitySignInView.vue'),
        meta: {
          title: '活动签到',
          group: '活动管理',
          icon: 'scan',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: 'activities/summary',
        name: 'activity-summary',
        component: () => import('../views/ActivitySummaryView.vue'),
        meta: {
          title: '活动总结',
          group: '活动管理',
          icon: 'edit',
          roles: [ROLE.STUDENT],
        },
      },
      {
        path: ':pathMatch(.*)*',
        name: 'not-found',
        component: () => import('../views/NotFoundView.vue'),
        meta: { roles: [ROLE.STUDENT, ROLE.ADMIN], title: '页面不存在' },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(moduleBase),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (to.meta.public) {
    return !campusMode && auth.isAuthenticated ? '/dashboard' : true
  }
  if (campusMode) {
    try {
      await auth.refresh()
    } catch (error) {
      auth.clear()
      if (error.status === 401) return false
      return {
        name: 'session-error',
        query: { from: to.fullPath, denied: error.status === 403 ? '1' : undefined },
      }
    }
  } else if (!auth.isAuthenticated) {
    return {
      path: '/select-identity',
      query: { redirect: to.fullPath },
    }
  }
  if (
    auth.isAuthenticated
    && auth.isStudent
    && !Array.isArray(auth.user?.hobby_tags)
  ) {
    try {
      await auth.refresh()
    } catch {
      // The page can retry after the backend is available again.
    }
  }
  if (
    Array.isArray(to.meta.roles) &&
    !to.meta.roles.includes(auth.roleCode)
  ) {
    return '/dashboard'
  }
  if (to.meta.requiresClubResponsibility && !auth.hasClubResponsibility) {
    return '/dashboard'
  }
  if (
    auth.isStudent
    && !auth.hasHobbyProfile
    && !to.meta.skipHobbyOnboarding
  ) {
    return {
      path: '/hobbies/onboarding',
      query: { redirect: to.fullPath },
    }
  }
  if (auth.isStudent && auth.hasHobbyProfile && to.name === 'hobby-onboarding') {
    return '/dashboard'
  }
  return true
})

router.afterEach((to) => {
  document.title = `${to.meta.title || '社团管理'} · 社团管理`
})

export default router
