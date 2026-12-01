<script setup lang="ts">
import { computed } from 'vue'
import { NBadge, NButton, NIcon, NList, NListItem, NPopover, NThing } from 'naive-ui'
import {
  CalendarOutline,
  CheckmarkDoneOutline,
  HardwareChipOutline,
  NotificationsOutline,
} from '@vicons/ionicons5'
import { RouterLink, useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  getNotifications,
  getUnreadCount,
  markAllNotificationsRead,
  markNotificationRead,
} from '@/api/modules/notification'
import { notificationKeys } from '@/api/query-keys'
import type { Notification } from '@/api/types/notification'
import { NOTIFICATION_TEXT, type NotificationType } from '@/constants/notification'
import { ROLE_ADMIN } from '@/constants/roles'
import { useAuthStore } from '@/stores/auth'
import { getRelativeTime } from '@/utils/date'

const router = useRouter()
const authStore = useAuthStore()
const queryClient = useQueryClient()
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

const NOTIFICATION_TYPE_STYLE: Record<NotificationType, string> = {
  reservation: 'bg-teal-50 text-teal-600 dark:bg-teal-500/15 dark:text-teal-300',
  review: 'bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-300',
  fault: 'bg-rose-50 text-rose-600 dark:bg-rose-500/15 dark:text-rose-300',
  software: 'bg-amber-50 text-amber-600 dark:bg-amber-500/15 dark:text-amber-300',
  hardware: 'bg-red-50 text-red-600 dark:bg-red-500/15 dark:text-red-300',
  consumable: 'bg-orange-50 text-orange-600 dark:bg-orange-500/15 dark:text-orange-300',
  system: 'bg-sky-50 text-sky-600 dark:bg-sky-500/15 dark:text-sky-300',
  usage: 'bg-indigo-50 text-indigo-600 dark:bg-indigo-500/15 dark:text-indigo-300',
}

const { data: unreadResponse } = useQuery({
  queryKey: computed(() => notificationKeys.unreadCount(currentUserId.value)),
  queryFn: () => getUnreadCount(),
  enabled: computed(() => currentUserId.value !== null),
})

const { data: notifResponse } = useQuery({
  queryKey: computed(() => notificationKeys.list(currentUserId.value)),
  queryFn: () => getNotifications({ page: 1, size: 10 }),
  enabled: computed(() => currentUserId.value !== null),
})

const unreadCount = computed(() => unreadResponse.value?.data?.data ?? 0)
const notifications = computed(() => notifResponse.value?.data?.data?.records ?? [])

const { mutate: markAllRead } = useMutation({
  mutationFn: () => markAllNotificationsRead(),
  onSuccess: () => {
    queryClient.invalidateQueries({ queryKey: notificationKeys.root(currentUserId.value) })
  },
})

const { mutate: markRead } = useMutation({
  mutationFn: markNotificationRead,
  onSuccess: () => {
    queryClient.invalidateQueries({ queryKey: notificationKeys.root(currentUserId.value) })
  },
})

const notificationsPath = computed(() =>
  authStore.userRole === ROLE_ADMIN ? '/admin/notifications' : '/notifications',
)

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
    if (item.type === 'fault') router.push('/admin/maintenance/faults')
    else if (item.type === 'software' || item.type === 'hardware') router.push('/admin/maintenance/updates')
    else if (item.type === 'consumable') router.push('/admin/maintenance/consumables')
  }
}
</script>

<template>
  <NPopover trigger="click" placement="bottom-end" :width="360" raw>
    <template #trigger>
      <NBadge :value="unreadCount" :max="99">
        <NButton
          circle
          text
          aria-label="查看系统通知"
          class="w-9 h-9 rounded-lg hover:bg-surface-alt transition-colors"
        >
          <template #icon>
            <NIcon size="20" class="text-nb-secondary"><NotificationsOutline /></NIcon>
          </template>
        </NButton>
      </NBadge>
    </template>
    <div class="bg-surface rounded-xl border border-nb nb-shadow-lg overflow-hidden">
      <div class="px-4 py-3 border-b border-nb flex justify-between items-center bg-surface">
        <span class="font-semibold text-sm text-nb">{{ NOTIFICATION_TEXT.bell.title }}</span>
        <NButton text type="primary" size="small" @click="markAllRead()">
          {{ NOTIFICATION_TEXT.bell.markAllRead }}
        </NButton>
      </div>
      <NList v-if="notifications.length" hoverable clickable class="max-h-80 overflow-y-auto">
        <NListItem
          v-for="item in notifications"
          :key="item.id"
          class="!py-3 !px-4 transition-colors"
          :class="item.read ? 'opacity-65' : 'bg-teal-50/50 dark:bg-teal-500/5'"
          @click="handleNotificationClick(item)"
        >
          <template #prefix>
            <div
              class="w-8 h-8 flex-shrink-0 flex items-center justify-center rounded-lg"
              :class="NOTIFICATION_TYPE_STYLE[item.type]"
            >
              <NIcon :size="16">
                <component :is="NOTIFICATION_TYPE_ICONS[item.type]" />
              </NIcon>
            </div>
          </template>
          <NThing>
            <template #header>
              <span class="text-sm" :class="item.read ? 'font-normal text-nb' : 'font-semibold text-nb'">
                {{ item.title }}
              </span>
            </template>
            <template #description>
              <span class="text-xs text-nb-muted">{{ getRelativeTime(item.createdAt) }}</span>
            </template>
            <span class="text-xs text-nb-secondary line-clamp-2">{{ item.content }}</span>
          </NThing>
          <template v-if="!item.read" #suffix>
            <span class="w-2 h-2 bg-[#0D9488] rounded-full block flex-shrink-0" />
          </template>
        </NListItem>
      </NList>
      <div v-else class="py-8 text-center text-sm text-nb-muted">
        {{ NOTIFICATION_TEXT.bell.empty }}
      </div>
      <div class="py-2.5 px-4 text-center border-t border-nb bg-surface-alt/60">
        <RouterLink :to="notificationsPath" class="text-xs font-medium text-primary hover:underline">
          {{ NOTIFICATION_TEXT.bell.viewAll }}
        </RouterLink>
      </div>
    </div>
  </NPopover>
</template>
