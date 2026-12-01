<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { NIcon, NSelect, NSpin, NSwitch } from 'naive-ui'
import {
  BuildOutline,
  CheckmarkCircleOutline,
  CloseCircleOutline,
  HardwareChipOutline,
  PulseOutline,
  RefreshOutline,
} from '@vicons/ionicons5'
import { getEquipmentList } from '@/api/modules/equipment'
import { getLabList } from '@/api/modules/lab'
import { getRealtimeStatus } from '@/api/modules/usage'
import type { Equipment } from '@/api/types/equipment'
import type { Lab } from '@/api/types/lab'
import type { EquipmentRealtimeStatus } from '@/api/types/usage'
import EquipmentStatusGrid, { type EquipmentStatusMeta } from '@/components/equipment/EquipmentStatusGrid.vue'
import { useRealtime } from '@/composables/useRealtime'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { DEPARTMENT_OPTIONS } from '@/constants/department'

const loading = ref(true)
const statusList = ref<EquipmentRealtimeStatus[]>([])
const selectedDepartment = ref<string | null>(null)
const selectedLab = ref<number | null>(null)
const onlyWithEquipment = ref(true)
const labList = ref<Lab[]>([])
const equipmentMetaMap = ref<Record<number, EquipmentStatusMeta>>({})

const sseUrl = `${import.meta.env.VITE_API_BASE_URL}/usage/realtime/stream`
const { connected, data: sseData, disconnect } = useRealtime(sseUrl)

let pollTimer: ReturnType<typeof setInterval> | null = null

function startPolling() {
  if (pollTimer) return
  pollTimer = setInterval(fetchData, 15000)
}

function stopPolling() {
  if (!pollTimer) return
  clearInterval(pollTimer)
  pollTimer = null
}

const isRefreshing = ref(false)
const lastUpdateTime = ref('')

function updateTimestamp() {
  const now = new Date()
  const h = String(now.getHours()).padStart(2, '0')
  const m = String(now.getMinutes()).padStart(2, '0')
  const s = String(now.getSeconds()).padStart(2, '0')
  lastUpdateTime.value = `${h}:${m}:${s}`
}

async function fetchData() {
  loading.value = true
  try {
    const { data } = await getRealtimeStatus(selectedLab.value ?? undefined)
    statusList.value = data.data
    updateTimestamp()
  } catch {
    // ignore
  } finally {
    loading.value = false
  }
}

async function handleRefresh() {
  isRefreshing.value = true
  await fetchData()
  setTimeout(() => {
    isRefreshing.value = false
  }, 600)
}

onMounted(async () => {
  try {
    const [labRes, eqRes] = await Promise.all([
      getLabList({ page: 1, size: 200 }),
      typeof getEquipmentList === 'function' ? getEquipmentList({ page: 1, size: 200 }).catch(() => null) : Promise.resolve(null),
    ])
    labList.value = labRes.data.data.records ?? []
    const meta: Record<number, EquipmentStatusMeta> = {}
    for (const eq of (eqRes?.data?.data?.records ?? []) as Equipment[]) {
      meta[eq.id] = {
        serialNumber: eq.serialNumber,
        model: eq.model,
        department: eq.department,
        labName: eq.labName,
      }
    }
    equipmentMetaMap.value = meta
  } catch {
    // ignore
  }
  fetchData()
})

watch(
  connected,
  (isConnected) => {
    if (isConnected) {
      stopPolling()
    } else {
      startPolling()
    }
  },
  { immediate: true },
)

watch(sseData, (newData) => {
  if (newData && Array.isArray(newData)) {
    statusList.value = newData as EquipmentRealtimeStatus[]
    updateTimestamp()
  }
})

onUnmounted(() => {
  stopPolling()
  disconnect()
})

const labOptions = computed(() =>
  labList.value
    .filter((l) => {
      if (selectedDepartment.value && l.department !== selectedDepartment.value) return false
      if (onlyWithEquipment.value && (l.equipmentCount ?? 0) <= 0) return false
      return true
    })
    .map((l) => ({
      label: `${l.labCode ? `[${l.labCode}] ` : ''}${l.name}（${l.equipmentCount ?? 0}台）`,
      value: l.id,
    })),
)

const filteredStatusList = computed(() => {
  if (!selectedDepartment.value || selectedLab.value !== null) return statusList.value
  const allowedLabIds = new Set(
    labList.value.filter((l) => l.department === selectedDepartment.value).map((l) => l.id),
  )
  return statusList.value.filter((item) => {
    const labId = (item as unknown as { labId?: number }).labId
    if (labId != null) return allowedLabIds.has(labId)
    const labNames = new Set(
      labList.value.filter((l) => l.department === selectedDepartment.value).map((l) => l.name),
    )
    return item.labName ? labNames.has(item.labName) : true
  })
})

function handleDepartmentChange(dept: string | null) {
  selectedDepartment.value = dept
  if (selectedLab.value !== null) {
    selectedLab.value = null
    fetchData()
  }
}

function handleLabFilter(labId: number | null) {
  selectedLab.value = labId
  fetchData()
}

const statusSummary = computed(() => {
  const list = filteredStatusList.value
  return {
    available: list.filter((i) => i.status === 'available').length,
    inUse: list.filter((i) => i.status === 'in-use').length,
    maintenance: list.filter((i) => i.status === 'maintenance' || i.status === 'locked').length,
    total: list.length,
  }
})

const RING_CIRCUMFERENCE = 2 * Math.PI * 42

function getDashOffset(count: number, total: number): number {
  if (total === 0) return RING_CIRCUMFERENCE
  return RING_CIRCUMFERENCE * (1 - count / total)
}

const ringCards = computed(() => {
  const s = statusSummary.value
  return [
    {
      label: '设备总数',
      count: s.total,
      percent: 100,
      color: '#0284C7',
      iconCls: 'bg-sky-50 text-sky-600 dark:bg-sky-500/15 dark:text-sky-300',
      icon: HardwareChipOutline,
      dashOffset: 0,
    },
    {
      label: '空闲可用',
      count: s.available,
      percent: s.total ? Math.round((s.available / s.total) * 100) : 0,
      color: '#10B981',
      iconCls: 'bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-300',
      icon: CheckmarkCircleOutline,
      dashOffset: getDashOffset(s.available, s.total),
    },
    {
      label: '使用中',
      count: s.inUse,
      percent: s.total ? Math.round((s.inUse / s.total) * 100) : 0,
      color: '#0D9488',
      iconCls: 'bg-teal-50 text-primary dark:bg-teal-500/15',
      icon: CloseCircleOutline,
      dashOffset: getDashOffset(s.inUse, s.total),
    },
    {
      label: '维护/锁定',
      count: s.maintenance,
      percent: s.total ? Math.round((s.maintenance / s.total) * 100) : 0,
      color: '#F59E0B',
      iconCls: 'bg-amber-50 text-amber-600 dark:bg-amber-500/15 dark:text-amber-300',
      icon: BuildOutline,
      dashOffset: getDashOffset(s.maintenance, s.total),
    },
  ]
})

useScrollAnimation()
</script>

<template>
  <div class="space-y-6">
    <!-- Header -->
    <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
      <h1 class="text-xl lg:text-2xl font-semibold tracking-tight text-nb">
        设备状态
      </h1>

      <div class="flex items-center gap-3 flex-wrap">
        <NSelect
          :value="selectedDepartment"
          :options="DEPARTMENT_OPTIONS as unknown as Array<{ label: string; value: string }>"
          placeholder="全部学院"
          clearable
          :consistent-menu-width="false"
          :style="{ width: '196px' }"
          @update:value="handleDepartmentChange"
        />
        <NSelect
          :value="selectedLab"
          :options="labOptions"
          placeholder="全部实验室（可输入名称或编号搜索）"
          filterable
          clearable
          :consistent-menu-width="false"
          :style="{ width: '280px' }"
          @update:value="handleLabFilter"
        />
        <label class="inline-flex items-center gap-2 text-xs text-nb-secondary whitespace-nowrap">
          <NSwitch v-model:value="onlyWithEquipment" size="small" />
          <span>仅看有设备实验室</span>
        </label>
      </div>
    </div>

    <!-- Statistics Ring Cards -->
    <div class="grid grid-cols-2 lg:grid-cols-4 gap-4">
      <div
        v-for="card in ringCards"
        :key="card.label"
        data-e2e="hover-card"
        class="nb-card p-5"
      >
        <div class="relative flex justify-center mb-3.5">
          <svg viewBox="0 0 100 100" class="w-22 h-22 -rotate-90">
            <circle cx="50" cy="50" r="42" fill="none" stroke="var(--nb-border)" stroke-width="7" />
            <circle
              cx="50"
              cy="50"
              r="42"
              fill="none"
              :stroke="card.color"
              stroke-width="7"
              stroke-linecap="round"
              :stroke-dasharray="RING_CIRCUMFERENCE"
              :stroke-dashoffset="card.dashOffset"
              style="transition: stroke-dashoffset 0.8s ease"
            />
          </svg>
          <div class="absolute inset-0 flex flex-col items-center justify-center">
            <span class="text-xl font-semibold text-nb tabular-nums">{{ card.count }}</span>
            <span class="text-[10px] text-nb-muted tabular-nums">{{ card.percent }}%</span>
          </div>
        </div>

        <div class="flex items-center gap-2.5">
          <div class="w-8 h-8 rounded-lg flex items-center justify-center" :class="card.iconCls">
            <NIcon :component="card.icon" :size="16" />
          </div>
          <span class="text-xs font-medium text-nb">{{ card.label }}</span>
        </div>
      </div>
    </div>

    <!-- Connection Status Bar -->
    <div class="nb-card px-5 py-3 flex items-center justify-between">
      <div class="flex items-center gap-2.5">
        <span
          class="w-2.5 h-2.5 rounded-full"
          :class="connected ? 'bg-emerald-500 animate-pulse' : 'bg-amber-500'"
        />
        <span class="text-xs font-medium text-nb">
          {{ connected ? '实时推送连接正常' : '定时轮询同步模式' }}
        </span>
      </div>
      <div class="flex items-center gap-3">
        <span v-if="lastUpdateTime" class="text-xs text-nb-muted tabular-nums">
          最后更新 {{ lastUpdateTime }}
        </span>
        <button
          class="w-8 h-8 rounded-lg border border-nb flex items-center justify-center bg-surface hover:bg-surface-alt transition-colors cursor-pointer"
          :class="{ 'animate-spin': isRefreshing }"
          @click="handleRefresh"
        >
          <NIcon :size="15" class="text-nb-secondary"><RefreshOutline /></NIcon>
        </button>
      </div>
    </div>

    <!-- Equipment Status Grid -->
    <NSpin :show="loading">
      <div>
        <EquipmentStatusGrid
          v-if="filteredStatusList.length"
          :items="filteredStatusList"
          :equipment-meta="equipmentMetaMap"
        />
      </div>

      <div v-if="!loading && !filteredStatusList.length" class="nb-card py-16 flex flex-col items-center">
        <div class="w-14 h-14 rounded-2xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
          <NIcon :size="28"><PulseOutline /></NIcon>
        </div>
        <p class="text-sm font-medium text-nb mb-1">暂无设备数据</p>
        <p class="text-xs text-nb-muted">当前没有设备状态信息，请检查设备是否已录入系统</p>
      </div>
    </NSpin>
  </div>
</template>
