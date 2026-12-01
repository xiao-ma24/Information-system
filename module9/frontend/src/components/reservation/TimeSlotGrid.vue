<script setup lang="ts">
import type { TimeSlot } from '@/api/types/reservation'
import { RESERVATION_SLOT_LEGEND_TEXT } from '@/constants/reservation'

const props = defineProps<{
  slots: TimeSlot[]
  selectedSlots: string[]
}>()

const emit = defineEmits<{
  'update:selectedSlots': [value: string[]]
}>()

function slotKey(slot: TimeSlot) {
  return `${slot.startTime}-${slot.endTime}`
}

function isSelected(slot: TimeSlot) {
  return props.selectedSlots.includes(slotKey(slot))
}

function toggleSlot(slot: TimeSlot) {
  if (!slot.available) return
  const key = slotKey(slot)
  const current = [...props.selectedSlots]
  const idx = current.indexOf(key)
  if (idx >= 0) {
    current.splice(idx, 1)
  } else {
    current.push(key)
  }
  emit('update:selectedSlots', current)
}

function slotClass(slot: TimeSlot) {
  if (!slot.available) {
    return 'bg-surface-alt text-nb-muted cursor-not-allowed border border-nb opacity-70'
  }
  if (isSelected(slot)) {
    return 'bg-[#0D9488] text-white border border-[#0D9488] shadow-xs cursor-pointer'
  }
  return 'bg-surface text-nb border border-nb hover:border-[#0D9488] hover:text-[#0D9488] cursor-pointer transition-colors'
}
</script>

<template>
  <div class="space-y-3">
    <div class="flex items-center gap-4 text-nb-secondary text-xs">
      <span class="flex items-center gap-1.5">
        <span class="w-3.5 h-3.5 rounded bg-surface border border-nb" />
        {{ RESERVATION_SLOT_LEGEND_TEXT.available }}
      </span>
      <span class="flex items-center gap-1.5">
        <span class="w-3.5 h-3.5 rounded bg-[#0D9488]" />
        {{ RESERVATION_SLOT_LEGEND_TEXT.selected }}
      </span>
      <span class="flex items-center gap-1.5">
        <span class="w-3.5 h-3.5 rounded bg-surface-alt border border-nb" />
        {{ RESERVATION_SLOT_LEGEND_TEXT.occupied }}
      </span>
    </div>
    <div class="grid grid-cols-3 sm:grid-cols-6 gap-2.5">
      <button
        v-for="slot in slots"
        :key="slotKey(slot)"
        :data-testid="`slot-${slot.startTime}-${slot.endTime}`"
        class="rounded-lg px-2 py-2.5 text-center text-xs font-medium tabular-nums"
        :class="slotClass(slot)"
        :disabled="!slot.available"
        @click="toggleSlot(slot)"
      >
        <div>{{ slot.startTime }}</div>
        <div class="text-[10px] opacity-80">{{ slot.endTime }}</div>
      </button>
    </div>
  </div>
</template>
