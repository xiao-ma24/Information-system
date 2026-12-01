<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useQuery } from '@tanstack/vue-query'
import { NButton, NIcon, NResult, NSpin, NTag } from 'naive-ui'
import {
  AddOutline,
  AlertCircleOutline,
  BookOutline,
  BriefcaseOutline,
  BuildOutline,
  CalendarOutline,
  CheckmarkDoneOutline,
  ChevronForwardOutline,
  FlaskOutline,
  HardwareChipOutline,
  PeopleOutline,
  PulseOutline,
  SettingsOutline,
} from '@vicons/ionicons5'
import { getDashboardStatistics } from '@/api/modules/dashboard'
import { getReservationList } from '@/api/modules/reservation'
import { getPendingReviews } from '@/api/modules/review'
import type { EquipmentStatus } from '@/api/types/equipment'
import type { ReservationStatus } from '@/api/types/reservation'
import { useAuthStore } from '@/stores/auth'
import { formatDate, getRelativeTime } from '@/utils/date'

const router = useRouter()
const authStore = useAuthStore()

const currentTime = ref(new Date())
let clockTimer: ReturnType<typeof setInterval> | null = null

onMounted(() => {
  clockTimer = setInterval(() => {
    currentTime.value = new Date()
  }, 1000)
})

onUnmounted(() => {
  if (clockTimer) {
    clearInterval(clockTimer)
    clockTimer = null
  }
})

const greeting = computed(() => {
  const hour = currentTime.value.getHours()
  if (hour < 12) return '早上好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const displayDate = computed(() => {
  const d = currentTime.value
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  const month = d.getMonth() + 1
  const day = d.getDate()
  return `${month}月${day}日 ${weekdays[d.getDay()]}`
})

const displayDay = computed(() => String(currentTime.value.getDate()))

const displayMonth = computed(() => {
  const months = ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月']
  return months[currentTime.value.getMonth()]
})

const todayStr = computed(() => formatDate(currentTime.value, 'YYYY-MM-DD'))

const { data: statsResponse, isLoading: statsLoading, isError: statsError } = useQuery({
  queryKey: ['dashboard', 'admin', 'statistics'],
  queryFn: () => getDashboardStatistics(),
})

const { data: reviewResponse, isLoading: reviewLoading, isError: reviewError } = useQuery({
  queryKey: ['dashboard', 'admin', 'pendingReviews'],
  queryFn: () => getPendingReviews({ page: 1, size: 5 }),
})

const { data: reservationResponse, isLoading: reservationLoading, isError: reservationError } = useQuery({
  queryKey: ['dashboard', 'admin', 'todayReservations', todayStr],
  queryFn: () => getReservationList({ dateFrom: todayStr.value, dateTo: todayStr.value, page: 1, size: 20 }),
})

const stats = computed(() => statsResponse.value?.data?.data)
const pendingReviewCount = computed(() => stats.value?.pendingReviews ?? 0)
const totalEquipment = computed(() => stats.value?.totalEquipment ?? 0)
const todayReservationCount = computed(() => stats.value?.todayReservations ?? 0)
const totalUsers = computed(() => stats.value?.totalUsers ?? 0)

const reviewRecords = computed(() => reviewResponse.value?.data?.data?.records ?? [])
const todayReservationRecords = computed(() => reservationResponse.value?.data?.data?.records ?? [])

const isLoading = computed(() => statsLoading.value || reviewLoading.value || reservationLoading.value)
const hasError = computed(() => statsError.value || reviewError.value || reservationError.value)

const equipmentStatusCounts = computed(() => {
  const apiStatus = stats.value?.equipmentByStatus ?? {}
  return {
    available: apiStatus['available'] ?? 0,
    'in-use': apiStatus['in-use'] ?? 0,
    maintenance: apiStatus['maintenance'] ?? 0,
    scrapped: apiStatus['scrapped'] ?? 0,
  } as Record<EquipmentStatus, number>
})

const statusLabels: Record<EquipmentStatus, string> = {
  available: '可用',
  'in-use': '使用中',
  maintenance: '维修中',
  scrapped: '已报废',
}

const statusColors: Record<EquipmentStatus, string> = {
  available: '#10B981',
  'in-use': '#0D9488',
  maintenance: '#F59E0B',
  scrapped: '#94A3B8',
}

const donutStyle = computed(() => {
  const total = totalEquipment.value || 1
  const available = equipmentStatusCounts.value.available
  const inUse = equipmentStatusCounts.value['in-use']
  const maintenance = equipmentStatusCounts.value.maintenance

  const pAvailable = (available / total) * 100
  const pInUse = (inUse / total) * 100
  const pMaintenance = (maintenance / total) * 100

  const s1 = pAvailable
  const s2 = s1 + pInUse
  const s3 = s2 + pMaintenance

  return {
    background: `conic-gradient(
      ${statusColors.available} 0% ${s1}%,
      ${statusColors['in-use']} ${s1}% ${s2}%,
      ${statusColors.maintenance} ${s2}% ${s3}%,
      ${statusColors.scrapped} ${s3}% 100%
    )`,
  }
})

const recentActivity = computed(() => {
  return [...reviewRecords.value]
    .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
    .slice(0, 5)
})

const statusTagType = (status: ReservationStatus): 'warning' | 'success' | 'error' | 'default' | 'info' => {
  const map: Record<ReservationStatus, 'warning' | 'success' | 'error' | 'default' | 'info'> = {
    pending: 'warning',
    approved: 'success',
    rejected: 'error',
    cancelled: 'default',
    completed: 'info',
    'in-use': 'success',
  }
  return map[status] ?? 'default'
}

const statusLabel = (status: ReservationStatus): string => {
  const map: Record<ReservationStatus, string> = {
    pending: '待审核',
    approved: '已通过',
    rejected: '已拒绝',
    cancelled: '已取消',
    completed: '已完成',
    'in-use': '使用中',
  }
  return map[status] ?? status
}

const quickActions = [
  { label: '预约审核', desc: '审批预约与改期申请', icon: CheckmarkDoneOutline, route: '/admin/reviews' },
  { label: '添加设备', desc: '录入新仪器与配置', icon: AddOutline, route: '/admin/equipment/create' },
  { label: '实验室管理', desc: '场地开放与封闭管控', icon: FlaskOutline, route: '/admin/labs' },
  { label: '教学排课', desc: '课程与批量实验排课', icon: BookOutline, route: '/admin/teaching' },
  { label: '校外租借', desc: '合同费用与交接归还', icon: BriefcaseOutline, route: '/admin/rentals' },
  { label: '日常运维', desc: '报修、报废与耗材台账', icon: BuildOutline, route: '/admin/maintenance' },
  { label: '预约规则', desc: '时长、信用与提前期', icon: SettingsOutline, route: '/admin/rules' },
  { label: '设备状态', desc: '实时设备运行看板', icon: PulseOutline, route: '/admin/usage' },
  { label: '用户管理', desc: '账号、年级与预约许可', icon: PeopleOutline, route: '/admin/users' },
]

function getUserInitial(name: string): string {
  return name ? name.charAt(0) : '?'
}
</script>

<template>
  <div class="space-y-6">
    <div v-if="isLoading" class="flex items-center justify-center min-h-[60vh]">
      <NSpin size="large" />
    </div>

    <NResult v-else-if="hasError" status="error" title="数据加载失败" description="请检查网络连接后刷新页面" />

    <template v-else>
      <!-- Welcome Header -->
      <div class="nb-card p-6 flex items-center justify-between gap-4">
        <h1 class="text-2xl font-semibold text-nb tracking-tight">
          {{ greeting }}，{{ authStore.user?.realName ?? '管理员' }}
        </h1>
        <div class="hidden sm:flex items-center gap-3">
          <span class="text-sm text-nb-secondary">{{ displayDate }}</span>
          <div class="w-12 h-12 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex flex-col items-center justify-center border border-teal-200/70 dark:border-teal-500/30">
            <span class="text-[10px] font-medium leading-none">{{ displayMonth }}</span>
            <span class="text-base font-bold leading-tight tabular-nums">{{ displayDay }}</span>
          </div>
        </div>
      </div>

      <!-- KPI Row -->
      <div class="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div class="nb-card p-5">
          <div class="flex items-start justify-between">
            <div>
              <p class="text-xs font-medium text-nb-secondary">待审核预约</p>
              <p class="text-3xl font-semibold text-nb mt-1.5 tabular-nums">{{ pendingReviewCount }}</p>
            </div>
            <div class="w-10 h-10 rounded-xl bg-amber-50 text-amber-600 dark:bg-amber-500/15 dark:text-amber-300 flex items-center justify-center">
              <NIcon :component="CheckmarkDoneOutline" :size="20" />
            </div>
          </div>
        </div>

        <div class="nb-card p-5">
          <div class="flex items-start justify-between">
            <div>
              <p class="text-xs font-medium text-nb-secondary">设备总数</p>
              <p class="text-3xl font-semibold text-nb mt-1.5 tabular-nums">{{ totalEquipment }}</p>
            </div>
            <div class="w-10 h-10 rounded-xl bg-teal-50 text-primary dark:bg-teal-500/15 flex items-center justify-center">
              <NIcon :component="HardwareChipOutline" :size="20" />
            </div>
          </div>
        </div>

        <div class="nb-card p-5">
          <div class="flex items-start justify-between">
            <div>
              <p class="text-xs font-medium text-nb-secondary">今日预约</p>
              <p class="text-3xl font-semibold text-nb mt-1.5 tabular-nums">{{ todayReservationCount }}</p>
            </div>
            <div class="w-10 h-10 rounded-xl bg-sky-50 text-sky-600 dark:bg-sky-500/15 dark:text-sky-300 flex items-center justify-center">
              <NIcon :component="CalendarOutline" :size="20" />
            </div>
          </div>
        </div>

        <div class="nb-card p-5">
          <div class="flex items-start justify-between">
            <div>
              <p class="text-xs font-medium text-nb-secondary">注册用户</p>
              <p class="text-3xl font-semibold text-nb mt-1.5 tabular-nums">{{ totalUsers }}</p>
            </div>
            <div class="w-10 h-10 rounded-xl bg-indigo-50 text-indigo-600 dark:bg-indigo-500/15 dark:text-indigo-300 flex items-center justify-center">
              <NIcon :component="PeopleOutline" :size="20" />
            </div>
          </div>
        </div>
      </div>

      <!-- Pending Review Banner -->
      <div
        v-if="pendingReviewCount > 0"
        class="rounded-xl border border-amber-200 dark:border-amber-500/30 bg-amber-50/70 dark:bg-amber-500/10 p-4 md:px-6 flex items-center justify-between gap-4"
      >
        <div class="flex items-center gap-3.5">
          <div class="w-9 h-9 rounded-lg bg-amber-100 dark:bg-amber-500/20 text-amber-600 dark:text-amber-300 flex items-center justify-center shrink-0">
            <NIcon :component="AlertCircleOutline" :size="20" />
          </div>
          <div>
            <p class="font-medium text-sm text-nb">{{ pendingReviewCount }} 条预约申请等待审核</p>
            <p class="text-xs text-nb-secondary mt-0.5">请及时核验场地冲突与申请人资格</p>
          </div>
        </div>
        <NButton type="primary" size="small" @click="router.push('/admin/reviews')">
          立即处理
          <template #icon>
            <NIcon :component="ChevronForwardOutline" />
          </template>
        </NButton>
      </div>

      <!-- Two-Column Charts & Schedule -->
      <div class="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <div class="nb-card p-6">
          <h2 class="text-base font-semibold text-nb mb-6">设备状态分布</h2>

          <div class="flex justify-center mb-6">
            <div class="relative w-44 h-44">
              <div class="w-full h-full rounded-full animate-ring-draw" :style="donutStyle" />
              <div class="absolute inset-0 flex items-center justify-center">
                <div class="w-28 h-28 rounded-full bg-surface border border-nb flex flex-col items-center justify-center shadow-xs">
                  <span class="text-2xl font-semibold text-nb tabular-nums">{{ totalEquipment }}</span>
                  <span class="text-xs text-nb-muted">总设备</span>
                </div>
              </div>
            </div>
          </div>

          <div class="grid grid-cols-2 gap-2.5">
            <div
              v-for="status in (['available', 'in-use', 'maintenance', 'scrapped'] as EquipmentStatus[])"
              :key="status"
              class="flex items-center gap-2 px-3 py-2 rounded-lg border border-nb bg-surface-alt/50"
            >
              <span class="w-2.5 h-2.5 rounded-full flex-shrink-0" :style="{ backgroundColor: statusColors[status] }" />
              <span class="text-xs text-nb-secondary">{{ statusLabels[status] }}</span>
              <span class="text-xs font-semibold text-nb ml-auto tabular-nums">{{ equipmentStatusCounts[status] }}</span>
            </div>
          </div>
        </div>

        <div class="nb-card p-6">
          <h2 class="text-base font-semibold text-nb mb-5">今日日程</h2>

          <div v-if="todayReservationRecords.length === 0" class="flex flex-col items-center justify-center py-12 text-nb-muted">
            <NIcon :component="CalendarOutline" :size="40" class="mb-2 opacity-50" />
            <p class="text-sm">今日暂无预约安排</p>
          </div>

          <div v-else class="space-y-3 max-h-80 overflow-y-auto pr-1">
            <div
              v-for="reservation in todayReservationRecords"
              :key="reservation.id"
              class="rounded-xl border border-nb p-3.5 bg-surface-alt/40"
            >
              <div class="flex items-center justify-between gap-2">
                <p class="text-sm font-medium text-nb">
                  {{ reservation.equipmentName || reservation.courseName || reservation.labName }}
                </p>
                <NTag :type="statusTagType(reservation.status)" size="small" :bordered="false">
                  {{ statusLabel(reservation.status) }}
                </NTag>
              </div>
              <div class="flex items-center gap-3 mt-1.5 text-xs text-nb-secondary flex-wrap tabular-nums">
                <span>{{ reservation.startTime }} - {{ reservation.endTime }}</span>
                <span>· {{ reservation.labName }}</span>
                <span>· {{ reservation.userName }}</span>
                <span v-if="reservation.participants">· {{ reservation.participants }}人</span>
              </div>
              <p v-if="reservation.purpose" class="text-xs text-nb-muted mt-1 truncate">
                用途：{{ reservation.purpose }}
              </p>
            </div>
          </div>
        </div>
      </div>

      <!-- Recent Activity -->
      <div class="nb-card p-6">
        <h2 class="text-base font-semibold text-nb mb-4">近期动态</h2>

        <div v-if="recentActivity.length === 0" class="text-center py-8 text-nb-muted text-sm">
          暂无最近动态
        </div>

        <div v-else class="divide-y divide-nb">
          <div
            v-for="item in recentActivity"
            :key="item.id"
            class="flex items-center gap-3.5 py-3"
          >
            <div class="w-9 h-9 rounded-full bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center flex-shrink-0">
              <span class="text-xs font-semibold">{{ getUserInitial(item.userName) }}</span>
            </div>
            <div class="flex-1 min-w-0">
              <p class="text-sm text-nb truncate">
                <span class="font-medium">{{ item.userName }}</span>
                <span class="text-nb-secondary"> 申请预约 </span>
                <span class="font-medium text-nb">{{ item.equipmentName || item.labName }}</span>
              </p>
              <p class="text-xs text-nb-muted mt-0.5 tabular-nums">{{ item.date }} {{ item.startTime }}-{{ item.endTime }}</p>
            </div>
            <NTag :type="statusTagType(item.status)" size="small" :bordered="false">
              {{ statusLabel(item.status) }}
            </NTag>
            <span class="text-xs text-nb-muted flex-shrink-0 w-16 text-right hidden sm:block">{{ getRelativeTime(item.createdAt) }}</span>
          </div>
        </div>
      </div>

      <!-- Quick Actions Grid -->
      <div>
        <h2 class="text-base font-semibold text-nb mb-3.5">快捷操作</h2>
        <div class="grid grid-cols-2 md:grid-cols-3 gap-4">
          <div
            v-for="action in quickActions"
            :key="action.label"
            class="nb-card p-4 cursor-pointer flex items-start gap-3.5 group"
            @click="router.push(action.route)"
          >
            <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary group-hover:bg-[#0D9488] group-hover:text-white transition-colors flex items-center justify-center shrink-0">
              <NIcon :component="action.icon" :size="20" />
            </div>
            <div class="min-w-0">
              <p class="font-medium text-sm text-nb">{{ action.label }}</p>
              <p class="text-xs text-nb-muted mt-0.5 truncate">{{ action.desc }}</p>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>
