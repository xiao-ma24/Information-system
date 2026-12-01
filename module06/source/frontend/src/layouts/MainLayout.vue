<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Aim,
  ArrowDown,
  Calendar,
  Clock,
  DataBoard,
  DocumentAdd,
  EditPen,
  Menu,
  OfficeBuilding,
  Refresh,
  Setting,
  Stamp,
  Star,
  SwitchButton,
  Tickets,
  TrendCharts,
  Trophy,
  UserFilled,
} from '@element-plus/icons-vue'
import AppLogo from '../components/AppLogo.vue'
import { api } from '../api'
import { DEMO_ACCOUNTS, ROLE, ROLE_META } from '../constants'
import { campusMode } from '../utils/deployment'
import { useAuthStore } from '../stores/auth'
import { initials } from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mobileOpen = ref(false)
const switchOpen = ref(false)
const switchingId = ref('')
const expandedGroups = ref(new Set())

const iconMap = {
  dashboard: DataBoard,
  clubs: OfficeBuilding,
  document: DocumentAdd,
  settings: Setting,
  members: UserFilled,
  history: Calendar,
  clock: Clock,
  stamp: Stamp,
  check: Aim,
  chart: TrendCharts,
  overview: DataBoard,
  trophy: Trophy,
  heart: Star,
  ticket: Tickets,
  scan: Aim,
  edit: EditPen,
}

const menuGroups = [
  {
    title: '概览',
    items: [
      {
        label: '工作台',
        to: '/dashboard',
        icon: 'dashboard',
        roles: [ROLE.STUDENT, ROLE.ADMIN],
      },
    ],
  },
  {
    title: '社团档案',
    items: [
      {
        label: '社团广场',
        to: '/clubs',
        icon: 'clubs',
        roles: [ROLE.STUDENT, ROLE.ADMIN],
      },
      {
        label: '社团申请',
        to: '/club/application',
        icon: 'document',
        roles: [ROLE.STUDENT],
      },
      {
        label: '我的社团',
        to: '/club/manage',
        icon: 'settings',
        roles: [ROLE.STUDENT],
        requiresClubResponsibility: true,
      },
    ],
  },
  {
    title: '个人中心',
    items: [
      {
        label: '社团关系',
        to: '/personal/memberships',
        icon: 'members',
        roles: [ROLE.STUDENT],
      },
      {
        label: '活动记录',
        to: '/personal/records',
        icon: 'history',
        roles: [ROLE.STUDENT],
      },
      {
        label: '志愿工时',
        to: '/personal/hours',
        icon: 'clock',
        roles: [ROLE.STUDENT],
      },
      {
        label: '兴趣标签',
        to: '/personal/interests',
        icon: 'star',
        roles: [ROLE.STUDENT],
      },
    ],
  },
  {
    title: '审核与考核',
    items: [
      {
        label: '社团审核',
        to: '/admin/audits/clubs',
        icon: 'stamp',
        roles: [ROLE.ADMIN],
      },
      {
        label: '活动审核',
        to: '/admin/audits/activities',
        icon: 'check',
        roles: [ROLE.ADMIN],
      },
      {
        label: '社团考核',
        to: '/admin/assessments',
        icon: 'chart',
        roles: [ROLE.ADMIN],
      },
    ],
  },
  {
    title: '活动管理',
    items: [
      {
        label: '活动概览',
        to: '/activities/overview',
        icon: 'overview',
        roles: [ROLE.ADMIN],
      },
      {
        label: '文体活动',
        to: '/activities/sports',
        icon: 'trophy',
        roles: [ROLE.STUDENT],
        requiresClubResponsibility: true,
      },
      {
        label: '志愿活动',
        to: '/activities/volunteer',
        icon: 'heart',
        roles: [ROLE.STUDENT],
      },
      {
        label: '活动广场',
        to: '/activities/plaza',
        icon: 'ticket',
        roles: [ROLE.STUDENT, ROLE.ADMIN],
      },
      {
        label: '活动签到',
        to: '/activities/signin',
        icon: 'scan',
        roles: [ROLE.STUDENT],
      },
      {
        label: '活动总结',
        to: '/activities/summary',
        icon: 'edit',
        roles: [ROLE.STUDENT],
      },
    ],
  },
]

const visibleGroups = computed(() =>
  menuGroups
    .map((group) => ({
      ...group,
      items: group.items
        .filter(
          (item) =>
            item.roles.includes(auth.roleCode)
            && (!item.requiresClubResponsibility || auth.hasClubResponsibility),
        )
        .map((item) => {
          if (
            auth.roleCode !== ROLE.ADMIN
            && ['/activities/sports', '/activities/volunteer'].includes(item.to)
          ) {
            return { ...item, label: `${item.label}申请` }
          }
          return item
        }),
    }))
    .filter((group) => group.items.length),
)

const currentRole = computed(
  () => ROLE_META[auth.roleCode] || ROLE_META[ROLE.STUDENT],
)

const roleAccounts = computed(() =>
  DEMO_ACCOUNTS.map((account) => ({
    ...account,
    role: ROLE_META[account.role_code],
  })),
)

const allGroupsExpanded = computed(
  () =>
    visibleGroups.value.length > 0 &&
    visibleGroups.value.every((group) => expandedGroups.value.has(group.title)),
)

function toggleGroup(title) {
  const next = new Set(expandedGroups.value)
  if (next.has(title)) next.delete(title)
  else next.add(title)
  expandedGroups.value = next
}

function toggleAllGroups() {
  expandedGroups.value = allGroupsExpanded.value
    ? new Set()
    : new Set(visibleGroups.value.map((group) => group.title))
}

function closeMobileMenu() {
  mobileOpen.value = false
}

function navigate(to) {
  closeMobileMenu()
  if (route.path !== to) router.push(to)
}

async function switchIdentity(account) {
  if (switchingId.value) return
  switchingId.value = account.student_id
  try {
    await auth.selectIdentity({
      student_id: account.student_id,
    })
    switchOpen.value = false
    await router.replace('/dashboard')
    ElMessage.success(`已切换为${account.student_name} · ${ROLE_META[account.role_code].label}`)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    switchingId.value = ''
  }
}

async function resetDemo() {
  try {
    await ElMessageBox.confirm(
      '将清空并重置数据库中的演示业务数据，然后返回身份选择页。是否继续？',
      '重置演示数据',
      {
        confirmButtonText: '确认重置',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
    await api.resetDemo()
    await auth.logout()
    switchOpen.value = false
    router.replace('/select-identity')
    ElMessage.success('演示数据已恢复初始状态')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function logout() {
  try {
    await auth.logout()
    if (campusMode) {
      window.location.assign('/')
    } else {
      await router.replace('/select-identity')
    }
  } catch (error) {
    ElMessage.error(error.message)
  }
}

watch(
  () => [route.meta.group, auth.roleCode],
  ([group]) => {
    if (!group) return
    const next = new Set(expandedGroups.value)
    next.add(group)
    expandedGroups.value = next
  },
  { immediate: true },
)

onMounted(async () => {
  if (campusMode || !auth.isAuthenticated) return
  try {
    const refreshed = await auth.refresh()
    if (refreshed?.role_code === ROLE.STUDENT && !auth.hasHobbyProfile) {
      await router.replace('/hobbies/onboarding')
      return
    }
    if (
      refreshed
      && Array.isArray(route.meta.roles)
      && !route.meta.roles.includes(refreshed.role_code)
    ) {
      await router.replace('/dashboard')
    }
  } catch {
    // Keep the current session if the backend is temporarily unavailable.
  }
})
</script>

<template>
  <div class="app-shell">
    <div
      v-if="mobileOpen"
      class="mobile-scrim"
      @click="closeMobileMenu"
    />

    <aside class="sidebar" :class="{ 'is-open': mobileOpen }">
      <div class="sidebar-top">
        <AppLogo light />
        <button class="mobile-close" aria-label="关闭菜单" @click="closeMobileMenu">
          ×
        </button>
      </div>

      <div class="sidebar-context">
        <span class="context-pulse" />
        <div>
          <small>{{ currentRole.shortLabel }}</small>
          <strong>{{ auth.user?.college_name }}</strong>
        </div>
      </div>

      <nav class="sidebar-nav" aria-label="主导航">
        <button class="nav-collapse-all" @click="toggleAllGroups">
          <span>{{ allGroupsExpanded ? '收起全部模块' : '展开全部模块' }}</span>
          <el-icon :class="{ rotated: allGroupsExpanded }"><ArrowDown /></el-icon>
        </button>
        <section v-for="group in visibleGroups" :key="group.title" class="nav-group">
          <button
            class="nav-group-toggle"
            :class="{
              'has-active': group.title === route.meta.group,
              expanded: expandedGroups.has(group.title),
            }"
            :aria-expanded="expandedGroups.has(group.title)"
            @click="toggleGroup(group.title)"
          >
            <span>{{ group.title }}</span>
            <span class="nav-group-count">{{ group.items.length }}</span>
            <el-icon class="nav-chevron"><ArrowDown /></el-icon>
          </button>
          <div
            v-show="expandedGroups.has(group.title)"
            class="nav-group-items"
          >
            <button
              v-for="item in group.items"
              :key="item.to"
              class="nav-item"
              :class="{ active: route.path === item.to }"
              @click="navigate(item.to)"
            >
              <el-icon><component :is="iconMap[item.icon]" /></el-icon>
              <span>{{ item.label }}</span>
              <i v-if="route.path === item.to" />
            </button>
          </div>
        </section>
      </nav>

      <div class="sidebar-footer">
        <component
          :is="campusMode ? 'div' : 'button'"
          class="identity-card"
          @click="!campusMode && (switchOpen = true)"
        >
          <span class="avatar avatar-light">{{ initials(auth.user?.student_name) }}</span>
          <span class="identity-copy">
            <strong>{{ auth.user?.student_name }}</strong>
            <small>{{ currentRole.label }}</small>
          </span>
          <el-icon v-if="!campusMode"><SwitchButton /></el-icon>
        </component>
      </div>
    </aside>

    <div class="app-main">
      <header class="topbar">
        <div class="topbar-left">
          <button class="mobile-menu-button" aria-label="打开菜单" @click="mobileOpen = true">
            <el-icon><Menu /></el-icon>
          </button>
          <div class="breadcrumb">
            <span>{{ route.meta.group || '社团管理' }}</span>
            <i>/</i>
            <strong>{{ route.meta.title }}</strong>
          </div>
        </div>

        <div class="topbar-right">
          <template v-if="campusMode">
            <el-button tag="a" href="/portal.html" plain>返回门户</el-button>
            <el-button :icon="SwitchButton" plain @click="logout">退出登录</el-button>
          </template>
          <button v-else class="role-switch-button" @click="switchOpen = true">
            <span class="role-label">{{ currentRole.label }}</span>
            <span class="avatar">{{ initials(auth.user?.student_name) }}</span>
            <el-icon><ArrowDown /></el-icon>
          </button>
        </div>
      </header>

      <main class="content-area">
        <router-view v-slot="{ Component }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>

    <el-dialog
      v-if="!campusMode"
      v-model="switchOpen"
      class="identity-dialog"
      width="620px"
      title="切换演示身份"
      align-center
    >
      <p class="dialog-intro">
        四个学生账号和团委管理员共享同一套演示业务数据。大二、大三和大四学生各负责一个社团，学生负责社团时会自动出现社团与活动管理入口。
      </p>
      <div class="account-list">
        <button
          v-for="account in roleAccounts"
          :key="account.student_id"
          class="account-option"
          :class="{ current: auth.user?.student_id === account.student_id }"
          :disabled="Boolean(switchingId)"
          @click="switchIdentity(account)"
        >
          <span class="account-avatar" :class="`tone-${account.role.tone}`">
            {{ initials(account.student_name) }}
          </span>
          <span class="account-copy">
            <span>
              <strong>{{ account.student_name }}</strong>
              <em>{{ account.role.label }}</em>
            </span>
            <small>{{ account.college_name }} · {{ account.student_id }}</small>
            <p>{{ account.description }}</p>
          </span>
          <el-icon v-if="auth.user?.student_id === account.student_id"><Star /></el-icon>
          <span v-else class="account-arrow">→</span>
        </button>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button :icon="Refresh" plain @click="resetDemo">重置演示数据</el-button>
          <el-button :icon="SwitchButton" plain @click="logout">退出登录</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>
