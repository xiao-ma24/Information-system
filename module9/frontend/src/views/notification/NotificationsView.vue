<script setup lang="ts">
import { computed, reactive } from 'vue'
import { NButton, NIcon, NPagination, NResult, NSelect, NSpin } from 'naive-ui'
import {
  CalendarOutline,
  CheckmarkCircleOutline,
  CheckmarkDoneOutline,
  HardwareChipOutline,
  NotificationsOutline,
} from '@vicons/ionicons5'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { useRouter } from 'vue-router'
import {
  getNotifications,
  getUnreadCount,
  markAllNotificationsRead,
  markNotificationRead,
} from '@/api/modules/notification'
import { notificationKeys } from '@/api/query-keys'
import type { Notification } from '@/api/types/notification'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import {
  NOTIFICATION_TEXT,
  NOTIFICATION_TYPE_COLORS,
  NOTIFICATION_TYPE_LABELS,
  NOTIFICATION_TYPE_OPTIONS,
  type NotificationType,
} from '@/constants/notification'
import { ROLE_ADMIN } from '@/constants/roles'
import { useAuthStore } from '@/stores/auth'
import { getRelativeTime } from '@/utils/date'

const router = useRouter()
const authStore = useAuthStore()
const queryClient = useQueryClient()
useScrollAnimation()
const currentUserId = computed(() => authStore.user?.id ?? null)

const NOTIFICATION_TYPE_ICONS: Record<NotificationType, typeof NotificationsOutline> = {
  reservation: CalendarOutline,
  review: CheckmarkDoneOutline,
  fault: HardwareChipOutline,
  software: NotificationsOutline,
  hardware: HardwareChipOutline,
  consumable: NotificationsOutline,
  system: NotificationsOutline,
  usage: HardwareChipOutline,
}

const query = reactive({
  type: null as NotificationType | null,
  readStatus: null as boolean | null,
  page: 1,
  size: 12,
})

const typeOptions = NOTIFICATION_TYPE_OPTIONS.map((o) => ({
  label: o.label,
  value: o.value as string,
}))

const readStatusOptions = [
  { label: NOTIFICATION_TEXT.filter.unread, value: 'false' },
  { label: NOTIFICATION_TEXT.filter.read, value: 'true' },
]

const queryParams = computed(() => ({
  page: query.page,
  size: query.size,
  type: query.type ?? undefined,
  read: query.readStatus ?? undefined,
}))

const { data: pageData, isLoading: loading, isError } = useQuery({
  queryKey: computed(() => notificationKeys.page(currentUserId.value, queryParams.value)),
  queryFn: () => getNotifications(queryParams.value).then((r) => r.data.data),
  enabled: computed(() => currentUserId.value !== null),
  placeholderData: (prev: unknown) => prev,
})

const { data: unreadResponse } = useQuery({
  queryKey: computed(() => notificationKeys.unreadCount(currentUserId.value)),
  queryFn: () => getUnreadCount(),
  enabled: computed(() => currentUserId.value !== null),
})

const allNotifications = computed(() => pageData.value?.records ?? [])
const total = computed(() => pageData.value?.total ?? 0)
const unreadCount = computed(() => unreadResponse.value?.data?.data ?? 0)

const { mutate: markRead } = useMutation({
  mutationFn: markNotificationRead,
  onSuccess: () => {
    queryClient.invalidateQueries({ queryKey: notificationKeys.root(currentUserId.value) })
  },
})

const { mutate: markAllRead } = useMutation({
  mutationFn: () => markAllNotificationsRead(),
  onSuccess: () => {
    queryClient.invalidateQueries({ queryKey: notificationKeys.root(currentUserId.value) })
  },
})

function handleNotificationClick(item: Notification) {
  if (!item.read) {
    markRead(item.id)
  }
  const isAdmin = authStore.userRole === ROLE_ADMIN
  if (item.reservationId && item.reservationId > 0) {
    const basePath = isAdmin ? '/admin/reviews' : '/my-reservations'
    router.push(`${basePath}/${item.reservationId}`)
    return
  }
  if (isAdmin) {
    if (item.type === 'fault') {
      router.push('/admin/maintenance/faults')
    } else if (item.type === 'software' || item.type === 'hardware') {
      router.push('/admin/maintenance/updates')
    } else if (item.type === 'consumable') {
      router.push('/admin/maintenance/consumables')
    }
  }
}

function handleTypeChange() {
  query.page = 1
}

function handleReadStatusChange(val: string | null) {
  query.readStatus = val === null ? null : val === 'true'
  query.page = 1
}
</script>

<template>
  <div class="space-y-5">
    <div class="nb-card p-6 md:p-7 space-y-4">
      <div class="flex items-center justify-between gap-4 flex-wrap">
        <h1 class="text-xl lg:text-2xl font-semibold tracking-tight text-nb">
          {{ NOTIFICATION_TEXT.title }}
        </h1>
        <NButton v-if="unreadCount > 0" type="primary" secondary @click="markAllRead()">
          <template #icon><NIcon><CheckmarkCircleOutline /></NIcon></template>
          {{ NOTIFICATION_TEXT.actions.markAllRead }}
        </NButton>
      </div>

      <div class="flex flex-wrap items-center justify-between gap-3 pt-1">
        <div class="flex items-center gap-3 flex-nowrap">
          <NSelect
            v-model:value="query.type"
            :options="typeOptions"
            :placeholder="NOTIFICATION_TEXT.filter.allTypes"
            clearable
            :consistent-menu-width="false"
            :style="{ width: '180px' }"
            @update:value="handleTypeChange"
          />
          <NSelect
            :value="query.readStatus === null ? null : String(query.readStatus)"
            :options="readStatusOptions"
            :placeholder="NOTIFICATION_TEXT.filter.allStatus"
            clearable
            :consistent-menu-width="false"
            :style="{ width: '136px' }"
            @update:value="handleReadStatusChange"
          />
        </div>

        <div class="flex items-center gap-2 text-xs text-nb-secondary">
          <span>
            {{ NOTIFICATION_TEXT.summary.totalPrefix }}
            <strong class="text-nb tabular-nums">{{ total }}</strong>
            {{ NOTIFICATION_TEXT.summary.totalSuffix }}
          </span>
          <span
            v-if="unreadCount > 0"
            class="px-2 py-0.5 rounded-full bg-teal-50 text-primary dark:bg-teal-500/15 font-medium tabular-nums"
          >
            {{ unreadCount }} 条未读
          </span>
        </div>
      </div>
    </div>

    <NResult
      v-if="isError"
      status="error"
      :title="NOTIFICATION_TEXT.result.loadFailedTitle"
      :description="NOTIFICATION_TEXT.result.loadFailedDescription"
    />

    <NSpin v-else :show="loading">
      <div v-if="allNotifications.length" class="space-y-3">
        <div
          v-for="item in allNotifications"
          :key="item.id"
          class="nb-card p-4 md:px-5 flex items-start gap-4 cursor-pointer"
          :class="item.read ? 'opacity-70 hover:opacity-95' : 'border-l-4 !border-l-[#0D9488]'"
          @click="handleNotificationClick(item)"
        >
          <div
            class="w-10 h-10 flex-shrink-0 flex items-center justify-center rounded-xl"
            :class="[NOTIFICATION_TYPE_COLORS[item.type].bg, NOTIFICATION_TYPE_COLORS[item.type].text]"
          >
            <NIcon :size="20">
              <component :is="NOTIFICATION_TYPE_ICONS[item.type]" />
            </NIcon>
          </div>

          <div class="flex-1 min-w-0">
            <div class="flex items-center gap-2 mb-1 flex-wrap">
              <span class="text-sm text-nb truncate" :class="item.read ? 'font-medium' : 'font-semibold'">
                {{ item.title }}
              </span>
              <span
                class="flex-shrink-0 px-2 py-0.5 text-[11px] font-medium rounded-full"
                :class="[NOTIFICATION_TYPE_COLORS[item.type].bg, NOTIFICATION_TYPE_COLORS[item.type].text]"
              >
                {{ NOTIFICATION_TYPE_LABELS[item.type] }}
              </span>
              <span v-if="!item.read" class="flex-shrink-0 w-2 h-2 bg-[#0D9488] rounded-full" />
            </div>
            <p class="text-sm text-nb-secondary mb-1 line-clamp-2">{{ item.content }}</p>
            <span class="text-xs text-nb-muted">{{ getRelativeTime(item.createdAt) }}</span>
          </div>

          <NButton
            v-if="!item.read"
            size="tiny"
            secondary
            type="primary"
            class="flex-shrink-0"
            @click.stop="markRead(item.id)"
          >
            {{ NOTIFICATION_TEXT.actions.markRead }}
          </NButton>
        </div>
      </div>

      <div v-else class="nb-card py-16 flex flex-col items-center">
        <div class="w-14 h-14 rounded-2xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
          <NIcon :size="28"><NotificationsOutline /></NIcon>
        </div>
        <p class="text-sm font-medium text-nb mb-1">{{ NOTIFICATION_TEXT.empty.title }}</p>
        <p class="text-xs text-nb-muted">{{ NOTIFICATION_TEXT.empty.description }}</p>
      </div>
    </NSpin>

    <div v-if="total > query.size" class="flex justify-center">
      <NPagination
        :page="query.page"
        :page-count="Math.ceil(total / query.size)"
        @update:page="(p: number) => { query.page = p }"
      />
    </div>
  </div>
</template>
