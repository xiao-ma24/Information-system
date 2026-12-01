<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { NButton, NIcon, NModal } from 'naive-ui'
import { ChevronForwardOutline, TimeOutline } from '@vicons/ionicons5'
import type { EquipmentRealtimeStatus } from '@/api/types/usage'

export interface EquipmentStatusMeta {
  serialNumber?: string
  model?: string
  department?: string
  labName?: string
}

interface StatusGroup {
  name: string
  units: EquipmentRealtimeStatus[]
  totalCount: number
  availableCount: number
  inUseCount: number
  maintenanceCount: number
  scrappedCount: number
  primaryStatus: string
}

const props = defineProps<{
  items: EquipmentRealtimeStatus[]
  equipmentMeta?: Record<number, EquipmentStatusMeta>
}>()

const route = useRoute()
const router = useRouter()
const pathPrefix = computed(() => (route.path.startsWith('/admin') ? '/admin' : ''))

const statusConfig: Record<
  string,
  {
    dot: string
    text: string
    accent: string
    bg: string
    label: string
  }
> = {
  available: {
    dot: 'bg-emerald-500',
    text: 'text-emerald-700 dark:text-emerald-300',
    accent: 'bg-emerald-500',
    bg: 'bg-surface',
    label: '空闲',
  },
  'in-use': {
    dot: 'bg-[#0D9488]',
    text: 'text-[#0D9488] dark:text-[#2DD4BF]',
    accent: 'bg-[#0D9488]',
    bg: 'bg-teal-50/40 dark:bg-teal-500/5',
    label: '使用中',
  },
  locked: {
    dot: 'bg-amber-500',
    text: 'text-amber-700 dark:text-amber-300',
    accent: 'bg-amber-500',
    bg: 'bg-amber-50/30 dark:bg-amber-500/5',
    label: '已锁定',
  },
  maintenance: {
    dot: 'bg-amber-500',
    text: 'text-amber-700 dark:text-amber-300',
    accent: 'bg-amber-500',
    bg: 'bg-amber-50/30 dark:bg-amber-500/5',
    label: '维护中',
  },
  scrapped: {
    dot: 'bg-slate-400',
    text: 'text-slate-500 dark:text-slate-400',
    accent: 'bg-slate-400',
    bg: 'bg-surface-alt/60',
    label: '已报废',
  },
}

function getConfig(status: string) {
  return statusConfig[status] ?? statusConfig.scrapped
}

function getMeta(equipmentId: number): EquipmentStatusMeta {
  return props.equipmentMeta?.[equipmentId] ?? {}
}

function getEntryDelay(index: number): string {
  return `${Math.min(index, 20) * 30}ms`
}

const groupedItems = computed<StatusGroup[]>(() => {
  const map = new Map<string, EquipmentRealtimeStatus[]>()
  for (const item of props.items) {
    const key = (item.equipmentName || '未命名设备').trim()
    const list = map.get(key)
    if (list) {
      list.push(item)
    } else {
      map.set(key, [item])
    }
  }
  return Array.from(map.entries()).map(([name, units]) => {
    const sorted = [...units].sort((a, b) =>
      (getMeta(a.equipmentId).serialNumber || String(a.equipmentId)).localeCompare(
        getMeta(b.equipmentId).serialNumber || String(b.equipmentId),
      ),
    )
    const availableCount = sorted.filter((u) => u.status === 'available').length
    const inUseCount = sorted.filter((u) => u.status === 'in-use').length
    const maintenanceCount = sorted.filter((u) => u.status === 'maintenance' || u.status === 'locked').length
    const scrappedCount = sorted.filter((u) => u.status === 'scrapped').length
    const primaryStatus =
      maintenanceCount > 0
        ? 'maintenance'
        : inUseCount > 0
          ? 'in-use'
          : availableCount > 0
            ? 'available'
            : 'scrapped'
    return {
      name,
      units: sorted,
      totalCount: sorted.length,
      availableCount,
      inUseCount,
      maintenanceCount,
      scrappedCount,
      primaryStatus,
    }
  })
})

function buildGroupStatusText(group: StatusGroup): string {
  if (group.totalCount === 1) {
    return getConfig(group.units[0].status).label
  }
  const parts: string[] = []
  if (group.availableCount > 0) parts.push(`空闲 ${group.availableCount}`)
  if (group.inUseCount > 0) parts.push(`使用中 ${group.inUseCount}`)
  if (group.maintenanceCount > 0) parts.push(`维护中 ${group.maintenanceCount}`)
  if (group.scrappedCount > 0) parts.push(`报废 ${group.scrappedCount}`)
  return parts.join(' · ')
}

const detailOpen = ref(false)
const activeGroupName = ref<string | null>(null)
const activeGroup = computed<StatusGroup | null>(() =>
  activeGroupName.value ? groupedItems.value.find((g) => g.name === activeGroupName.value) ?? null : null,
)

function openGroupDetail(group: StatusGroup) {
  activeGroupName.value = group.name
  detailOpen.value = true
}

function goEquipmentDetail(equipmentId: number) {
  detailOpen.value = false
  router.push(`${pathPrefix.value}/equipment/${equipmentId}`)
}
</script>

<template>
  <div>
    <TransitionGroup
      name="grid-item"
      tag="div"
      class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5 gap-4"
    >
      <div
        v-for="(group, index) in groupedItems"
        :key="group.name"
        data-e2e="hover-card"
        class="nb-card p-4 cursor-pointer flex flex-col justify-between hover:border-teal-500/40 transition-colors"
        :class="getConfig(group.primaryStatus).bg"
        :style="{ animationDelay: getEntryDelay(index) }"
        @click="openGroupDetail(group)"
      >
        <div>
          <div class="flex items-center justify-between gap-2 mb-2">
            <div class="flex items-center gap-1.5 min-w-0">
              <span class="relative flex h-2.5 w-2.5 shrink-0">
                <span
                  v-if="group.primaryStatus === 'available'"
                  class="animate-ping absolute inline-flex h-full w-full rounded-full opacity-75"
                  :class="getConfig(group.primaryStatus).dot"
                />
                <span
                  class="relative inline-flex h-2.5 w-2.5 rounded-full"
                  :class="getConfig(group.primaryStatus).dot"
                />
              </span>
              <span class="text-xs font-medium truncate" :class="getConfig(group.primaryStatus).text">
                {{ buildGroupStatusText(group) }}
              </span>
            </div>
            <span
              v-if="group.totalCount > 1"
              class="px-1.5 py-0.5 rounded-full bg-surface-alt border border-nb text-[11px] font-semibold text-nb tabular-nums shrink-0"
            >
              共 {{ group.totalCount }} 台
            </span>
          </div>

          <h4 class="text-sm font-semibold text-nb truncate mb-1.5">
            {{ group.name }}
          </h4>

          <p
            v-if="group.totalCount === 1 && getMeta(group.units[0].equipmentId).serialNumber"
            class="text-[11px] font-mono text-nb-muted truncate"
          >
            {{ getMeta(group.units[0].equipmentId).serialNumber }}
          </p>
          <p v-else-if="group.totalCount > 1" class="text-[11px] text-primary flex items-center gap-0.5">
            <span>点击查看各台编号与状态</span>
            <NIcon :size="12"><ChevronForwardOutline /></NIcon>
          </p>

          <div
            v-if="group.totalCount === 1 && group.units[0].currentUser"
            class="mt-1.5 text-xs text-nb-secondary truncate"
          >
            使用人：{{ group.units[0].currentUser }}
          </div>
          <div
            v-if="group.totalCount === 1 && group.units[0].estimatedEndTime"
            class="flex items-center gap-1 text-xs text-nb-muted tabular-nums mt-0.5"
          >
            <NIcon :size="12"><TimeOutline /></NIcon>
            <span>预计 {{ group.units[0].estimatedEndTime }} 结束</span>
          </div>
        </div>

        <div class="mt-3 pt-2">
          <div class="h-1.5 rounded-full overflow-hidden flex bg-surface-alt">
            <div
              v-if="group.availableCount > 0"
              class="bg-emerald-500 h-full"
              :style="{ width: `${(group.availableCount / group.totalCount) * 100}%` }"
            />
            <div
              v-if="group.inUseCount > 0"
              class="bg-[#0D9488] h-full"
              :style="{ width: `${(group.inUseCount / group.totalCount) * 100}%` }"
            />
            <div
              v-if="group.maintenanceCount > 0"
              class="bg-amber-500 h-full"
              :style="{ width: `${(group.maintenanceCount / group.totalCount) * 100}%` }"
            />
            <div
              v-if="group.scrappedCount > 0"
              class="bg-slate-400 h-full"
              :style="{ width: `${(group.scrappedCount / group.totalCount) * 100}%` }"
            />
          </div>
        </div>
      </div>
    </TransitionGroup>

    <NModal
      v-model:show="detailOpen"
      preset="card"
      :title="activeGroup ? `${activeGroup.name} · 具体设备实时状态（共 ${activeGroup.totalCount} 台）` : '设备实时状态明细'"
      class="max-w-2xl"
    >
      <div v-if="activeGroup" class="space-y-2.5">
        <div
          v-for="unit in activeGroup.units"
          :key="unit.equipmentId"
          class="rounded-xl border border-nb bg-surface px-4 py-3 flex items-center justify-between gap-3 flex-wrap"
        >
          <div class="space-y-1 min-w-0">
            <div class="flex items-center gap-2 flex-wrap">
              <span class="font-mono text-xs font-semibold px-2 py-0.5 rounded bg-surface-alt border border-nb text-nb">
                {{ getMeta(unit.equipmentId).serialNumber || `#${unit.equipmentId}` }}
              </span>
              <span
                class="inline-flex items-center gap-1.5 text-xs font-medium"
                :class="getConfig(unit.status).text"
              >
                <span class="w-2 h-2 rounded-full" :class="getConfig(unit.status).dot" />
                {{ getConfig(unit.status).label }}
              </span>
              <span v-if="getMeta(unit.equipmentId).model" class="text-xs text-nb-muted truncate">
                {{ getMeta(unit.equipmentId).model }}
              </span>
            </div>
            <div class="text-xs text-nb-secondary flex items-center gap-2 flex-wrap">
              <span>{{ getMeta(unit.equipmentId).department || '未设置学院' }}</span>
              <span class="text-nb-muted">·</span>
              <span>{{ getMeta(unit.equipmentId).labName || unit.labName || '待分配池' }}</span>
              <template v-if="unit.currentUser">
                <span class="text-nb-muted">·</span>
                <span>当前使用人：{{ unit.currentUser }}</span>
              </template>
              <template v-if="unit.estimatedEndTime">
                <span class="text-nb-muted">·</span>
                <span class="tabular-nums">预计 {{ unit.estimatedEndTime }} 结束</span>
              </template>
            </div>
          </div>

          <NButton size="tiny" secondary type="primary" @click="goEquipmentDetail(unit.equipmentId)">
            查看档案
          </NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
