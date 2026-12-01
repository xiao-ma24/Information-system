<script setup lang="ts">
import { computed } from 'vue'
import { NIcon } from 'naive-ui'
import { CalendarOutline, CloseCircleOutline, EyeOutline, TimeOutline } from '@vicons/ionicons5'
import type { Reservation, ReservationStatus } from '@/api/types/reservation'
import {
  RESERVATION_CARD_TEXT,
  RESERVATION_SOURCE_LABELS,
  RESERVATION_STATUS_LABELS,
} from '@/constants/reservation'

const props = defineProps<{
  reservation: Reservation
}>()

const emit = defineEmits<{
  cancel: [id: number]
  detail: [id: number]
}>()

const statusTagColors: Record<ReservationStatus, string> = {
  pending: 'bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-500/15 dark:text-amber-300 dark:border-amber-500/30',
  approved: 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-500/15 dark:text-emerald-300 dark:border-emerald-500/30',
  rejected: 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-500/15 dark:text-rose-300 dark:border-rose-500/30',
  cancelled: 'bg-slate-100 text-slate-600 border-slate-200 dark:bg-slate-500/15 dark:text-slate-300 dark:border-slate-500/30',
  completed: 'bg-sky-50 text-sky-700 border-sky-200 dark:bg-sky-500/15 dark:text-sky-300 dark:border-sky-500/30',
  'in-use': 'bg-teal-50 text-teal-700 border-teal-200 dark:bg-teal-500/15 dark:text-teal-300 dark:border-teal-500/30',
}

const titleText = computed(
  () => props.reservation.equipmentName || props.reservation.courseName || props.reservation.labName,
)

const canCancel = computed(() => props.reservation.sourceType !== 'teaching' && ['pending', 'approved'].includes(props.reservation.status))
</script>

<template>
  <div class="nb-card p-4">
    <div class="space-y-3">
      <div class="flex items-start justify-between gap-2">
        <div class="min-w-0">
          <h4 class="font-semibold text-nb truncate">{{ titleText }}</h4>
          <p class="text-xs text-nb-muted truncate mt-0.5">
            {{ reservation.labName }}
            <template v-if="reservation.sourceType && RESERVATION_SOURCE_LABELS[reservation.sourceType]">
              · {{ RESERVATION_SOURCE_LABELS[reservation.sourceType] }}
            </template>
          </p>
        </div>
        <span
          class="status-tag inline-block px-2.5 py-0.5 text-xs font-medium rounded-full border whitespace-nowrap"
          :class="statusTagColors[reservation.status]"
        >
          {{ RESERVATION_STATUS_LABELS[reservation.status] }}
        </span>
      </div>

      <div class="space-y-1 text-nb-secondary text-sm tabular-nums">
        <div class="flex items-center gap-1.5">
          <NIcon size="14"><CalendarOutline /></NIcon>
          {{ reservation.date }}
        </div>
        <div class="flex items-center gap-1.5">
          <NIcon size="14"><TimeOutline /></NIcon>
          {{ reservation.startTime }} - {{ reservation.endTime }}
        </div>
      </div>

      <p class="text-xs text-nb-secondary truncate border-t border-nb pt-2.5">{{ reservation.purpose }}</p>

      <div class="flex gap-2 pt-0.5">
        <button
          class="inline-flex items-center gap-1 bg-teal-50 hover:bg-teal-100 text-[#0D9488] dark:bg-teal-500/15 dark:text-[#2DD4BF] px-3 py-1.5 text-xs font-medium rounded-lg transition-colors cursor-pointer"
          @click="emit('detail', reservation.id)"
        >
          <NIcon size="14"><EyeOutline /></NIcon>
          {{ RESERVATION_CARD_TEXT.detail }}
        </button>
        <button
          v-if="canCancel"
          class="inline-flex items-center gap-1 bg-rose-50 hover:bg-rose-100 text-rose-600 dark:bg-rose-500/15 dark:text-rose-300 px-3 py-1.5 text-xs font-medium rounded-lg transition-colors cursor-pointer"
          @click="emit('cancel', reservation.id)"
        >
          <NIcon size="14"><CloseCircleOutline /></NIcon>
          {{ RESERVATION_CARD_TEXT.cancel }}
        </button>
      </div>
    </div>
  </div>
</template>
