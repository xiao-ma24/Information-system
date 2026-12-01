<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useQuery, useQueryClient } from '@tanstack/vue-query'
import { NButton, NIcon, NResult, NSpin, NTag, useMessage } from 'naive-ui'
import {
  AlertCircleOutline,
  CheckmarkDoneOutline,
  CreateOutline,
  EyeOutline,
  RepeatOutline,
} from '@vicons/ionicons5'
import { useRouter } from 'vue-router'
import { getLabList } from '@/api/modules/lab'
import { getRescheduleList, reviewReschedule } from '@/api/modules/reservation'
import { getPendingReviews, getReviewedList } from '@/api/modules/review'
import { reservationKeys, reviewKeys } from '@/api/query-keys'
import type { Lab } from '@/api/types/lab'
import type { RescheduleRequest, Reservation } from '@/api/types/reservation'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { RESERVATION_SOURCE_LABELS, RESERVATION_STATUS_LABELS } from '@/constants/reservation'
import { REVIEW_LIST_TEXT, REVIEW_STATUS_TAG_TYPES } from '@/constants/review'

const router = useRouter()
const message = useMessage()
const queryClient = useQueryClient()

useScrollAnimation()

const activeTab = ref<'pending' | 'reviewed' | 'reschedules'>('pending')

const {
  data: pendingData,
  isLoading: pendingLoading,
  isError: pendingError,
} = useQuery({
  queryKey: ['reviews', 'pending', { page: 1, size: 50 }],
  queryFn: () => getPendingReviews({ page: 1, size: 50 }).then((r) => r.data.data),
})

const {
  data: reviewedData,
  isLoading: reviewedLoading,
  isError: reviewedError,
} = useQuery({
  queryKey: ['reviews', 'reviewed', { page: 1, size: 50 }],
  queryFn: () => getReviewedList({ page: 1, size: 50 }).then((r) => r.data.data),
})

const pendingList = computed<Reservation[]>(() => pendingData.value?.records ?? [])
const reviewedList = computed<Reservation[]>(() => reviewedData.value?.records ?? [])
const pendingCount = computed(() => pendingData.value?.total ?? 0)
const reviewedCount = computed(() => reviewedData.value?.total ?? 0)

// Labs map for displaying real lab names
const labMap = ref<Record<number, string>>({})

async function loadLabs() {
  if (typeof getLabList !== 'function') return
  try {
    const res = await getLabList({ page: 1, size: 100 })
    const records: Lab[] = res?.data?.data?.records ?? []
    const map: Record<number, string> = {}
    for (const lab of records) {
      map[lab.id] = lab.name
    }
    labMap.value = map
  } catch {
    labMap.value = {}
  }
}

function resolveLabName(labId?: number, fallbackName?: string): string {
  if (fallbackName) return fallbackName
  if (labId && labMap.value[labId]) return labMap.value[labId]
  return labId ? `实验室 #${labId}` : '未指定实验室'
}

// Reschedule list
const reschedules = ref<RescheduleRequest[]>([])
const loadingReschedules = ref(false)

async function loadReschedules() {
  if (typeof getRescheduleList !== 'function') return
  loadingReschedules.value = true
  try {
    const res = await getRescheduleList({ page: 1, size: 50 })
    reschedules.value = res?.data?.data?.records ?? []
  } catch {
    reschedules.value = []
  } finally {
    loadingReschedules.value = false
  }
}

onMounted(() => {
  loadLabs()
  loadReschedules()
})

const pendingRescheduleCount = computed(() => reschedules.value.filter((r) => r.status === 'pending').length)

async function handleRescheduleReview(id: number, action: 'approve' | 'reject') {
  try {
    await reviewReschedule(id, {
      action,
      comment: action === 'approve' ? '同意改期申请' : '目标时段不可用，请重新选择',
    })
    message.success(action === 'approve' ? '改期申请已通过并同步更新预约时段' : '改期申请已驳回')
    await loadReschedules()
    queryClient.invalidateQueries({ queryKey: [...reviewKeys.root] })
    queryClient.invalidateQueries({ queryKey: [...reservationKeys.root] })
  } catch (err) {
    message.error(err instanceof Error ? err.message : '审批改期失败')
  }
}

const currentList = computed(() =>
  activeTab.value === 'pending' ? pendingList.value : reviewedList.value,
)
const isLoading = computed(() =>
  activeTab.value === 'pending' ? pendingLoading.value : reviewedLoading.value,
)
const hasError = computed(() =>
  activeTab.value === 'pending' ? pendingError.value : reviewedError.value,
)

function viewOrderById(reservationId: number) {
  const basePath = router.currentRoute.value.path.startsWith('/admin')
    ? '/admin/reviews'
    : '/my-reservations'
  router.push(`${basePath}/${reservationId}`)
}

function viewOrder(reservation: Reservation) {
  viewOrderById(reservation.id)
}
</script>

<template>
  <div class="space-y-6">
    <!-- Page Header -->
    <div class="nb-card p-6 flex items-center justify-between gap-4">
      <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">
        {{ REVIEW_LIST_TEXT.title }}
      </h1>
      <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
        <NIcon :size="22"><CreateOutline /></NIcon>
      </div>
    </div>

    <!-- Stats Row -->
    <div class="grid grid-cols-1 sm:grid-cols-3 gap-4">
      <div class="nb-card p-5">
        <p class="text-xs font-medium text-nb-secondary">{{ REVIEW_LIST_TEXT.summary.pending }}</p>
        <p class="mt-1.5 text-2xl font-semibold text-amber-600 dark:text-amber-300 tabular-nums">{{ pendingCount }}</p>
      </div>
      <div class="nb-card p-5">
        <p class="text-xs font-medium text-nb-secondary">{{ REVIEW_LIST_TEXT.summary.reviewed }}</p>
        <p class="mt-1.5 text-2xl font-semibold text-emerald-600 dark:text-emerald-300 tabular-nums">{{ reviewedCount }}</p>
      </div>
      <div class="nb-card p-5">
        <p class="text-xs font-medium text-nb-secondary">待审批改期 / 调课</p>
        <p class="mt-1.5 text-2xl font-semibold text-primary tabular-nums">{{ pendingRescheduleCount }}</p>
      </div>
    </div>

    <!-- Alert Banner -->
    <div
      v-if="pendingCount > 0"
      class="rounded-xl border border-amber-200 dark:border-amber-500/30 bg-amber-50/70 dark:bg-amber-500/10 px-5 py-3.5 flex items-center gap-3"
    >
      <NIcon :size="20" class="text-amber-600 dark:text-amber-300 flex-shrink-0">
        <AlertCircleOutline />
      </NIcon>
      <span class="text-sm font-medium text-nb">
        当前共有 {{ pendingCount }} 条预约申请等待审批，请点击「查看详情」核对信息后完成审核
      </span>
    </div>

    <!-- Tab Content Card -->
    <div class="nb-card p-5 md:p-6">
      <div class="inline-flex rounded-lg border border-nb p-1 bg-surface-alt/60 mb-5 gap-1" role="tablist">
        <button
          role="tab"
          :aria-selected="activeTab === 'pending'"
          :class="[
            'px-4 py-1.5 text-sm font-medium rounded-md transition-colors cursor-pointer',
            activeTab === 'pending'
              ? 'bg-surface text-primary shadow-xs'
              : 'text-nb-secondary hover:text-nb',
          ]"
          @click="activeTab = 'pending'"
        >
          {{ REVIEW_LIST_TEXT.tabs.pending }}
          <span
            v-if="pendingCount > 0"
            class="ml-1.5 inline-flex items-center justify-center px-1.5 py-0.5 text-xs rounded-full bg-amber-100 text-amber-700 dark:bg-amber-500/20 dark:text-amber-300 tabular-nums"
          >
            {{ pendingCount }}
          </span>
        </button>

        <button
          role="tab"
          :aria-selected="activeTab === 'reviewed'"
          :class="[
            'px-4 py-1.5 text-sm font-medium rounded-md transition-colors cursor-pointer',
            activeTab === 'reviewed'
              ? 'bg-surface text-primary shadow-xs'
              : 'text-nb-secondary hover:text-nb',
          ]"
          @click="activeTab = 'reviewed'"
        >
          {{ REVIEW_LIST_TEXT.tabs.reviewed }}
        </button>

        <button
          role="tab"
          :aria-selected="activeTab === 'reschedules'"
          :class="[
            'px-4 py-1.5 text-sm font-medium rounded-md transition-colors cursor-pointer',
            activeTab === 'reschedules'
              ? 'bg-surface text-primary shadow-xs'
              : 'text-nb-secondary hover:text-nb',
          ]"
          @click="activeTab = 'reschedules'"
        >
          改期与调课审批
          <span
            v-if="pendingRescheduleCount > 0"
            class="ml-1.5 inline-flex items-center justify-center px-1.5 py-0.5 text-xs rounded-full bg-teal-100 text-primary dark:bg-teal-500/20 tabular-nums"
          >
            {{ pendingRescheduleCount }}
          </span>
        </button>
      </div>

      <!-- Reschedules Tab -->
      <template v-if="activeTab === 'reschedules'">
        <NSpin :show="loadingReschedules">
          <div v-if="reschedules.length" class="space-y-3">
            <div
              v-for="req in reschedules"
              :key="req.id"
              class="rounded-xl border border-nb bg-surface px-5 py-4 flex flex-col lg:flex-row lg:items-center justify-between gap-4"
            >
              <div class="space-y-1">
                <div class="flex items-center gap-2 flex-wrap">
                  <NIcon :size="16" class="text-primary"><RepeatOutline /></NIcon>
                  <span class="font-semibold text-sm text-nb">
                    申请实验室：{{ resolveLabName(req.labId) }}
                  </span>
                  <span class="text-xs text-nb-muted tabular-nums">（关联预约 #{{ req.reservationId }}）</span>
                  <NTag
                    :type="req.status === 'approved' ? 'success' : req.status === 'rejected' ? 'error' : req.status === 'pending' ? 'warning' : 'default'"
                    size="small"
                  >
                    {{ req.status === 'pending' ? '待审批' : req.status === 'approved' ? '已通过' : req.status === 'rejected' ? '已驳回' : '已撤回' }}
                  </NTag>
                </div>
                <p class="text-xs text-nb-secondary tabular-nums">
                  原时段：{{ req.oldDate }} {{ req.oldStartTime }}-{{ req.oldEndTime }}（{{ resolveLabName(req.oldLabId) }}）
                  → 新时段：<strong class="text-primary">{{ req.date }} {{ req.startTime }}-{{ req.endTime }}</strong>（{{ resolveLabName(req.labId) }}）
                </p>
                <p class="text-xs text-nb-muted">改期原因：{{ req.reason }}</p>
              </div>

              <div class="flex items-center gap-2 shrink-0">
                <NButton size="small" secondary @click="viewOrderById(req.reservationId)">
                  <template #icon><NIcon><EyeOutline /></NIcon></template>
                  查看详情
                </NButton>
                <template v-if="req.status === 'pending'">
                  <NButton size="small" type="primary" @click="handleRescheduleReview(req.id, 'approve')">
                    通过改期
                  </NButton>
                  <NButton size="small" type="error" ghost @click="handleRescheduleReview(req.id, 'reject')">
                    驳回
                  </NButton>
                </template>
              </div>
            </div>
          </div>
          <div v-else class="py-14 text-center text-sm text-nb-muted">暂无改期与调课申请记录</div>
        </NSpin>
      </template>

      <!-- Standard Pending / Reviewed Tabs -->
      <template v-else>
        <div v-if="isLoading" class="flex justify-center py-16">
          <NSpin size="large" />
        </div>

        <NResult
          v-else-if="hasError"
          status="error"
          :title="REVIEW_LIST_TEXT.result.loadFailedTitle"
          :description="REVIEW_LIST_TEXT.result.loadFailedDescription"
        />

        <div
          v-else-if="currentList.length === 0"
          class="flex flex-col items-center justify-center py-16"
        >
          <div class="w-12 h-12 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
            <NIcon :size="24"><CheckmarkDoneOutline /></NIcon>
          </div>
          <p class="text-sm text-nb-secondary">
            {{
              activeTab === 'pending'
                ? REVIEW_LIST_TEXT.tabs.emptyPending
                : REVIEW_LIST_TEXT.tabs.emptyReviewed
            }}
          </p>
        </div>

        <div v-else class="space-y-3">
          <div
            v-for="item in currentList"
            :key="item.id"
            class="flex items-center justify-between gap-4 bg-surface border border-nb rounded-xl px-5 py-4 hover:border-teal-500/40 transition-colors cursor-pointer"
            @click="viewOrder(item)"
          >
            <!-- Pending Tab: clean single-line left display per user requirement -->
            <template v-if="activeTab === 'pending'">
              <div class="flex items-center gap-2.5 flex-wrap min-w-0">
                <span class="text-sm font-semibold text-nb truncate">
                  申请：{{ resolveLabName(item.labId, item.labName) }}
                </span>
                <NTag v-if="item.sourceType && RESERVATION_SOURCE_LABELS[item.sourceType]" size="tiny" :bordered="false">
                  {{ RESERVATION_SOURCE_LABELS[item.sourceType] }}
                </NTag>
              </div>

              <div class="flex items-center shrink-0" @click.stop>
                <NButton size="small" type="primary" @click="viewOrder(item)">
                  <template #icon><NIcon><EyeOutline /></NIcon></template>
                  查看详情
                </NButton>
              </div>
            </template>

            <!-- Reviewed Tab -->
            <template v-else>
              <div class="flex items-center gap-2.5 flex-wrap min-w-0">
                <span class="text-sm font-semibold text-nb truncate">
                  申请：{{ resolveLabName(item.labId, item.labName) }}
                </span>
                <NTag v-if="item.sourceType && RESERVATION_SOURCE_LABELS[item.sourceType]" size="tiny" :bordered="false">
                  {{ RESERVATION_SOURCE_LABELS[item.sourceType] }}
                </NTag>
                <span class="text-xs text-nb-muted tabular-nums">
                  {{ item.userName }} · {{ item.date }} {{ item.startTime }}-{{ item.endTime }}
                </span>
              </div>

              <div class="flex items-center gap-2.5 shrink-0" @click.stop>
                <NTag :type="REVIEW_STATUS_TAG_TYPES[item.status]" size="small">
                  {{ RESERVATION_STATUS_LABELS[item.status] }}
                </NTag>
                <NButton size="small" secondary @click="viewOrder(item)">
                  <template #icon><NIcon><EyeOutline /></NIcon></template>
                  查看详情
                </NButton>
              </div>
            </template>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>
