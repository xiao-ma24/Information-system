<script setup lang="ts">
import { computed } from 'vue'

type EquipmentStatus = 'available' | 'in-use' | 'maintenance' | 'scrapped'

const props = defineProps<{
  status: EquipmentStatus
}>()

const statusMap: Record<EquipmentStatus, { text: string; pulse: boolean; badgeCls: string; dotCls: string }> = {
  available: {
    text: '空闲可用',
    pulse: true,
    badgeCls: 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-500/15 dark:text-emerald-300 dark:border-emerald-500/30',
    dotCls: 'bg-emerald-500',
  },
  'in-use': {
    text: '使用中',
    pulse: false,
    badgeCls: 'bg-teal-50 text-teal-700 border-teal-200 dark:bg-teal-500/15 dark:text-teal-300 dark:border-teal-500/30',
    dotCls: 'bg-teal-500',
  },
  maintenance: {
    text: '维护中',
    pulse: false,
    badgeCls: 'bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-500/15 dark:text-amber-300 dark:border-amber-500/30',
    dotCls: 'bg-amber-500',
  },
  scrapped: {
    text: '已报废',
    pulse: false,
    badgeCls: 'bg-slate-100 text-slate-600 border-slate-200 dark:bg-slate-500/15 dark:text-slate-300 dark:border-slate-500/30',
    dotCls: 'bg-slate-400',
  },
}

const config = computed(() => statusMap[props.status] ?? statusMap.scrapped)
</script>

<template>
  <span
    class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full border font-medium text-xs backdrop-blur-xs"
    :class="config.badgeCls"
  >
    <span class="relative flex h-2 w-2">
      <span
        v-if="config.pulse"
        class="animate-ping absolute inline-flex h-full w-full rounded-full opacity-75"
        :class="config.dotCls"
      />
      <span class="relative inline-flex h-2 w-2 rounded-full" :class="config.dotCls" />
    </span>
    {{ config.text }}
  </span>
</template>
