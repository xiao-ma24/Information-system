<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useQuery, useQueryClient } from '@tanstack/vue-query'
import { NButton, NIcon, NResult, NSpin, NTag, useMessage } from 'naive-ui'
import {
  AlertCircleOutline,
  ArrowBackOutline,
  BusinessOutline,
  CalendarOutline,
  ChatbubbleOutline,
  ChatbubblesOutline,
  CheckmarkCircleOutline,
  CheckmarkOutline,
  CloseOutline,
  CloudUploadOutline,
  DocumentTextOutline,
  HardwareChipOutline,
  LocationOutline,
  PeopleOutline,
  PersonOutline,
  RefreshOutline,
  RepeatOutline,
  ShieldCheckmarkOutline,
  TimeOutline,
} from '@vicons/ionicons5'
import { getEquipmentList } from '@/api/modules/equipment'
import { getLabCalendar, getLabDetail } from '@/api/modules/lab'
import {
  getRescheduleList,
  getReservation,
  reviewReschedule,
  submitReschedule,
  withdrawReschedule,
} from '@/api/modules/reservation'
import { getOrderByReservation, submitReview } from '@/api/modules/review'
import { orderKeys, reservationKeys, reviewKeys } from '@/api/query-keys'
import type { Equipment } from '@/api/types/equipment'
import type { Lab, LabCalendarItem } from '@/api/types/lab'
import type { RescheduleRequest, ReservationStatus } from '@/api/types/reservation'
import type { ReviewAction } from '@/api/types/review'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { LAB_TYPE_LABELS } from '@/constants/lab'
import { RESERVATION_SOURCE_LABELS, RESERVATION_STATUS_LABELS } from '@/constants/reservation'
import {
  ORDER_DETAIL_TEXT,
  REVIEW_LIST_TEXT,
  REVIEW_ORDER_STEP_LABELS,
  REVIEW_ORDER_STEP_STATUS,
  REVIEW_STATUS_TAG_TYPES,
  type ReviewOrderStepStatus,
} from '@/constants/review'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime, getRelativeTime } from '@/utils/date'

const route = useRoute()
const router = useRouter()
const message = useMessage()
const queryClient = useQueryClient()
const authStore = useAuthStore()

const reservationId = computed(() => {
  const n = Number(route.params.id)
  return Number.isFinite(n) ? n : 0
})

const {
  data: reservation,
  isLoading: reservationLoading,
  isError: reservationError,
} = useQuery({
  queryKey: ['reservations', 'detail', reservationId],
  queryFn: () => getReservation(reservationId.value).then((r) => r.data.data),
  enabled: computed(() => reservationId.value > 0),
})

const {
  data: order,
  isLoading: orderLoading,
} = useQuery({
  queryKey: ['order', reservationId],
  queryFn: () => getOrderByReservation(reservationId.value).then((r) => r.data.data),
  enabled: computed(() => reservationId.value > 0),
  retry: 1,
})

const isLoading = computed(() => reservationLoading.value || orderLoading.value)
const hasError = computed(() => reservationError.value || reservationId.value <= 0)

// Applied lab detail, day schedule conflict check & lab equipment health check
const labDetail = ref<Lab | null>(null)
const dayCalendarRaw = ref<LabCalendarItem[]>([])
const labEquipments = ref<Equipment[]>([])

async function loadLabVerificationContext() {
  const r = reservation.value
  if (!r?.labId) {
    labDetail.value = null
    dayCalendarRaw.value = []
    labEquipments.value = []
    return
  }
  if (typeof getLabDetail === 'function') {
    try {
      const res = await getLabDetail(r.labId)
      labDetail.value = res?.data?.data ?? null
    } catch {
      labDetail.value = null
    }
  }
  if (r.date && typeof getLabCalendar === 'function') {
    try {
      const calRes = await getLabCalendar(r.labId, { dateFrom: r.date, dateTo: r.date })
      dayCalendarRaw.value = calRes?.data?.data ?? []
    } catch {
      dayCalendarRaw.value = []
    }
  }
  if (typeof getEquipmentList === 'function') {
    try {
      const eqRes = await getEquipmentList({ labId: r.labId, page: 1, size: 50 })
      labEquipments.value = eqRes?.data?.data?.records ?? []
    } catch {
      labEquipments.value = []
    }
  }
}

watch(
  () => [reservation.value?.labId, reservation.value?.date],
  () => {
    loadLabVerificationContext()
  },
  { immediate: true },
)

function extractTimePart(dtStr: string): string {
  const s = String(dtStr).replace(' ', 'T')
  const idx = s.indexOf('T')
  return idx >= 0 ? s.slice(idx + 1, idx + 6) : s.slice(0, 5)
}

const otherDaySchedules = computed(() => {
  const r = reservation.value
  if (!r) return []
  let removedSelf = false
  return dayCalendarRaw.value.filter((item) => {
    const st = extractTimePart(item.startAt)
    const et = extractTimePart(item.endAt)
    if (
      !removedSelf &&
      item.type === 'reservation' &&
      st === r.startTime &&
      et === r.endTime &&
      (!item.sourceType || !r.sourceType || item.sourceType === r.sourceType)
    ) {
      removedSelf = true
      return false
    }
    return true
  })
})

const conflictingSchedules = computed(() => {
  const r = reservation.value
  if (!r) return []
  return otherDaySchedules.value.filter((item) => {
    const st = extractTimePart(item.startAt)
    const et = extractTimePart(item.endAt)
    return st < r.endTime && et > r.startTime
  })
})

const availableEquipCount = computed(() =>
  labEquipments.value.filter((e) => e.status === 'available').length,
)
const faultOrMaintEquipCount = computed(() =>
  labEquipments.value.filter((e) => e.status === 'maintenance' || e.status === 'scrapped').length,
)

const EQUIP_STATUS_TEXT: Record<string, string> = {
  available: '正常可用',
  'in-use': '使用中',
  maintenance: '维修/故障',
  scrapped: '已报废',
}

// Admin review state (approve / reject after inspecting details)
const reviewAction = ref<ReviewAction>('approve')
const reviewComment = ref('')
const submittingReview = ref(false)

const canAdminReview = computed(() => {
  return authStore.isAdmin && reservation.value?.status === 'pending'
})

async function handleReviewSubmit() {
  const r = reservation.value
  if (!r || typeof submitReview !== 'function') return
  if (reviewAction.value === 'reject' && !reviewComment.value.trim()) {
    message.warning?.('拒绝申请时请简要填写审核意见')
    return
  }
  submittingReview.value = true
  try {
    await submitReview({
      reservationId: r.id,
      action: reviewAction.value,
      comment: reviewComment.value.trim() || undefined,
    })
    message.success(
      reviewAction.value === 'approve'
        ? REVIEW_LIST_TEXT.message.approved
        : REVIEW_LIST_TEXT.message.rejected,
    )
    reviewComment.value = ''
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: [...reviewKeys.root] }),
      queryClient.invalidateQueries({ queryKey: [...reservationKeys.root] }),
      queryClient.invalidateQueries({ queryKey: [...orderKeys.root] }),
      queryClient.invalidateQueries({ queryKey: ['reservations', 'detail', reservationId] }),
      queryClient.invalidateQueries({ queryKey: ['order', reservationId] }),
    ])
  } catch (err) {
    message.error(err instanceof Error ? err.message : REVIEW_LIST_TEXT.message.operationFailed)
  } finally {
    submittingReview.value = false
  }
}

function goBackToList() {
  if (route.path?.startsWith('/admin')) {
    router.push('/admin/reviews')
    return
  }
  router.back()
}

// Reschedule state
const reschedules = ref<RescheduleRequest[]>([])
const showRescheduleForm = ref(false)
const submittingReschedule = ref(false)
const rescheduleModel = reactive({
  date: '',
  startTime: '09:00',
  endTime: '11:00',
  reason: '',
})

async function loadReschedules() {
  if (!reservationId.value || typeof getRescheduleList !== 'function') return
  try {
    const res = await getRescheduleList({ reservationId: reservationId.value, page: 1, size: 10 })
    reschedules.value = res?.data?.data?.records ?? []
  } catch {
    reschedules.value = []
  }
}

onMounted(() => {
  loadReschedules()
})

const pendingReschedule = computed(() => reschedules.value.find((r) => r.status === 'pending') ?? null)

const canRequestReschedule = computed(() => {
  const r = reservation.value
  if (!r || r.status !== 'approved' || pendingReschedule.value) return false
  return authStore.isAdmin || authStore.user?.id === r.userId
})

function openReschedule() {
  const r = reservation.value
  if (!r) return
  rescheduleModel.date = r.date
  rescheduleModel.startTime = r.startTime
  rescheduleModel.endTime = r.endTime
  rescheduleModel.reason = ''
  showRescheduleForm.value = true
}

async function handleRescheduleSubmit() {
  const r = reservation.value
  if (!r || !r.labId) return
  if (!rescheduleModel.date || !rescheduleModel.startTime || !rescheduleModel.endTime || !rescheduleModel.reason.trim()) {
    message.error?.('请完整填写改期日期、时段与原因')
    return
  }
  submittingReschedule.value = true
  try {
    await submitReschedule(r.id, {
      labId: r.labId,
      equipmentId: r.equipmentId ?? undefined,
      date: rescheduleModel.date,
      startTime: rescheduleModel.startTime,
      endTime: rescheduleModel.endTime,
      reason: rescheduleModel.reason.trim(),
    })
    message.success('改期申请已提交，等待管理员审批')
    showRescheduleForm.value = false
    await loadReschedules()
  } catch (err) {
    message.error?.(err instanceof Error ? err.message : '提交改期失败')
  } finally {
    submittingReschedule.value = false
  }
}

async function handleWithdrawReschedule(id: number) {
  try {
    await withdrawReschedule(id)
    message.success('改期申请已撤回')
    await loadReschedules()
    queryClient.invalidateQueries({ queryKey: ['reservations'] })
  } catch (err) {
    message.error?.(err instanceof Error ? err.message : '撤回失败')
  }
}

async function handleAdminRescheduleReview(id: number, action: 'approve' | 'reject') {
  if (typeof reviewReschedule !== 'function') return
  try {
    await reviewReschedule(id, {
      action,
      comment: action === 'approve' ? '同意改期申请' : '目标时段冲突，请重新选择',
    })
    message.success(action === 'approve' ? '改期申请已通过' : '改期申请已驳回')
    await loadReschedules()
    queryClient.invalidateQueries({ queryKey: [...reviewKeys.root] })
    queryClient.invalidateQueries({ queryKey: [...reservationKeys.root] })
    queryClient.invalidateQueries({ queryKey: ['reservations', 'detail', reservationId] })
    queryClient.invalidateQueries({ queryKey: ['order', reservationId] })
  } catch (err) {
    message.error?.(err instanceof Error ? err.message : '处理改期失败')
  }
}

const effectiveStatus = computed<ReservationStatus | undefined>(() => {
  const r = reservation.value
  if (!r) return undefined
  const status = r.status
  if (status !== 'approved' && status !== 'in-use') return status

  const now = new Date()
  const startDt = new Date(`${r.date}T${r.startTime}:00`)
  const endDt = new Date(`${r.date}T${r.endTime}:00`)

  if (now >= endDt) return 'completed'
  if (now >= startDt) return 'in-use'
  return status
})

function isReviewOrderStepStatus(status: ReservationStatus): status is ReviewOrderStepStatus {
  return (REVIEW_ORDER_STEP_STATUS as readonly string[]).includes(status)
}

const orderSteps = computed(() => {
  const status = effectiveStatus.value
  const currentIdx =
    status && isReviewOrderStepStatus(status)
      ? REVIEW_ORDER_STEP_STATUS.indexOf(status)
      : -1

  return REVIEW_ORDER_STEP_STATUS.map((stepStatus, index) => {
    if (status === 'rejected') {
      return {
        label: REVIEW_ORDER_STEP_LABELS[stepStatus],
        done: index === 0,
        active: index === 1,
        failed: index === 1,
      }
    }
    if (status === 'cancelled') {
      return {
        label: REVIEW_ORDER_STEP_LABELS[stepStatus],
        done: index === 0,
        active: false,
        failed: false,
      }
    }
    return {
      label: REVIEW_ORDER_STEP_LABELS[stepStatus],
      done: currentIdx >= index,
      active: currentIdx === index,
      failed: false,
    }
  })
})

const statusBarColor = computed(() => {
  const colorMap: Record<string, string> = {
    pending: 'bg-amber-400',
    approved: 'bg-emerald-500',
    rejected: 'bg-rose-500',
    cancelled: 'bg-slate-300',
    completed: 'bg-sky-500',
    'in-use': 'bg-[#0D9488]',
  }
  return colorMap[effectiveStatus.value ?? ''] ?? 'bg-slate-300'
})

interface InfoItem {
  icon: typeof PersonOutline
  label: string
  value: string
  span2?: boolean
}

const infoItems = computed<InfoItem[]>(() => {
  const r = reservation.value
  if (!r) return []

  const items: InfoItem[] = [
    { icon: BusinessOutline, label: '被申请实验室', value: r.labName || labDetail.value?.name || '未指定实验室' },
    {
      icon: PersonOutline,
      label: ORDER_DETAIL_TEXT.descriptions.applicant,
      value: r.applicantNo ? `${r.userName}（${r.applicantNo}）` : r.userName,
    },
  ]

  if (r.equipmentName) {
    items.push({ icon: HardwareChipOutline, label: '关联实验设备', value: r.equipmentName })
  }

  items.push(
    { icon: CalendarOutline, label: ORDER_DETAIL_TEXT.descriptions.reservationDate, value: r.date },
    { icon: TimeOutline, label: ORDER_DETAIL_TEXT.descriptions.reservationPeriod, value: `${r.startTime} - ${r.endTime}` },
    { icon: PeopleOutline, label: ORDER_DETAIL_TEXT.descriptions.participants, value: `${r.participants}${ORDER_DETAIL_TEXT.descriptions.participantsSuffix}` },
  )

  if (r.advisor) {
    items.push({ icon: PersonOutline, label: '指导教师 / 责任人', value: r.advisor })
  }
  if (r.courseName) {
    items.push({ icon: DocumentTextOutline, label: '教学课程', value: `${r.courseName}${r.weekNo ? `（第${r.weekNo}周）` : ''}` })
  }

  items.push({ icon: DocumentTextOutline, label: ORDER_DETAIL_TEXT.descriptions.usagePurpose, value: r.purpose, span2: true })

  if (r.equipmentRequirement) {
    items.push({ icon: DocumentTextOutline, label: '设备与环境需求', value: r.equipmentRequirement, span2: true })
  }
  if (r.remark) {
    items.push({ icon: ChatbubbleOutline, label: ORDER_DETAIL_TEXT.descriptions.remark, value: r.remark, span2: true })
  }
  if (r.reviewerName) {
    items.push({ icon: ShieldCheckmarkOutline, label: ORDER_DETAIL_TEXT.descriptions.reviewer, value: r.reviewerName })
  }
  if (r.reviewComment) {
    items.push({ icon: ChatbubblesOutline, label: ORDER_DETAIL_TEXT.descriptions.reviewComment, value: r.reviewComment, span2: true })
  }

  items.push(
    { icon: CloudUploadOutline, label: ORDER_DETAIL_TEXT.descriptions.submitTime, value: formatDateTime(r.createdAt) },
    { icon: RefreshOutline, label: ORDER_DETAIL_TEXT.descriptions.updateTime, value: formatDateTime(r.updatedAt) },
  )

  return items
})

const { init: initScrollAnimation } = useScrollAnimation()

watch(
  [reservation, order],
  () => {
    nextTick(() => initScrollAnimation())
  },
  { flush: 'post' },
)
</script>

<template>
  <div class="max-w-4xl mx-auto space-y-5">
    <button
      class="inline-flex items-center gap-1.5 text-sm font-medium text-nb-secondary hover:text-primary border border-nb rounded-lg bg-surface px-3.5 py-1.5 transition-colors cursor-pointer"
      @click="goBackToList"
    >
      <NIcon :size="16"><ArrowBackOutline /></NIcon>
      {{ ORDER_DETAIL_TEXT.back }}
    </button>

    <div v-if="isLoading" class="flex items-center justify-center py-28">
      <NSpin :size="32" />
    </div>

    <NResult
      v-else-if="hasError"
      status="error"
      :title="ORDER_DETAIL_TEXT.result.loadFailedTitle"
      :description="ORDER_DETAIL_TEXT.result.loadFailedDescription"
    />

    <template v-else-if="reservation">
      <!-- Hero Status Card (Directly highlights applied Laboratory) -->
      <div class="nb-card overflow-hidden">
        <div :class="['h-1.5', statusBarColor]" />
        <div class="p-6 md:p-8">
          <div class="flex items-start justify-between gap-4 flex-wrap">
            <div class="space-y-1.5">
              <p class="text-xs font-medium text-primary flex items-center gap-1.5">
                <NIcon :size="15"><BusinessOutline /></NIcon>
                <span>被申请的实验室</span>
              </p>
              <div class="flex items-center gap-2.5 flex-wrap">
                <h1 class="text-2xl font-semibold text-nb tracking-tight">
                  {{ reservation.labName || labDetail?.name || '未指定实验室' }}
                </h1>
                <NTag
                  v-if="reservation.sourceType && RESERVATION_SOURCE_LABELS[reservation.sourceType]"
                  size="small"
                  :bordered="false"
                >
                  {{ RESERVATION_SOURCE_LABELS[reservation.sourceType] }}
                </NTag>
                <NTag
                  v-if="labDetail?.labType && LAB_TYPE_LABELS[labDetail.labType]"
                  size="small"
                  type="info"
                  :bordered="false"
                >
                  {{ LAB_TYPE_LABELS[labDetail.labType] }}
                </NTag>
              </div>
              <p v-if="reservation.equipmentName || reservation.courseName" class="text-sm text-nb-secondary">
                <template v-if="reservation.equipmentName">关联设备：{{ reservation.equipmentName }}</template>
                <template v-if="reservation.equipmentName && reservation.courseName"> · </template>
                <template v-if="reservation.courseName">课程：{{ reservation.courseName }}</template>
              </p>
              <p v-if="labDetail" class="text-xs text-nb-muted flex items-center gap-3 flex-wrap pt-0.5 tabular-nums">
                <span class="inline-flex items-center gap-1">
                  <NIcon :size="14"><LocationOutline /></NIcon>
                  {{ labDetail.location || `${labDetail.building || ''} ${labDetail.roomNumber || ''}` }}
                </span>
                <span>容纳上限：{{ labDetail.capacity }} 人</span>
                <span>开放时段：{{ labDetail.openTime }} - {{ labDetail.closeTime }}</span>
              </p>
            </div>

            <div class="flex items-center gap-2">
              <NTag :type="REVIEW_STATUS_TAG_TYPES[reservation.status]">
                {{ RESERVATION_STATUS_LABELS[reservation.status] }}
              </NTag>
              <NButton v-if="canRequestReschedule" size="small" type="primary" secondary @click="openReschedule">
                <template #icon><NIcon><RepeatOutline /></NIcon></template>
                申请改期
              </NButton>
            </div>
          </div>

          <div class="mt-4 inline-flex items-center gap-2.5 bg-surface-alt/70 border border-nb rounded-full px-3.5 py-1.5">
            <div class="w-6 h-6 rounded-full bg-[#0D9488] flex items-center justify-center text-white text-xs font-medium flex-shrink-0">
              {{ reservation.userName?.charAt(0) ?? 'U' }}
            </div>
            <span class="text-xs font-medium text-nb">申请人：{{ reservation.userName }}</span>
            <span class="text-xs text-nb-muted">{{ getRelativeTime(reservation.createdAt) }}</span>
          </div>

          <!-- Pending Reschedule Banner -->
          <div
            v-if="pendingReschedule"
            class="mt-4 rounded-xl border border-amber-200 dark:border-amber-500/30 bg-amber-50/70 dark:bg-amber-500/10 p-3.5 flex items-center justify-between gap-3 flex-wrap"
          >
            <div class="text-xs text-nb">
              <span class="font-semibold text-amber-700 dark:text-amber-300">待审批改期申请：</span>
              目标时段 <span class="tabular-nums font-medium">{{ pendingReschedule.date }} {{ pendingReschedule.startTime }}-{{ pendingReschedule.endTime }}</span>
              （原因：{{ pendingReschedule.reason }}）
            </div>
            <div class="flex items-center gap-2">
              <template v-if="authStore.isAdmin">
                <NButton size="tiny" type="primary" @click="handleAdminRescheduleReview(pendingReschedule.id, 'approve')">
                  通过改期
                </NButton>
                <NButton size="tiny" type="error" ghost @click="handleAdminRescheduleReview(pendingReschedule.id, 'reject')">
                  驳回改期
                </NButton>
              </template>
              <NButton
                v-if="authStore.user?.id === pendingReschedule.applicantId"
                size="tiny"
                type="error"
                ghost
                @click="handleWithdrawReschedule(pendingReschedule.id)"
              >
                撤回改期
              </NButton>
            </div>
          </div>

          <!-- Inline Reschedule Form -->
          <div v-if="showRescheduleForm" class="mt-4 rounded-xl border border-nb bg-surface-alt/60 p-4 space-y-3">
            <p class="text-xs font-semibold text-nb">填写改期申请（提交后由管理员审批生效）</p>
            <div class="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <div>
                <span class="block text-xs text-nb-secondary mb-1">新日期 (YYYY-MM-DD)</span>
                <input v-model="rescheduleModel.date" type="date" class="nb-input w-full bg-surface px-3 py-1.5 text-sm text-nb" />
              </div>
              <div>
                <span class="block text-xs text-nb-secondary mb-1">开始时间</span>
                <input v-model="rescheduleModel.startTime" type="time" class="nb-input w-full bg-surface px-3 py-1.5 text-sm text-nb" />
              </div>
              <div>
                <span class="block text-xs text-nb-secondary mb-1">结束时间</span>
                <input v-model="rescheduleModel.endTime" type="time" class="nb-input w-full bg-surface px-3 py-1.5 text-sm text-nb" />
              </div>
            </div>
            <input
              v-model="rescheduleModel.reason"
              placeholder="请填写改期原因（必填）"
              class="nb-input w-full bg-surface px-3 py-2 text-sm text-nb"
            />
            <div class="flex justify-end gap-2">
              <NButton size="small" @click="showRescheduleForm = false">取消</NButton>
              <NButton size="small" type="primary" :loading="submittingReschedule" @click="handleRescheduleSubmit">
                确认提交改期
              </NButton>
            </div>
          </div>
        </div>
      </div>

      <!-- Progress Stepper -->
      <div class="nb-card p-6">
        <div class="flex items-center justify-between">
          <template v-for="(step, idx) in orderSteps" :key="step.label">
            <div class="flex flex-col items-center gap-2">
              <div
                :class="[
                  'w-9 h-9 rounded-full flex items-center justify-center text-xs font-semibold transition-colors',
                  step.failed
                    ? 'bg-rose-500 text-white'
                    : step.active
                      ? 'bg-[#0D9488] text-white ring-4 ring-teal-500/15'
                      : step.done
                        ? 'bg-teal-100 text-[#0D9488] dark:bg-teal-500/20 dark:text-[#2DD4BF]'
                        : 'bg-surface-alt text-nb-muted border border-nb',
                ]"
              >
                <NIcon v-if="step.failed" :size="16"><CloseOutline /></NIcon>
                <NIcon v-else-if="step.done && !step.active" :size="16"><CheckmarkOutline /></NIcon>
                <span v-else>{{ idx + 1 }}</span>
              </div>
              <span
                :class="[
                  'text-xs font-medium',
                  step.failed ? 'text-rose-600' : step.done ? 'text-nb' : 'text-nb-muted',
                ]"
              >
                {{ step.label }}
              </span>
            </div>
            <div
              v-if="idx < orderSteps.length - 1"
              :class="[
                'flex-1 h-0.5 mx-3 mb-5 rounded-full transition-colors',
                orderSteps[idx].failed
                  ? 'bg-rose-300'
                  : orderSteps[idx + 1]?.done
                    ? 'bg-[#0D9488]'
                    : 'bg-zinc-200 dark:bg-zinc-800',
              ]"
            />
          </template>
        </div>
      </div>

      <!-- Details Info Grid -->
      <div class="nb-card overflow-hidden">
        <div class="px-6 py-4 border-b border-nb bg-surface-alt/40">
          <h2 class="text-base font-semibold text-nb">
            {{ ORDER_DETAIL_TEXT.cards.reservationDetail }}
          </h2>
        </div>
        <div class="p-6">
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div
              v-for="item in infoItems"
              :key="item.label"
              :class="[
                'rounded-xl border border-nb bg-surface p-4',
                item.span2 ? 'sm:col-span-2' : '',
              ]"
            >
              <div class="flex items-start gap-3">
                <div class="w-8 h-8 rounded-lg bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center flex-shrink-0 mt-0.5">
                  <NIcon :size="16"><component :is="item.icon" /></NIcon>
                </div>
                <div class="min-w-0 flex-1">
                  <p class="text-xs text-nb-muted mb-0.5">{{ item.label }}</p>
                  <p class="text-sm font-medium text-nb break-words tabular-nums">{{ item.value }}</p>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- Conflict & Equipment Readiness Verification Panel (for Admin Review) -->
      <div v-if="authStore.isAdmin" class="nb-card overflow-hidden">
        <div class="px-6 py-4 border-b border-nb bg-surface-alt/40 flex items-center justify-between gap-2 flex-wrap">
          <h2 class="text-base font-semibold text-nb">场地时段冲突与设备可用性核验</h2>
          <span class="text-xs text-nb-muted tabular-nums">核验日期：{{ reservation.date }}</span>
        </div>

        <div class="p-6 space-y-5">
          <!-- 1. Time-slot conflict check -->
          <div class="space-y-2.5">
            <div
              class="rounded-xl border px-4 py-3 flex items-start gap-2.5 text-sm"
              :class="
                conflictingSchedules.length > 0
                  ? 'border-rose-300 dark:border-rose-500/40 bg-rose-50/70 dark:bg-rose-500/10 text-rose-700 dark:text-rose-300'
                  : 'border-emerald-300 dark:border-emerald-500/30 bg-emerald-50/70 dark:bg-emerald-500/10 text-emerald-700 dark:text-emerald-300'
              "
            >
              <NIcon :size="18" class="mt-0.5 shrink-0">
                <AlertCircleOutline v-if="conflictingSchedules.length > 0" />
                <CheckmarkCircleOutline v-else />
              </NIcon>
              <div>
                <p class="font-medium">
                  {{
                    conflictingSchedules.length > 0
                      ? `检测到 ${conflictingSchedules.length} 条时段重叠记录（申请时段 ${reservation.startTime} - ${reservation.endTime}），请谨慎核实`
                      : `申请时段（${reservation.date} ${reservation.startTime} - ${reservation.endTime}）无排课、封闭或其他预约冲突`
                  }}
                </p>
              </div>
            </div>

            <div class="space-y-1.5">
              <p class="text-xs font-medium text-nb-secondary">该实验室当日其他排期记录：</p>
              <div v-if="otherDaySchedules.length" class="flex flex-wrap gap-2">
                <span
                  v-for="(sch, i) in otherDaySchedules"
                  :key="i"
                  class="inline-flex items-center gap-1.5 px-3 py-1 rounded-lg border border-nb bg-surface-alt/60 text-xs text-nb tabular-nums"
                >
                  <span class="font-medium text-primary">
                    {{
                      sch.type === 'closure'
                        ? '场地封闭'
                        : RESERVATION_SOURCE_LABELS[(sch.sourceType ?? 'shared') as keyof typeof RESERVATION_SOURCE_LABELS] ?? '已占预约'
                    }}
                  </span>
                  <span>{{ extractTimePart(sch.startAt) }} - {{ extractTimePart(sch.endAt) }}</span>
                </span>
              </div>
              <p v-else class="text-xs text-nb-muted">该实验室当日其余时段均空闲无排期</p>
            </div>
          </div>

          <!-- 2. Lab Equipment Health Status -->
          <div class="pt-3 border-t border-nb space-y-2.5">
            <div class="flex items-center justify-between gap-2 flex-wrap">
              <p class="text-xs font-medium text-nb-secondary">被申请实验室内设备状态核查：</p>
              <span class="text-xs text-nb-secondary tabular-nums">
                共 <strong class="text-nb">{{ labEquipments.length }}</strong> 台 ·
                正常可用 <strong class="text-emerald-600 dark:text-emerald-400">{{ availableEquipCount }}</strong> 台
                <template v-if="faultOrMaintEquipCount > 0">
                  · 维修/不可用 <strong class="text-rose-600 dark:text-rose-400">{{ faultOrMaintEquipCount }}</strong> 台
                </template>
              </span>
            </div>

            <div v-if="labEquipments.length" class="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
              <div
                v-for="eq in labEquipments"
                :key="eq.id"
                class="rounded-lg border px-3.5 py-2.5 flex items-center justify-between gap-2 text-xs"
                :class="
                  eq.id === reservation.equipmentId
                    ? 'border-teal-500/50 bg-teal-50/50 dark:bg-teal-500/10'
                    : 'border-nb bg-surface'
                "
              >
                <div class="min-w-0">
                  <span class="font-medium text-nb truncate block">
                    {{ eq.name }}
                    <template v-if="eq.id === reservation.equipmentId">（本次指定设备）</template>
                  </span>
                  <span class="text-[11px] text-nb-muted">{{ eq.model }}</span>
                </div>
                <NTag
                  size="tiny"
                  :type="eq.status === 'available' ? 'success' : eq.status === 'in-use' ? 'info' : 'error'"
                >
                  {{ EQUIP_STATUS_TEXT[eq.status] ?? eq.status }}
                </NTag>
              </div>
            </div>
            <p v-else class="text-xs text-nb-muted">该实验室当前未挂载独立设备台账（纯场地/终端机房）</p>
          </div>
        </div>
      </div>

      <!-- Admin Review Action Card (Inspect details first, then approve/reject here) -->
      <div v-if="canAdminReview" class="nb-card overflow-hidden border-teal-500/30">
        <div class="px-6 py-4 border-b border-nb bg-teal-50/60 dark:bg-teal-500/10 flex items-center justify-between gap-3">
          <div class="flex items-center gap-2">
            <NIcon :size="18" class="text-primary"><ShieldCheckmarkOutline /></NIcon>
            <h2 class="text-base font-semibold text-nb">预约审核处理</h2>
          </div>
          <span class="text-xs text-nb-secondary">请核对上方被申请实验室、时段与人数后提交审核结论</span>
        </div>

        <div class="p-6 space-y-4">
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3" role="radiogroup" aria-label="审核结论">
            <button
              type="button"
              role="radio"
              :aria-checked="reviewAction === 'approve'"
              :class="[
                'rounded-xl border p-3.5 text-sm font-medium transition-colors text-left cursor-pointer flex items-center gap-2',
                reviewAction === 'approve'
                  ? 'border-emerald-500 bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300'
                  : 'border-nb bg-surface text-nb hover:bg-surface-alt',
              ]"
              @click="reviewAction = 'approve'"
            >
              <NIcon :size="18"><CheckmarkOutline /></NIcon>
              <span>{{ REVIEW_LIST_TEXT.actions.approve }}（准予按时段使用场地）</span>
            </button>

            <button
              type="button"
              role="radio"
              :aria-checked="reviewAction === 'reject'"
              :class="[
                'rounded-xl border p-3.5 text-sm font-medium transition-colors text-left cursor-pointer flex items-center gap-2',
                reviewAction === 'reject'
                  ? 'border-rose-500 bg-rose-50 text-rose-700 dark:bg-rose-500/15 dark:text-rose-300'
                  : 'border-nb bg-surface text-nb hover:bg-surface-alt',
              ]"
              @click="reviewAction = 'reject'"
            >
              <NIcon :size="18"><CloseOutline /></NIcon>
              <span>{{ REVIEW_LIST_TEXT.actions.reject }}（退回本次预约申请）</span>
            </button>
          </div>

          <div class="space-y-1.5">
            <label class="block text-xs font-medium text-nb-secondary">
              审核意见{{ reviewAction === 'reject' ? '（必填）' : '（选填）' }}
            </label>
            <textarea
              v-model="reviewComment"
              rows="3"
              :placeholder="reviewAction === 'reject' ? '请填写退回或拒绝该预约的原因' : REVIEW_LIST_TEXT.modal.commentPlaceholder"
              class="nb-input w-full bg-surface px-3.5 py-2.5 text-sm text-nb"
            />
          </div>

          <div class="flex items-center justify-end gap-3 pt-1">
            <NButton secondary @click="goBackToList">
              返回审核列表
            </NButton>
            <NButton
              :type="reviewAction === 'approve' ? 'primary' : 'error'"
              :loading="submittingReview"
              @click="handleReviewSubmit"
            >
              确认提交审核
            </NButton>
          </div>
        </div>
      </div>

      <!-- Order Timeline -->
      <div v-if="order?.timeline?.length" class="nb-card overflow-hidden">
        <div class="px-6 py-4 border-b border-nb bg-surface-alt/40">
          <h2 class="text-base font-semibold text-nb">
            {{ ORDER_DETAIL_TEXT.cards.orderTimeline }}
          </h2>
        </div>
        <div class="p-6">
          <div class="space-y-0">
            <div
              v-for="(event, idx) in order.timeline"
              :key="event.timestamp + '-' + idx"
              class="flex items-stretch"
            >
              <div class="w-28 flex-shrink-0 text-right pr-4 pt-0.5">
                <p class="text-xs text-nb-muted tabular-nums">
                  {{ formatDateTime(event.timestamp) }}
                </p>
              </div>

              <div class="flex flex-col items-center">
                <div
                  :class="[
                    'w-3 h-3 rounded-full flex-shrink-0 mt-1.5',
                    idx === (order?.timeline?.length ?? 0) - 1
                      ? 'bg-[#0D9488] ring-4 ring-teal-500/15'
                      : 'bg-teal-400',
                  ]"
                />
                <div
                  v-if="idx < (order?.timeline?.length ?? 0) - 1"
                  class="w-px flex-1 bg-zinc-200 dark:bg-zinc-800 my-1"
                />
              </div>

              <div class="flex-1 pl-4 pb-6">
                <p class="text-sm font-medium text-nb">{{ event.action }}</p>
                <p class="text-xs text-nb-secondary mt-0.5">
                  {{ ORDER_DETAIL_TEXT.timeline.operatorPrefix }}{{ event.operator }}
                </p>
                <div
                  v-if="event.comment"
                  class="mt-2 bg-surface-alt/70 border border-nb rounded-lg p-3 text-xs text-nb-secondary"
                >
                  {{ event.comment }}
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>
