import type { RouteRecordRaw } from 'vue-router'
import { SCROLL_MODE } from '@/constants/scroll'

const commonRoutes: RouteRecordRaw[] = [
  {
    path: '/login',
    component: () => import('@/layouts/BlankLayout.vue'),
    meta: { guest: true, scrollMode: SCROLL_MODE.WINDOW_SCROLL },
    children: [
      {
        path: '',
        name: 'Login',
        component: () => import('@/views/auth/LoginView.vue'),
        meta: { title: '登录', guest: true },
      },
    ],
  },
  {
    path: '/register',
    component: () => import('@/layouts/BlankLayout.vue'),
    meta: { guest: true, scrollMode: SCROLL_MODE.WINDOW_SCROLL },
    children: [
      {
        path: '',
        name: 'Register',
        component: () => import('@/views/auth/RegisterView.vue'),
        meta: { title: '注册', guest: true },
      },
    ],
  },
  {
    path: '/pending-approval',
    component: () => import('@/layouts/BlankLayout.vue'),
    meta: { guest: true, scrollMode: SCROLL_MODE.WINDOW_SCROLL },
    children: [
      {
        path: '',
        name: 'PendingApproval',
        component: () => import('@/views/auth/PendingApprovalView.vue'),
        meta: { title: '账号审核中', guest: true },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/layouts/BlankLayout.vue'),
    meta: { scrollMode: SCROLL_MODE.WINDOW_SCROLL },
    children: [
      {
        path: '',
        component: () => import('@/views/auth/LoginView.vue'),
        meta: { title: '页面未找到' },
      },
    ],
  },
]

export default commonRoutes
