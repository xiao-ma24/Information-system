<script setup lang="ts">
import { computed } from 'vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import type { Equipment } from '@/api/types/equipment'
import { useDictStore } from '@/stores/dict'

const props = withDefaults(
  defineProps<{
    equipment: Equipment
    allowBooking?: boolean
  }>(),
  {
    allowBooking: true,
  },
)

const emit = defineEmits<{
  book: [id: number]
  detail: [id: number]
}>()

const dictStore = useDictStore()
const canBook = computed(() => props.allowBooking)
const categoryLabel = computed(() => dictStore.getDictLabel('equipmentCategory', props.equipment.category))

const categoryColorMap: Record<string, string> = {
  optical: 'bg-indigo-50 text-indigo-700 dark:bg-indigo-500/15 dark:text-indigo-300',
  electronic: 'bg-sky-50 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300',
  chemical: 'bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300',
  mechanical: 'bg-slate-100 text-slate-700 dark:bg-slate-500/15 dark:text-slate-300',
  computing: 'bg-teal-50 text-teal-700 dark:bg-teal-500/15 dark:text-teal-300',
}

const placeholderBg = computed(() => {
  const map: Record<string, string> = {
    optical: 'bg-gradient-to-br from-indigo-50 to-slate-100 dark:from-indigo-950/40 dark:to-zinc-900',
    electronic: 'bg-gradient-to-br from-sky-50 to-slate-100 dark:from-sky-950/40 dark:to-zinc-900',
    chemical: 'bg-gradient-to-br from-amber-50 to-slate-100 dark:from-amber-950/40 dark:to-zinc-900',
    mechanical: 'bg-gradient-to-br from-slate-100 to-zinc-100 dark:from-slate-900 dark:to-zinc-900',
    computing: 'bg-gradient-to-br from-teal-50 to-slate-100 dark:from-teal-950/40 dark:to-zinc-900',
  }
  return map[props.equipment.category] ?? 'bg-gradient-to-br from-teal-50 to-slate-100 dark:from-teal-950/40 dark:to-zinc-900'
})

const categoryColor = computed(
  () => categoryColorMap[props.equipment.category] ?? 'bg-teal-50 text-teal-700 dark:bg-teal-500/15 dark:text-teal-300',
)
</script>

<template>
  <div
    class="nb-card overflow-hidden cursor-pointer flex flex-col group"
    @click="emit('detail', equipment.id)"
  >
    <!-- Image area -->
    <div class="aspect-[4/3] overflow-hidden relative border-b border-nb bg-surface-alt">
      <img
        v-if="equipment.image"
        :src="equipment.image"
        :alt="equipment.name"
        class="w-full h-full object-cover group-hover:scale-[1.03] transition-transform duration-300"
      />
      <div
        v-else
        class="w-full h-full flex items-center justify-center"
        :class="placeholderBg"
      >
        <svg
          xmlns="http://www.w3.org/2000/svg"
          width="44"
          height="44"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.5"
          class="text-teal-600/35 dark:text-teal-400/30"
        >
          <rect x="2" y="6" width="20" height="12" rx="2" />
          <circle cx="12" cy="12" r="3" />
        </svg>
      </div>

      <div v-if="equipment.replacementAlert" class="absolute top-3 left-3">
        <span
          class="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium shadow-xs"
          :class="
            (equipment.daysUntilReplacement ?? 0) < 0
              ? 'bg-rose-600 text-white'
              : 'bg-amber-500 text-white'
          "
        >
          {{ (equipment.daysUntilReplacement ?? 0) < 0 ? '超期需更换' : '临期更换' }}
        </span>
      </div>

      <div class="absolute top-3 right-3">
        <StatusBadge :status="equipment.status" />
      </div>
    </div>

    <!-- Content -->
    <div class="p-4 flex-1 flex flex-col justify-between space-y-3">
      <div class="space-y-1.5">
        <div class="flex items-center justify-between gap-2">
          <h3 class="text-[15px] font-semibold text-nb truncate">{{ equipment.name }}</h3>
        </div>
        <p class="text-xs text-nb-secondary truncate tabular-nums">
          <span class="font-medium text-primary">{{ equipment.serialNumber }}</span>
          <template v-if="equipment.model"> · {{ equipment.model }}</template>
        </p>

        <div class="flex items-center gap-2 pt-1 flex-wrap">
          <span class="category-tag px-2 py-0.5 rounded-md text-xs font-medium" :class="categoryColor">
            {{ categoryLabel }}
          </span>
          <span v-if="equipment.department" class="text-xs text-nb-secondary truncate">{{ equipment.department }}</span>
          <span class="text-xs text-nb-muted truncate">{{ equipment.labName || '待分配池' }}</span>
        </div>
      </div>

      <div class="pt-3 border-t border-nb flex items-center justify-center">
        <button
          class="bg-surface-alt hover:bg-zinc-200/70 dark:hover:bg-zinc-700/70 text-nb border border-nb rounded-lg px-4 py-2 text-sm font-medium w-full transition-colors cursor-pointer"
          @click.stop="emit('detail', equipment.id)"
        >
          {{ canBook ? '查看详情' : '管理设备' }}
        </button>
      </div>
    </div>
  </div>
</template>
