<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useQuery } from '@tanstack/vue-query'
import { NButton, NDatePicker, NIcon, NResult, NSpin, useMessage } from 'naive-ui'
import { ArrowBackOutline } from '@vicons/ionicons5'
import { getEquipmentDetail } from '@/api/modules/equipment'
import { getTimeSlots } from '@/api/modules/reservation'
import type { Equipment } from '@/api/types/equipment'
import type { TimeSlot } from '@/api/types/reservation'
import StatusBadge from '@/components/common/StatusBadge.vue'
import TimeSlotGrid from '@/components/reservation/TimeSlotGrid.vue'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { RESERVATION_CALENDAR_TEXT } from '@/constants/reservation'
import { formatDate } from '@/utils/date'

useScrollAnimation()

const route = useRoute()
const router = useRouter()
const message = useMessage()

const selectedSlots = ref<string[]>([])
const selectedDate = ref<number>(Date.now())

const equipmentId = computed(() => {
  const n = Number(route.params.equipmentId)
  return Number.isFinite(n) ? n : 0
})
const dateStr = computed(() => formatDate(new Date(selectedDate.value)))

const { data: equipment, isLoading: equipLoading, isError: equipError } = useQuery<Equipment>({
  queryKey: ['equipment', 'detail', equipmentId],
  queryFn: () => getEquipmentDetail(equipmentId.value).then((r) => r.data.data),
})

const { data: timeSlots, isLoading: slotsLoading, isError: slotsError } = useQuery<TimeSlot[]>({
  queryKey: ['time-slots', equipmentId, dateStr],
  queryFn: () => getTimeSlots(equipmentId.value, dateStr.value).then((r) => r.data.data),
})

const loading = computed(() => equipLoading.value || slotsLoading.value)
const hasError = computed(() => equipError.value || slotsError.value)

function toMinutes(time: string): number {
  const [h, m] = time.split(':').map(Number)
  return h * 60 + m
}

function parseSlotKey(key: string) {
  const parts = key.split('-')
  return { start: parts[0], end: parts[1], startMin: toMinutes(parts[0]), endMin: toMinutes(parts[1]) }
}

const selectedTimeRange = computed(() => {
  if (selectedSlots.value.length === 0) return null
  const parsed = selectedSlots.value.map(parseSlotKey).sort((a, b) => a.startMin - b.startMin)
  for (let i = 1; i < parsed.length; i++) {
    if (parsed[i - 1].endMin !== parsed[i].startMin) return null
  }
  return { start: parsed[0].start, end: parsed[parsed.length - 1].end }
})

const hasGapSelection = computed(() => selectedSlots.value.length > 1 && !selectedTimeRange.value)

function handleDateChange(value: number) {
  selectedDate.value = value
  selectedSlots.value = []
}

function isDateDisabled(ts: number): boolean {
  const current = new Date(ts)
  current.setHours(0, 0, 0, 0)
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return current.getTime() < today.getTime()
}

async function handleSubmit() {
  if (selectedSlots.value.length === 0) {
    message.warning(RESERVATION_CALENDAR_TEXT.selectTimeSlotWarning)
    return
  }
  if (!selectedTimeRange.value) {
    message.error(RESERVATION_CALENDAR_TEXT.selectContinuousSlotError)
    return
  }
  router.push({
    path: '/reservation/submit',
    query: {
      equipmentId: String(equipmentId.value),
      date: dateStr.value,
      startTime: selectedTimeRange.value.start,
      endTime: selectedTimeRange.value.end,
    },
  })
}
</script>

<template>
  <div class="space-y-5 max-w-4xl mx-auto">
    <button
      class="inline-flex items-center gap-1.5 text-sm font-medium text-nb-secondary hover:text-primary bg-surface border border-nb px-3.5 py-1.5 rounded-lg transition-colors cursor-pointer"
      @click="router.back()"
    >
      <NIcon size="16"><ArrowBackOutline /></NIcon>
      {{ RESERVATION_CALENDAR_TEXT.back }}
    </button>

    <NSpin :show="loading">
      <NResult
        v-if="hasError"
        status="error"
        :title="RESERVATION_CALENDAR_TEXT.loadFailedTitle"
        :description="RESERVATION_CALENDAR_TEXT.loadFailedDescription"
      />
      <template v-else-if="equipment">
        <div class="nb-card p-6">
          <div class="flex items-center justify-between gap-4 flex-wrap">
            <div>
              <h1 class="text-xl font-semibold text-nb">{{ RESERVATION_CALENDAR_TEXT.titlePrefix }}{{ equipment.name }}</h1>
              <p class="text-sm text-nb-secondary mt-1">{{ equipment.model }} · {{ equipment.labName }}</p>
            </div>
            <StatusBadge :status="equipment.status" />
          </div>
        </div>

        <div class="nb-card p-6 mt-5">
          <h2 class="text-base font-semibold text-nb mb-4">{{ RESERVATION_CALENDAR_TEXT.selectDateAndSlotTitle }}</h2>
          <div class="space-y-5">
            <NDatePicker
              :value="selectedDate"
              type="date"
              :is-date-disabled="isDateDisabled"
              class="max-w-xs"
              @update:value="handleDateChange"
            />

            <TimeSlotGrid
              :slots="timeSlots ?? []"
              :selected-slots="selectedSlots"
              @update:selected-slots="selectedSlots = $event"
            />
            <p
              v-if="hasGapSelection"
              class="text-xs font-medium text-rose-600 dark:text-rose-300 border border-rose-200 dark:border-rose-500/30 bg-rose-50 dark:bg-rose-500/10 px-3.5 py-2 rounded-lg"
            >
              {{ RESERVATION_CALENDAR_TEXT.continuousSlotHint }}
            </p>

            <div
              v-if="selectedTimeRange"
              class="bg-teal-50/70 dark:bg-teal-500/10 border border-teal-200 dark:border-teal-500/30 p-4 rounded-xl flex items-center justify-between gap-4"
            >
              <div>
                <p class="text-xs font-medium text-nb-secondary">{{ RESERVATION_CALENDAR_TEXT.selectedSlotLabel }}</p>
                <p class="text-base font-semibold text-primary tabular-nums mt-0.5">
                  {{ dateStr }} {{ selectedTimeRange.start }} - {{ selectedTimeRange.end }}
                </p>
              </div>
              <NButton class="hidden md:inline-flex" type="primary" @click="handleSubmit">
                {{ RESERVATION_CALENDAR_TEXT.nextStepButton }}
              </NButton>
            </div>
          </div>
        </div>

        <div
          v-if="selectedTimeRange"
          class="fixed bottom-[64px] left-0 w-full bg-surface/95 backdrop-blur border-t border-nb p-3.5 z-50 md:hidden safe-area-pb"
        >
          <NButton type="primary" block @click="handleSubmit">
            {{ RESERVATION_CALENDAR_TEXT.nextStepButton }}
          </NButton>
        </div>
      </template>
    </NSpin>
  </div>
</template>
