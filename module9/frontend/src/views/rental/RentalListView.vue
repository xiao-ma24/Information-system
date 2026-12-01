<script setup lang="ts">
import { computed, reactive } from 'vue'
import {
  NButton,
  NDatePicker,
  NIcon,
  NInput,
  NPagination,
  NResult,
  NSelect,
  NSpin,
  NTag,
} from 'naive-ui'
import {
  AddOutline,
  BriefcaseOutline,
  EyeOutline,
  SearchOutline,
} from '@vicons/ionicons5'
import { useRouter } from 'vue-router'
import { useQuery } from '@tanstack/vue-query'
import { getRentalList } from '@/api/modules/rental'
import type { RentalPaymentStatus, RentalStatus } from '@/api/types/rental'
import {
  RENTAL_PAYMENT_LABELS,
  RENTAL_PAYMENT_TAG_TYPES,
  RENTAL_STATUS_LABELS,
  RENTAL_STATUS_TAG_TYPES,
  RENTAL_TEXT,
  RESERVATION_STATUS_LABELS,
} from '@/constants/rental'

const router = useRouter()

const query = reactive({
  date: null as string | null,
  keyword: '',
  paymentStatus: null as RentalPaymentStatus | null,
  status: null as RentalStatus | null,
  page: 1,
  size: 10,
})

const paymentOptions = (Object.keys(RENTAL_PAYMENT_LABELS) as RentalPaymentStatus[]).map((value) => ({
  label: RENTAL_PAYMENT_LABELS[value],
  value,
}))

const statusOptions = (Object.keys(RENTAL_STATUS_LABELS) as RentalStatus[]).map((value) => ({
  label: RENTAL_STATUS_LABELS[value],
  value,
}))

const queryParams = computed(() => ({
  date: query.date ?? undefined,
  keyword: query.keyword.trim() || undefined,
  paymentStatus: query.paymentStatus ?? undefined,
  status: query.status ?? undefined,
  page: query.page,
  size: query.size,
}))

const { data: pageData, isLoading, isError } = useQuery({
  queryKey: ['rentals', 'list', queryParams],
  queryFn: () => getRentalList(queryParams.value).then((r) => r.data.data),
  placeholderData: (prev: unknown) => prev,
})

const rentals = computed(() => pageData.value?.records ?? [])
const total = computed(() => pageData.value?.total ?? 0)
const pageCount = computed(() => Math.ceil(total.value / query.size))

function applyFilters() {
  query.page = 1
}

function resetFilters() {
  query.date = null
  query.keyword = ''
  query.paymentStatus = null
  query.status = null
  query.page = 1
}

function goDetail(id: number) {
  router.push(`/admin/rentals/${id}`)
}

function goApprove() {
  router.push('/admin/reviews')
}

function reservationStatusLabel(status: string) {
  return RESERVATION_STATUS_LABELS[status] ?? status
}
</script>

<template>
  <div class="space-y-5">
    <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
      <div class="flex items-center gap-3.5">
        <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
          <NIcon :size="22"><BriefcaseOutline /></NIcon>
        </div>
        <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">
          {{ RENTAL_TEXT.title }}
        </h1>
      </div>
      <NButton type="primary" @click="router.push('/admin/rentals/create')">
        <template #icon>
          <NIcon><AddOutline /></NIcon>
        </template>
        {{ RENTAL_TEXT.createButton }}
      </NButton>
    </div>

    <div class="nb-card p-4 md:p-5">
      <div class="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-5 gap-3 items-end">
        <label class="space-y-1.5">
          <span class="block text-xs font-medium text-nb-secondary">{{ RENTAL_TEXT.filter.keyword }}</span>
          <NInput
            v-model:value="query.keyword"
            clearable
            :placeholder="RENTAL_TEXT.filter.keywordPlaceholder"
            @keyup.enter="applyFilters"
          >
            <template #prefix>
              <NIcon :size="16"><SearchOutline /></NIcon>
            </template>
          </NInput>
        </label>

        <label class="space-y-1.5">
          <span class="block text-xs font-medium text-nb-secondary">{{ RENTAL_TEXT.filter.date }}</span>
          <NDatePicker
            v-model:formatted-value="query.date"
            type="date"
            value-format="yyyy-MM-dd"
            clearable
            class="w-full"
            @update:formatted-value="applyFilters"
          />
        </label>

        <label class="space-y-1.5">
          <span class="block text-xs font-medium text-nb-secondary">{{ RENTAL_TEXT.filter.paymentStatus }}</span>
          <NSelect
            v-model:value="query.paymentStatus"
            :options="paymentOptions"
            clearable
            placeholder="全部"
            @update:value="applyFilters"
          />
        </label>

        <label class="space-y-1.5">
          <span class="block text-xs font-medium text-nb-secondary">{{ RENTAL_TEXT.filter.status }}</span>
          <NSelect
            v-model:value="query.status"
            :options="statusOptions"
            clearable
            placeholder="全部"
            @update:value="applyFilters"
          />
        </label>

        <NButton secondary @click="resetFilters">
          {{ RENTAL_TEXT.filter.reset }}
        </NButton>
      </div>
    </div>

    <div class="flex items-center justify-between text-sm text-nb-secondary px-1">
      <span>
        {{ RENTAL_TEXT.totalPrefix }} <strong class="text-nb tabular-nums">{{ total }}</strong> {{ RENTAL_TEXT.totalSuffix }}
      </span>
    </div>

    <NSpin :show="isLoading">
      <NResult
        v-if="isError"
        status="error"
        :title="RENTAL_TEXT.loadFailed"
        description="请检查后端服务后重试"
      />

      <div v-else-if="rentals.length" class="space-y-3">
        <div
          v-for="item in rentals"
          :key="item.id"
          class="nb-card px-5 py-4"
        >
          <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div class="flex items-center gap-2 flex-wrap min-w-0">
              <span class="text-base font-semibold text-nb truncate">{{ item.externalOrg }}</span>
              <NTag :type="RENTAL_PAYMENT_TAG_TYPES[item.paymentStatus]" size="small">
                {{ RENTAL_PAYMENT_LABELS[item.paymentStatus] }}
              </NTag>
              <NTag :type="RENTAL_STATUS_TAG_TYPES[item.status]" size="small">
                {{ RENTAL_STATUS_LABELS[item.status] }}
              </NTag>
              <NTag size="small" :bordered="true">
                {{ reservationStatusLabel(item.reservationStatus) }}
              </NTag>
            </div>

            <div class="flex items-center justify-between lg:justify-end gap-3 shrink-0">
              <div class="text-right mr-2">
                <p class="text-xs text-nb-muted">{{ RENTAL_TEXT.table.amount }}</p>
                <p class="text-lg font-semibold text-nb tabular-nums">¥{{ Number(item.amount).toFixed(2) }}</p>
              </div>
              <NButton
                v-if="item.reservationStatus === 'pending'"
                size="small"
                secondary
                type="warning"
                @click="goApprove"
              >
                {{ RENTAL_TEXT.table.approve }}
              </NButton>
              <NButton size="small" type="primary" ghost @click="goDetail(item.id)">
                <template #icon>
                  <NIcon><EyeOutline /></NIcon>
                </template>
                {{ RENTAL_TEXT.table.detail }}
              </NButton>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="nb-card flex flex-col items-center py-14">
        <div class="w-12 h-12 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
          <NIcon :size="24"><BriefcaseOutline /></NIcon>
        </div>
        <p class="text-sm text-nb-secondary mb-4">{{ RENTAL_TEXT.emptyText }}</p>
        <NButton type="primary" @click="router.push('/admin/rentals/create')">
          {{ RENTAL_TEXT.createButton }}
        </NButton>
      </div>
    </NSpin>

    <div v-if="pageCount > 1" class="flex justify-center">
      <NPagination
        :page="query.page"
        :page-count="pageCount"
        @update:page="(p: number) => { query.page = p }"
      />
    </div>
  </div>
</template>
