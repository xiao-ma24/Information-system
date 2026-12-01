<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  NButton,
  NDatePicker,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  NModal,
  NResult,
  NSelect,
  NSpin,
  NTag,
  useDialog,
  useMessage,
} from 'naive-ui'
import {
  AddOutline,
  AppsOutline,
  ArrowBackOutline,
  CalendarOutline,
  CreateOutline,
  HardwareChipOutline,
  LayersOutline,
  LocationOutline,
  LockClosedOutline,
  PeopleOutline,
  PersonOutline,
  TimeOutline,
  TrashOutline,
} from '@vicons/ionicons5'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { getEquipmentList } from '@/api/modules/equipment'
import { createLabClosure, deleteLab, getLabCalendar, getLabDetail, updateLab } from '@/api/modules/lab'
import { getSoftwareList } from '@/api/modules/software'
import { getUserList } from '@/api/modules/user'
import type { Equipment } from '@/api/types/equipment'
import type { LabCalendarItem, LabCreateParams } from '@/api/types/lab'
import type { LabSoftware } from '@/api/types/software'
import EquipmentCard from '@/components/equipment/EquipmentCard.vue'
import { useOverlayScrollLock } from '@/composables/useOverlayScrollLock'
import { usePermission } from '@/composables/usePermission'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { DEPARTMENT_OPTIONS, buildLabCode } from '@/constants/department'
import { LAB_STATUS_BADGE, LAB_TYPE_LABELS, LAB_TYPE_OPTIONS } from '@/constants/lab'
import { RESERVATION_SOURCE_LABELS } from '@/constants/reservation'
import { ROLE_ADMIN } from '@/constants/roles'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const message = useMessage()
const dialog = useDialog()
const queryClient = useQueryClient()
const authStore = useAuthStore()
const { hasRole } = usePermission()
const isAdmin = computed(() => hasRole(ROLE_ADMIN))

useScrollAnimation()

const labId = computed(() => {
  const n = Number(route.params.id)
  return Number.isFinite(n) ? n : 0
})

const pathPrefix = computed(() => (route.path.startsWith('/admin') ? '/admin' : ''))

const { data: lab, isLoading: labLoading, isError: labError } = useQuery({
  queryKey: ['labs', 'detail', labId],
  queryFn: () => getLabDetail(labId.value).then((r) => r.data.data),
})

const { data: equipPageData, isLoading: equipLoading } = useQuery({
  queryKey: ['equipment', 'list', { labId }],
  queryFn: () => getEquipmentList({ labId: labId.value, page: 1, size: 20 }).then((r) => r.data.data),
})

const equipmentList = computed<Equipment[]>(() =>
  (equipPageData.value?.records ?? []).filter((e) => e.status !== 'scrapped'),
)
const availableCount = computed(() => equipmentList.value.filter((e) => e.status === 'available').length)
const maintenanceCount = computed(() => equipmentList.value.filter((e) => e.status === 'maintenance').length)
const inUseCount = computed(() => equipmentList.value.filter((e) => e.status === 'in-use').length)
const loading = computed(() => labLoading.value || equipLoading.value)

const canManageClosure = computed(() => isAdmin.value)

const isStudent = computed(() => authStore.user?.role === 'student')
const studentEligible = computed(
  () => !isStudent.value || ((authStore.user?.grade ?? 0) >= 3 && authStore.user?.bookingPermission !== false),
)

const isBookableLab = computed(() => {
  if (isAdmin.value || !lab.value || lab.value.status !== 'open') return false
  const t = lab.value.labType ?? 'shared'
  return authStore.user?.role === 'teacher' ? t === 'shared' || t === 'research' : t === 'shared'
})

const isSameDepartment = computed(() => {
  if (isAdmin.value) return true
  const labDept = lab.value?.department?.trim()
  if (!labDept) return true
  return labDept === authStore.user?.department?.trim()
})

const canBookLab = computed(() => isBookableLab.value && studentEligible.value && isSameDepartment.value)

function formatLocalDate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

const calendarMode = ref<'7d' | '14d' | '30d' | 'date'>('7d')
const calendarDate = ref<string>(formatLocalDate(new Date()))
const calendarLoading = ref(false)
const calendarItems = ref<LabCalendarItem[]>([])

async function loadCalendar() {
  if (!labId.value || typeof getLabCalendar !== 'function') return
  const today = new Date()
  let dateFrom = formatLocalDate(today)
  let dateTo = dateFrom
  if (calendarMode.value === 'date') {
    dateFrom = calendarDate.value || formatLocalDate(today)
    dateTo = dateFrom
  } else {
    const days = calendarMode.value === '14d' ? 13 : calendarMode.value === '30d' ? 29 : 6
    const end = new Date(today)
    end.setDate(today.getDate() + days)
    dateTo = formatLocalDate(end)
  }
  calendarLoading.value = true
  try {
    const res = await getLabCalendar(labId.value, { dateFrom, dateTo })
    calendarItems.value = res?.data?.data ?? []
  } catch {
    calendarItems.value = []
  } finally {
    calendarLoading.value = false
  }
}

watch([calendarMode, calendarDate, labId], () => {
  loadCalendar()
})

onMounted(() => {
  loadCalendar()
})

function getStatusBadge(status: string) {
  return LAB_STATUS_BADGE[status] ?? LAB_STATUS_BADGE.open
}

const deleteMutation = useMutation({
  mutationFn: () => deleteLab(labId.value),
  onSuccess: () => {
    message.success('删除成功')
    queryClient.invalidateQueries({ queryKey: ['labs'] })
    router.push(`${pathPrefix.value}/labs`)
  },
  onError: (err) => message.error(err instanceof Error ? err.message : '删除失败'),
})

function handleDelete() {
  dialog.warning({
    title: '确认删除',
    content: `确定要删除实验室「${lab.value?.name}」吗？已有预约或审计记录的实验室将被系统保护拒绝删除。`,
    positiveText: '确认删除',
    negativeText: '取消',
    onPositiveClick: () => deleteMutation.mutate(),
  })
}

const showModal = ref(false)
const { lock: lockOverlayScroll, unlock: unlockOverlayScroll } = useOverlayScrollLock('lab-detail-modal')
const formData = reactive<LabCreateParams>({
  labCode: '',
  name: '',
  department: '',
  location: '',
  building: '',
  floor: 1,
  roomNumber: '',
  managerId: 0,
  capacity: 30,
  openTime: '08:00',
  closeTime: '22:00',
  description: '',
  softwareFeatures: '',
  labType: 'shared',
  status: 'open',
  softwareIds: [],
  equipmentIds: [],
})

const allSoftwares = ref<LabSoftware[]>([])
const allEquipments = ref<Equipment[]>([])

async function loadAllResources() {
  if (typeof getSoftwareList === 'function') {
    try {
      const res = await getSoftwareList({ page: 1, size: 100 })
      allSoftwares.value = res?.data?.data?.records ?? []
    } catch {
      allSoftwares.value = []
    }
  }
  if (typeof getEquipmentList === 'function') {
    try {
      const res = await getEquipmentList({ page: 1, size: 100 })
      allEquipments.value = res?.data?.data?.records ?? []
    } catch {
      allEquipments.value = []
    }
  }
}

const softwareSelectOptions = computed(() =>
  allSoftwares.value.map((s) => ({
    label: `${s.name}（${s.version}）`,
    value: s.id,
  })),
)

const equipmentSelectOptions = computed(() =>
  allEquipments.value
    .filter((e) => e.status !== 'scrapped' && (!e.labId || e.labId === labId.value))
    .map((e) => ({
      label: e.labId === labId.value
        ? `[本室] [${e.serialNumber}] ${e.name}（${e.model}）`
        : `[待分配池] [${e.serialNumber}] ${e.name}（${e.model}）`,
      value: e.id,
    })),
)

watch(showModal, (visible) => {
  if (visible) {
    lockOverlayScroll()
    loadAllResources()
    return
  }
  unlockOverlayScroll()
})

function openEdit() {
  if (!lab.value) return
  Object.assign(formData, {
    labCode: lab.value.labCode ?? '',
    name: lab.value.name,
    department: lab.value.department ?? '',
    location: lab.value.location ?? '',
    building: lab.value.building,
    floor: lab.value.floor,
    roomNumber: lab.value.roomNumber,
    managerId: lab.value.managerId,
    capacity: lab.value.capacity,
    openTime: lab.value.openTime,
    closeTime: lab.value.closeTime,
    description: lab.value.description ?? '',
    softwareFeatures: lab.value.softwareFeatures ?? '',
    labType: lab.value.labType ?? 'shared',
    status: lab.value.status,
    softwareIds: [...(lab.value.softwareIds ?? [])],
    equipmentIds: [...(lab.value.equipmentIds ?? equipmentList.value.map((e) => e.id))],
  })
  showModal.value = true
}

const { data: userPageData } = useQuery({
  queryKey: ['users', 'list', { page: 1, size: 100 }],
  queryFn: () => getUserList({ page: 1, size: 100 }).then((r) => r.data.data),
  enabled: showModal,
})
const userOptions = computed(() =>
  (userPageData.value?.records ?? []).map((u) => ({ label: u.realName, value: u.id })),
)

const updateMutation = useMutation({
  mutationFn: () => updateLab(labId.value, formData),
  onSuccess: () => {
    message.success('更新成功')
    queryClient.invalidateQueries({ queryKey: ['labs'] })
    queryClient.invalidateQueries({ queryKey: ['equipment'] })
    showModal.value = false
  },
  onError: () => message.error('更新失败'),
})

const showClosureModal = ref(false)
const closureForm = reactive({
  startDate: '',
  startTime: '08:00',
  endDate: '',
  endTime: '18:00',
  reason: '',
})

const closureMutation = useMutation({
  mutationFn: () =>
    createLabClosure(labId.value, {
      startAt: `${closureForm.startDate}T${closureForm.startTime}:00`,
      endAt: `${closureForm.endDate}T${closureForm.endTime}:00`,
      reason: closureForm.reason.trim(),
    }),
  onSuccess: () => {
    message.success('场地封闭时段已登记')
    showClosureModal.value = false
    loadCalendar()
  },
  onError: (err) => message.error(err instanceof Error ? err.message : '封闭时段存在冲突或参数有误'),
})

function submitClosure() {
  if (!closureForm.startDate || !closureForm.endDate || !closureForm.reason.trim()) {
    message.error('请填写完整的封闭起止日期与原因')
    return
  }
  closureMutation.mutate()
}

function handleBook(equipmentId: number) {
  router.push(`/reservation/${equipmentId}`)
}
function handleEquipDetail(id: number) {
  router.push(`${pathPrefix.value}/equipment/${id}`)
}
</script>

<template>
  <div class="space-y-6">
    <div v-if="loading" class="flex items-center justify-center min-h-[60vh]">
      <NSpin size="large" />
    </div>

    <NResult v-else-if="labError" status="error" title="加载失败" description="无法获取实验室详情，请稍后重试" />

    <template v-else-if="lab">
      <div class="flex items-center gap-2 text-sm">
        <button
          class="flex items-center gap-1 text-nb-secondary hover:text-primary transition-colors cursor-pointer"
          @click="router.push(`${pathPrefix}/labs`)"
        >
          <NIcon :size="16"><ArrowBackOutline /></NIcon>
          <span>实验室列表</span>
        </button>
        <span class="text-nb-muted">/</span>
        <span class="text-nb font-medium">{{ lab.name }}</span>
      </div>

      <div class="nb-card overflow-hidden">
        <div class="h-28 lg:h-36 bg-gradient-to-r from-[#0D9488]/15 via-sky-500/10 to-indigo-500/10 relative overflow-hidden border-b border-nb">
          <img
            v-if="lab.image"
            :src="lab.image"
            :alt="lab.name"
            class="absolute inset-0 w-full h-full object-cover opacity-35"
          />
        </div>
        <div class="p-6 lg:p-8">
          <div class="flex items-start justify-between flex-wrap gap-4">
            <div>
              <div class="flex items-center gap-2.5 flex-wrap">
                <h1 class="text-2xl lg:text-3xl font-semibold text-nb tracking-tight">{{ lab.name }}</h1>
                <span
                  v-if="lab.labCode"
                  class="px-2.5 py-0.5 rounded-md bg-surface-alt border border-nb text-xs font-mono font-medium text-nb-secondary"
                >
                  {{ lab.labCode }}
                </span>
                <span
                  v-if="lab.scheduleRoomId"
                  class="px-2 py-0.5 rounded-md bg-sky-50 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300 text-xs font-mono"
                >
                  排课号 {{ lab.scheduleRoomId }}
                </span>
                <span
                  v-if="lab.assetRoomId"
                  class="px-2 py-0.5 rounded-md bg-surface-alt text-nb-muted text-xs font-mono"
                >
                  固资ID {{ lab.assetRoomId }}
                </span>
                <span class="px-2.5 py-0.5 rounded-full text-xs font-medium bg-teal-50 text-primary dark:bg-teal-500/15">
                  {{ LAB_TYPE_LABELS[lab.labType ?? 'shared'] ?? '开放共享' }}
                </span>
                <span
                  v-if="lab.department"
                  class="px-2.5 py-0.5 rounded-full text-xs font-medium bg-indigo-50 text-indigo-600 dark:bg-indigo-500/15 dark:text-indigo-300"
                >
                  {{ lab.department }}
                </span>
                <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 text-xs" :class="getStatusBadge(lab.status).cls">
                  <span class="w-1.5 h-1.5 rounded-full" :class="getStatusBadge(lab.status).dot" />
                  {{ getStatusBadge(lab.status).text }}
                </span>
              </div>
              <p v-if="lab.description" class="mt-2.5 text-sm text-nb-secondary max-w-2xl leading-relaxed">
                {{ lab.description }}
              </p>
            </div>

            <div class="flex items-center gap-2.5 flex-wrap">
              <NButton v-if="canBookLab" type="primary" @click="router.push(`/lab-reservation?labId=${lab.id}`)">
                <template #icon><NIcon><CalendarOutline /></NIcon></template>
                预约此实验室
              </NButton>
              <NButton v-else-if="isBookableLab && !isSameDepartment" secondary disabled>
                仅限 {{ lab.department }} 师生预约
              </NButton>
              <NButton v-else-if="isBookableLab && !studentEligible" secondary disabled>
                仅大三及以上及研究生可申请预约
              </NButton>
              <NButton v-if="canManageClosure" secondary @click="showClosureModal = true">
                <template #icon><NIcon><LockClosedOutline /></NIcon></template>
                场地封闭
              </NButton>
              <NButton v-if="isAdmin" secondary @click="openEdit">
                <template #icon><NIcon><CreateOutline /></NIcon></template>
                编辑
              </NButton>
              <NButton v-if="isAdmin" type="error" ghost @click="handleDelete">
                <template #icon><NIcon><TrashOutline /></NIcon></template>
                删除
              </NButton>
            </div>
          </div>
        </div>
      </div>

      <div class="grid grid-cols-2 lg:grid-cols-3 gap-4">
        <div class="nb-card p-4 flex items-center gap-3.5">
          <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center flex-shrink-0">
            <NIcon :size="19"><LocationOutline /></NIcon>
          </div>
          <div>
            <p class="text-xs text-nb-muted">具体位置</p>
            <p class="text-sm font-semibold text-nb mt-0.5">{{ lab.building }} {{ lab.roomNumber }}</p>
          </div>
        </div>

        <div class="nb-card p-4 flex items-center gap-3.5">
          <div class="w-10 h-10 rounded-xl bg-sky-50 dark:bg-sky-500/15 text-sky-600 flex items-center justify-center flex-shrink-0">
            <NIcon :size="19"><LayersOutline /></NIcon>
          </div>
          <div>
            <p class="text-xs text-nb-muted">所在楼层</p>
            <p class="text-sm font-semibold text-nb mt-0.5 tabular-nums">{{ lab.floor }}F</p>
          </div>
        </div>

        <div class="nb-card p-4 flex items-center gap-3.5">
          <div class="w-10 h-10 rounded-xl bg-indigo-50 dark:bg-indigo-500/15 text-indigo-600 flex items-center justify-center flex-shrink-0">
            <NIcon :size="19"><PersonOutline /></NIcon>
          </div>
          <div>
            <p class="text-xs text-nb-muted">场地负责人</p>
            <p class="text-sm font-semibold text-nb mt-0.5">{{ lab.manager }}</p>
          </div>
        </div>

        <div class="nb-card p-4 flex items-center gap-3.5">
          <div class="w-10 h-10 rounded-xl bg-amber-50 dark:bg-amber-500/15 text-amber-600 flex items-center justify-center flex-shrink-0">
            <NIcon :size="19"><TimeOutline /></NIcon>
          </div>
          <div>
            <p class="text-xs text-nb-muted">开放时段</p>
            <p class="text-sm font-semibold text-nb mt-0.5 tabular-nums">{{ lab.openTime }} - {{ lab.closeTime }}</p>
          </div>
        </div>

        <div class="nb-card p-4 flex items-center gap-3.5">
          <div class="w-10 h-10 rounded-xl bg-emerald-50 dark:bg-emerald-500/15 text-emerald-600 flex items-center justify-center flex-shrink-0">
            <NIcon :size="19"><PeopleOutline /></NIcon>
          </div>
          <div>
            <p class="text-xs text-nb-muted">容纳人数</p>
            <p class="text-sm font-semibold text-nb mt-0.5 tabular-nums">{{ lab.capacity }} 人</p>
          </div>
        </div>

        <div class="nb-card p-4 flex items-center gap-3.5">
          <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center flex-shrink-0">
            <NIcon :size="19"><HardwareChipOutline /></NIcon>
          </div>
          <div>
            <p class="text-xs text-nb-muted">可用 / 总设备</p>
            <p class="text-sm font-semibold text-nb mt-0.5 tabular-nums">{{ availableCount }} / {{ lab.equipmentCount ?? 0 }} 台</p>
          </div>
        </div>
      </div>

      <div class="nb-card p-5 space-y-3.5">
        <div class="flex items-center justify-between gap-3 flex-wrap">
          <div class="flex items-center gap-2">
            <h2 class="text-base font-semibold text-nb">场地排期与占用情况</h2>
            <span class="px-2 py-0.5 rounded-full bg-surface-alt text-nb-secondary text-xs tabular-nums">
              {{ calendarItems.length }} 条占用
            </span>
          </div>
          <div class="flex items-center gap-1.5 flex-wrap">
            <NButton
              size="tiny"
              :type="calendarMode === '7d' ? 'primary' : 'default'"
              :secondary="calendarMode !== '7d'"
              @click="calendarMode = '7d'"
            >
              未来 7 天
            </NButton>
            <NButton
              size="tiny"
              :type="calendarMode === '14d' ? 'primary' : 'default'"
              :secondary="calendarMode !== '14d'"
              @click="calendarMode = '14d'"
            >
              未来 14 天
            </NButton>
            <NButton
              size="tiny"
              :type="calendarMode === '30d' ? 'primary' : 'default'"
              :secondary="calendarMode !== '30d'"
              @click="calendarMode = '30d'"
            >
              未来 30 天
            </NButton>
            <NButton
              size="tiny"
              :type="calendarMode === 'date' ? 'primary' : 'default'"
              :secondary="calendarMode !== 'date'"
              @click="calendarMode = 'date'"
            >
              指定日期
            </NButton>
            <NDatePicker
              v-if="calendarMode === 'date'"
              v-model:formatted-value="calendarDate"
              type="date"
              value-format="yyyy-MM-dd"
              size="small"
              :style="{ width: '145px' }"
            />
          </div>
        </div>

        <NSpin :show="calendarLoading">
          <div v-if="calendarItems.length" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
            <div
              v-for="(item, idx) in calendarItems"
              :key="idx"
              class="rounded-lg border border-nb px-3 py-2 text-xs flex items-center justify-between gap-2 bg-surface-alt/50"
            >
              <span
                class="px-2 py-0.5 rounded font-medium shrink-0"
                :class="item.type === 'closure'
                  ? 'bg-rose-50 text-rose-600 dark:bg-rose-500/15'
                  : item.sourceType === 'teaching'
                    ? 'bg-indigo-50 text-indigo-600 dark:bg-indigo-500/15 dark:text-indigo-300'
                    : item.sourceType === 'external'
                      ? 'bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300'
                      : 'bg-teal-50 text-primary dark:bg-teal-500/15'"
              >
                {{
                  item.type === 'closure'
                    ? '场地封闭'
                    : RESERVATION_SOURCE_LABELS[(item.sourceType ?? 'shared') as keyof typeof RESERVATION_SOURCE_LABELS] ?? '已预约'
                }}
              </span>
              <span class="text-nb-secondary tabular-nums truncate">
                {{ String(item.startAt).replace('T', ' ').slice(5, 16) }} ~ {{ String(item.endAt).replace('T', ' ').slice(11, 16) }}
              </span>
            </div>
          </div>
          <div
            v-else
            class="rounded-lg border border-emerald-500/25 bg-emerald-50/60 dark:bg-emerald-500/10 px-4 py-3 text-xs text-emerald-700 dark:text-emerald-300"
          >
            所选范围内全天空闲，无预约、排课或封闭占用（每日开放时段 {{ lab.openTime }} - {{ lab.closeTime }} 均可选择）。
          </div>
        </NSpin>
      </div>

      <!-- Software Environment & Features Section -->
      <div class="nb-card p-6 space-y-4">
        <div class="flex items-center justify-between gap-3 flex-wrap">
          <div class="flex items-center gap-2.5">
            <div class="w-9 h-9 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center">
              <NIcon :size="19"><AppsOutline /></NIcon>
            </div>
            <h2 class="text-lg font-semibold text-nb">软件环境与特征</h2>
            <span
              v-if="lab.softwareList?.length"
              class="px-2.5 py-0.5 rounded-full bg-surface-alt text-nb-secondary text-xs font-medium tabular-nums"
            >
              已部署 {{ lab.softwareList.length }} 款软件
            </span>
          </div>
          <NButton v-if="isAdmin" text type="primary" @click="router.push('/admin/software')">
            软件资产库 →
          </NButton>
        </div>

        <div v-if="lab.softwareFeatures" class="rounded-xl border border-teal-500/20 bg-teal-50/50 dark:bg-teal-500/10 px-4 py-3 text-sm text-nb leading-relaxed">
          {{ lab.softwareFeatures }}
        </div>

        <div v-if="lab.softwareList?.length" class="grid grid-cols-1 md:grid-cols-2 gap-3.5">
          <div
            v-for="sw in lab.softwareList"
            :key="sw.id"
            class="rounded-xl border border-nb bg-surface p-4 flex flex-col justify-between gap-2 transition-colors"
            :class="isAdmin ? 'hover:border-teal-500/40 cursor-pointer' : ''"
            @click="isAdmin ? router.push(`/admin/software/${sw.id}`) : undefined"
          >
            <div class="flex items-start justify-between gap-2">
              <div>
                <p class="text-sm font-semibold text-nb">{{ sw.name }}</p>
                <p class="text-xs text-nb-muted mt-0.5 tabular-nums">
                  版本 {{ sw.version }} · {{ sw.publisher || sw.category }}
                </p>
              </div>
              <NTag
                :type="sw.status === 'overdue' ? 'error' : sw.status === 'due_soon' ? 'warning' : 'success'"
                size="small"
              >
                {{ sw.status === 'overdue' ? '超期需更新' : sw.status === 'due_soon' ? '临近更新' : '版本正常' }}
              </NTag>
            </div>
            <p v-if="sw.features" class="text-xs text-nb-secondary line-clamp-2 leading-relaxed">
              {{ sw.features }}
            </p>
          </div>
        </div>
        <p v-else-if="!lab.softwareFeatures" class="text-sm text-nb-muted">
          暂未登记本实验室专属软件环境特征
        </p>
      </div>

      <div>
        <div class="flex items-center justify-between mb-4 flex-wrap gap-2">
          <div class="flex items-center gap-2 flex-wrap">
            <h2 class="text-lg font-semibold text-nb">实验室设备</h2>
            <span class="px-2.5 py-0.5 rounded-full bg-surface-alt text-nb-secondary text-xs font-medium tabular-nums">
              共 {{ equipmentList.length }} 台
            </span>
            <span class="px-2.5 py-0.5 rounded-full bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300 text-xs font-medium tabular-nums">
              空闲可用 {{ availableCount }} 台
            </span>
            <span
              v-if="maintenanceCount > 0"
              class="px-2.5 py-0.5 rounded-full bg-rose-50 text-rose-700 dark:bg-rose-500/15 dark:text-rose-300 text-xs font-medium tabular-nums"
            >
              故障维护 {{ maintenanceCount }} 台
            </span>
            <span
              v-if="inUseCount > 0"
              class="px-2.5 py-0.5 rounded-full bg-sky-50 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300 text-xs font-medium tabular-nums"
            >
              使用中 {{ inUseCount }} 台
            </span>
          </div>
          <NButton text type="primary" @click="router.push(`${pathPrefix}/equipment?labId=${labId}`)">
            查看全部 →
          </NButton>
        </div>

        <div v-if="equipmentList.length" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-4">
          <EquipmentCard
            v-for="e in equipmentList"
            :key="e.id"
            :equipment="e"
            :allow-booking="!isAdmin"
            @book="handleBook"
            @detail="handleEquipDetail"
          />
        </div>

        <div v-else class="nb-card p-12 text-center">
          <div class="w-12 h-12 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mx-auto mb-3">
            <NIcon :size="24"><HardwareChipOutline /></NIcon>
          </div>
          <p class="text-nb font-medium mb-1">该实验室暂无设备</p>
          <p class="text-xs text-nb-muted">设备信息将在录入后展示在这里</p>
          <NButton v-if="isAdmin" type="primary" class="mt-4" @click="router.push(`${pathPrefix}/equipment/create`)">
            <template #icon><NIcon><AddOutline /></NIcon></template>
            添加设备
          </NButton>
        </div>
      </div>
    </template>

    <NModal v-model:show="showModal" preset="card" title="编辑实验室" :style="{ width: '640px' }" :mask-closable="false">
      <NForm :model="formData" label-placement="top">
        <div class="grid grid-cols-2 gap-x-4">
          <NFormItem label="名称" path="name">
            <NInput v-model:value="formData.name" placeholder="实验室名称" />
          </NFormItem>
          <NFormItem label="实验室编号" path="labCode">
            <div class="flex gap-2 w-full">
              <NInput v-model:value="formData.labCode" placeholder="如 011-01-01" />
              <NButton secondary @click="formData.labCode = buildLabCode(formData.department, formData.roomNumber)">
                自动生成
              </NButton>
            </div>
          </NFormItem>
          <NFormItem label="场地用途" path="labType">
            <NSelect
              v-model:value="formData.labType"
              :options="LAB_TYPE_OPTIONS as unknown as Array<{ label: string; value: string }>"
            />
          </NFormItem>
          <NFormItem label="归属学院" path="department" class="col-span-2">
            <NSelect
              v-model:value="formData.department"
              :options="DEPARTMENT_OPTIONS"
              filterable
              tag
              clearable
              placeholder="选择或输入归属学院"
            />
          </NFormItem>
          <NFormItem label="楼栋" path="building">
            <NInput v-model:value="formData.building" placeholder="所在楼栋" />
          </NFormItem>
          <NFormItem label="房间号" path="roomNumber">
            <NInput v-model:value="formData.roomNumber" placeholder="房间号" />
          </NFormItem>
          <NFormItem label="楼层" path="floor">
            <NInputNumber v-model:value="formData.floor" :min="1" :max="99" class="w-full" />
          </NFormItem>
          <NFormItem label="容量" path="capacity">
            <NInputNumber v-model:value="formData.capacity" :min="1" :max="500" class="w-full" />
          </NFormItem>
          <NFormItem label="负责人" path="managerId">
            <NSelect v-model:value="formData.managerId" :options="userOptions" placeholder="选择负责人" filterable />
          </NFormItem>
          <NFormItem label="状态" path="status">
            <NSelect
              v-model:value="formData.status"
              :options="[
                { label: '开放中', value: 'open' },
                { label: '维护中', value: 'maintenance' },
                { label: '已关闭', value: 'closed' },
              ]"
            />
          </NFormItem>
          <NFormItem label="开放时间" path="openTime">
            <NInput v-model:value="formData.openTime" placeholder="如 08:00" />
          </NFormItem>
          <NFormItem label="关闭时间" path="closeTime">
            <NInput v-model:value="formData.closeTime" placeholder="如 22:00" />
          </NFormItem>
        </div>
        <NFormItem label="关联实验设备（仅显示本室设备与待分配池设备）">
          <NSelect
            v-model:value="formData.equipmentIds"
            multiple
            filterable
            clearable
            :options="equipmentSelectOptions"
            placeholder="勾选关联至本实验室的设备"
          />
        </NFormItem>
        <NFormItem label="关联预装软件（可多选挂载）">
          <NSelect
            v-model:value="formData.softwareIds"
            multiple
            filterable
            clearable
            :options="softwareSelectOptions"
            placeholder="勾选本实验室已部署的软件"
          />
        </NFormItem>
        <NFormItem label="软件环境特征说明" path="softwareFeatures">
          <NInput v-model:value="formData.softwareFeatures" type="textarea" placeholder="请输入实验室软件特征说明" :rows="2" />
        </NFormItem>
        <NFormItem label="场地简介" path="description">
          <NInput v-model:value="formData.description" type="textarea" placeholder="实验室描述（选填）" :rows="2" />
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex justify-end gap-2.5">
          <NButton @click="showModal = false">取消</NButton>
          <NButton type="primary" :loading="updateMutation.isPending.value" @click="updateMutation.mutate()">
            保存
          </NButton>
        </div>
      </template>
    </NModal>

    <NModal v-model:show="showClosureModal" preset="card" title="登记实验室临时封闭" :style="{ width: '480px' }">
      <div class="space-y-3">
        <p class="text-xs text-nb-secondary">封闭时段不得与现有已生效预约重叠；提交后该窗口内禁止新的预约与签到。</p>
        <div class="grid grid-cols-2 gap-3">
          <div>
            <span class="block text-xs text-nb-secondary mb-1">开始日期 (YYYY-MM-DD)</span>
            <NInput v-model:value="closureForm.startDate" placeholder="2026-12-01" />
          </div>
          <div>
            <span class="block text-xs text-nb-secondary mb-1">开始时间 (HH:mm)</span>
            <NInput v-model:value="closureForm.startTime" placeholder="08:00" />
          </div>
          <div>
            <span class="block text-xs text-nb-secondary mb-1">结束日期 (YYYY-MM-DD)</span>
            <NInput v-model:value="closureForm.endDate" placeholder="2026-12-01" />
          </div>
          <div>
            <span class="block text-xs text-nb-secondary mb-1">结束时间 (HH:mm)</span>
            <NInput v-model:value="closureForm.endTime" placeholder="18:00" />
          </div>
        </div>
        <div>
          <span class="block text-xs text-nb-secondary mb-1">封闭事由</span>
          <NInput v-model:value="closureForm.reason" type="textarea" :rows="2" placeholder="如：消防电路年度检修" />
        </div>
      </div>
      <template #footer>
        <div class="flex justify-end gap-2">
          <NButton @click="showClosureModal = false">取消</NButton>
          <NButton type="primary" :loading="closureMutation.isPending.value" @click="submitClosure">确认封闭</NButton>
        </div>
      </template>
    </NModal>
  </div>
</template>
