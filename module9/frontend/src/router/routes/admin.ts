import type { RouteRecordRaw } from 'vue-router'
import { ROLE_ADMIN } from '@/constants/roles'
import { SCROLL_MODE } from '@/constants/scroll'

const adminRoutes: RouteRecordRaw[] = [
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, roles: [ROLE_ADMIN], scrollMode: SCROLL_MODE.ADMIN_CONTAINER_SCROLL },
    children: [
      {
        path: '',
        redirect: '/admin/dashboard',
      },
      {
        path: 'dashboard',
        name: 'AdminDashboard',
        component: () => import('@/views/dashboard/AdminDashboard.vue'),
        meta: { title: '管理面板' },
      },
      {
        path: 'notifications',
        name: 'AdminNotifications',
        component: () => import('@/views/notification/NotificationsView.vue'),
        meta: { title: '消息通知' },
      },
      {
        path: 'labs',
        name: 'LabList',
        component: () => import('@/views/lab/LabListView.vue'),
        meta: { title: '实验室管理' },
      },
      {
        path: 'labs/:id',
        name: 'LabDetail',
        component: () => import('@/views/lab/LabDetailView.vue'),
        meta: { title: '实验室详情' },
      },
      {
        path: 'equipment',
        name: 'AdminEquipmentList',
        component: () => import('@/views/equipment/EquipmentListView.vue'),
        meta: { title: '设备管理' },
      },
      {
        path: 'equipment/create',
        name: 'EquipmentCreate',
        component: () => import('@/views/equipment/EquipmentFormView.vue'),
        meta: { title: '新增设备' },
      },
      {
        path: 'equipment/:id',
        name: 'AdminEquipmentDetail',
        component: () => import('@/views/equipment/EquipmentDetailView.vue'),
        meta: { title: '设备详情' },
      },
      {
        path: 'equipment/:id/edit',
        name: 'EquipmentEdit',
        component: () => import('@/views/equipment/EquipmentFormView.vue'),
        meta: { title: '编辑设备' },
      },
      {
        path: 'software',
        name: 'SoftwareList',
        component: () => import('@/views/software/SoftwareListView.vue'),
        meta: { title: '软件管理' },
      },
      {
        path: 'software/:id',
        name: 'SoftwareDetail',
        component: () => import('@/views/software/SoftwareDetailView.vue'),
        meta: { title: '软件详情' },
      },
      {
        path: 'usage',
        name: 'UsageStatus',
        component: () => import('@/views/usage/UsageStatusView.vue'),
        meta: { title: '设备状态' },
      },
      {
        path: 'maintenance',
        redirect: '/admin/maintenance/faults',
      },
      {
        path: 'maintenance/faults',
        name: 'AdminMaintenanceFaults',
        component: () => import('@/views/maintenance/AdminMaintenanceView.vue'),
        meta: { title: '故障报修', section: 'faults' },
      },
      {
        path: 'maintenance/updates',
        name: 'AdminMaintenanceUpdates',
        component: () => import('@/views/maintenance/AdminMaintenanceView.vue'),
        meta: { title: '软硬件更新', section: 'updates' },
      },
      {
        path: 'maintenance/consumables',
        name: 'AdminMaintenanceConsumables',
        component: () => import('@/views/maintenance/AdminMaintenanceView.vue'),
        meta: { title: '耗材管理', section: 'consumables' },
      },
      {
        path: 'maintenance/scraps',
        name: 'AdminMaintenanceScraps',
        component: () => import('@/views/maintenance/AdminMaintenanceView.vue'),
        meta: { title: '报废移交', section: 'scraps' },
      },
      {
        path: 'reviews',
        name: 'ReviewList',
        component: () => import('@/views/review/ReviewListView.vue'),
        meta: { title: '预约审核' },
      },
      {
        path: 'reviews/:id',
        name: 'OrderDetail',
        component: () => import('@/views/review/OrderDetailView.vue'),
        meta: { title: '预约审核详情' },
      },
      {
        path: 'teaching',
        name: 'AdminTeachingManage',
        component: () => import('@/views/teaching/TeachingManageView.vue'),
        meta: { title: '教学排课' },
      },
      {
        path: 'rentals',
        name: 'RentalList',
        component: () => import('@/views/rental/RentalListView.vue'),
        meta: { title: '校外租借' },
      },
      {
        path: 'rentals/create',
        name: 'RentalCreate',
        component: () => import('@/views/rental/RentalFormView.vue'),
        meta: { title: '办理校外租借' },
      },
      {
        path: 'rentals/:id',
        name: 'RentalDetail',
        component: () => import('@/views/rental/RentalDetailView.vue'),
        meta: { title: '租借详情' },
      },
      {
        path: 'rules',
        name: 'RulesManage',
        component: () => import('@/views/rules/RulesManageView.vue'),
        meta: { title: '预约规则' },
      },
      {
        path: 'users',
        name: 'UserList',
        component: () => import('@/views/user/UserListView.vue'),
        meta: { title: '用户管理' },
      },
      {
        path: 'user-reviews',
        name: 'UserReview',
        component: () => import('@/views/user/UserReviewView.vue'),
        meta: { title: '用户审核' },
      },
      {
        path: 'users/:id/credit',
        name: 'CreditManage',
        component: () => import('@/views/user/CreditManageView.vue'),
        meta: { title: '信用管理' },
      },
      {
        path: 'profile',
        name: 'AdminProfile',
        component: () => import('@/views/user/UserProfileView.vue'),
        meta: { title: '个人资料' },
      },
      {
        path: 'settings',
        name: 'AdminSettings',
        component: () => import('@/views/user/SettingsView.vue'),
        meta: { title: '偏好设置' },
      },
    ],
  },
]

export default adminRoutes
