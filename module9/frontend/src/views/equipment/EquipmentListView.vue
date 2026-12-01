<script setup lang="ts">
import { computed, reactive } from 'vue'
import { NAlert, NButton, NIcon, NInput, NPagination, NResult, NSelect, NSpin, NSwitch } from 'naive-ui'
import { AddOutline, BusinessOutline, ChevronForwardOutline, HardwareChipOutline, LocationOutline, SearchOutline } from '@vicons/ionicons5'
import { useQuery } from '@tanstack/vue-query'
import { useRoute, useRouter } from 'vue-router'
import { refDebounced } from '@vueuse/core'
import { getDueReplacementEquipments, getEquipmentList } from '@/api/modules/equipment'
import type { Equipment, EquipmentStatus } from '@/api/types/equipment'
import { usePermission } from '@/composables/usePermission'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { DEPARTMENT_OPTIONS } from '@/constants/department'
import { ROLE_ADMIN } from '@/constants/roles'
import { useDictStore } from '@/stores/dict'

useScrollAnimation()

const router = useRouter()
const route = useRoute()
const dictStore = useDictStore()
const { hasRole } = usePermission()
const isAdmin = hasRole(ROLE_ADMIN)

const query = reactive({
  keyword: '',
  category: null as string | null,
  department: null as string | null,
  status: null as EquipmentStatus | null,
  dueOnly: false,
  page: 1,
  size: 12,
})

const keywordRef = computed(() => query.keyword)
const debouncedKeyword = refDebounced(keywordRef, 300)

const queryParams = computed(() => ({
  keyword: debouncedKeyword.value || undefined,
  category: query.category ?? undefined,
  status: query.status ?? undefined,
  labId: route.query.labId ? Number(route.query.labId) : undefined,
  page: 1,
  size: 100,
}))

const { data: pageData, isLoading: loadingList, isError } = useQuery({
  queryKey: ['equipment', 'list', queryParams],
  queryFn: () => getEquipmentList(queryParams.value).then((r) => r.data.data),
  placeholderData: (prev) => prev,
})

const { data: dueData, isLoading: loadingDue } = useQuery({
  queryKey: ['equipment', 'due-replacements'],
  queryFn: () =>
    typeof getDueReplacementEquipments === 'function'
      ? getDueReplacementEquipments().then((r) => r.data.data)
      : Promise.resolve([] as Equipment[]),
  enabled: computed(() => isAdmin),
})

const dueEquipments = computed<Equipment[]>(() => (Array.isArray(dueData.value) ? dueData.value : []))
const dueCount = computed(() => dueEquipments.value.length)

const filteredDueEquipments = computed<Equipment[]>(() => {
  let list = dueEquipments.value
  if (debouncedKeyword.value) {
    const kw = debouncedKeyword.value.toLowerCase()
    list = list.filter(
      (e) =>
        e.name.toLowerCase().includes(kw) ||
        e.model?.toLowerCase().includes(kw) ||
        e.serialNumber?.toLowerCase().includes(kw),
    )
  }
  if (query.category) {
    const catLabel = dictStore.getDictLabel('equipmentCategory', query.category)
    list = list.filter((e) => e.category === query.category || e.category === catLabel)
  }
  if (query.department) {
    list = list.filter((e) => e.department === query.department)
  }
  if (query.status) {
    list = list.filter((e) => e.status === query.status)
  }
  return list
})

const filteredNormalEquipments = computed<Equipment[]>(() => {
  const records = pageData.value?.records ?? []
  if (!query.department) return records
  return records.filter((e) => e.department === query.department)
})

interface EquipmentGroup {
  key: string
  representative: Equipment
  units: Equipment[]
  totalCount: number
  availableCount: number
  inUseCount: number
  maintenanceCount: number
  scrappedCount: number
  departments: string[]
  labNames: string[]
  hasReplacementAlert: boolean
}

const loading = computed(() => (query.dueOnly ? loadingDue.value : loadingList.value))
const filteredUnits = computed<Equipment[]>(() =>
  query.dueOnly ? filteredDueEquipments.value : filteredNormalEquipments.value,
)

const groupedEquipments = computed<EquipmentGroup[]>(() => {
  const map = new Map<string, Equipment[]>()
  for (const item of filteredUnits.value) {
    const key = `${item.name.trim()}__${(item.model ?? '').trim()}`
    const bucket = map.get(key)
    if (bucket) {
      bucket.push(item)
    } else {
      map.set(key, [item])
    }
  }
  return Array.from(map.entries()).map(([key, units]) => {
    const sorted = [...units].sort((a, b) => (a.serialNumber || '').localeCompare(b.serialNumber || ''))
    const representative = sorted.find((u) => u.status === 'available') ?? sorted[0]
    const departments = Array.from(new Set(sorted.map((u) => u.department?.trim()).filter(Boolean) as string[]))
    const labNames = Array.from(new Set(sorted.map((u) => u.labName?.trim()).filter(Boolean) as string[]))
    return {
      key,
      representative,
      units: sorted,
      totalCount: sorted.length,
      availableCount: sorted.filter((u) => u.status === 'available').length,
      inUseCount: sorted.filter((u) => u.status === 'in-use').length,
      maintenanceCount: sorted.filter((u) => u.status === 'maintenance').length,
      scrappedCount: sorted.filter((u) => u.status === 'scrapped').length,
      departments,
      labNames,
      hasReplacementAlert: sorted.some((u) => u.replacementAlert),
    }
  })
})

const pagedGroups = computed<EquipmentGroup[]>(() => {
  const start = (query.page - 1) * query.size
  return groupedEquipments.value.slice(start, start + query.size)
})

const totalGroupCount = computed(() => groupedEquipments.value.length)
const totalUnitCount = computed(() => filteredUnits.value.length)

function formatDepartmentSummary(departments: string[]): string {
  if (!departments.length) return '未设置学院'
  if (departments.length === 1) return departments[0]
  return `${departments[0]} 等 ${departments.length} 个学院`
}

function formatLabSummary(labNames: string[], units: Equipment[]): string {
  const unassignedCount = units.filter((u) => !u.labId).length
  if (!labNames.length) return '待分配池'
  if (labNames.length === 1) {
    return unassignedCount > 0 ? `${labNames[0]}（另 ${unassignedCount} 台待分配）` : labNames[0]
  }
  return `分布于 ${labNames.length} 间实验室`
}

const categoryOptions = dictStore.getDict('equipmentCategory').map((d) => ({
  label: d.label,
  value: d.value as string,
}))

const statusOptions = dictStore.getDict('equipmentStatus').map((d) => ({
  label: d.label,
  value: d.value as string,
}))

const hasActiveFilters = computed(
  () => query.category !== null || query.department !== null || query.status !== null || query.dueOnly || debouncedKeyword.value,
)

function handleSearch() {
  query.page = 1
}

function handleCategoryChip(value: string | null) {
  query.category = value
  query.page = 1
}

function handleDetail(id: number) {
  const prefix = route.path.startsWith('/admin') ? '/admin' : ''
  router.push(`${prefix}/equipment/${id}`)
}
</script>

<template>
  <div class="space-y-6">
    <div class="nb-card p-6 md:p-7 space-y-4">
      <div class="flex items-center justify-between gap-4 flex-wrap">
        <h1 class="text-xl lg:text-2xl font-semibold tracking-tight text-nb">
          {{ isAdmin ? '设备管理' : '实验仪器设备' }}
        </h1>
        <NButton v-if="isAdmin" type="primary" @click="router.push('/admin/equipment/create')">
          <template #icon><NIcon><AddOutline /></NIcon></template>
          添加设备
        </NButton>
      </div>

      <div class="flex flex-wrap items-center gap-3">
        <div class="flex-1 min-w-[220px] max-w-md">
          <NInput
            v-model:value="query.keyword"
            placeholder="搜索设备名称、资产编号或型号..."
            clearable
            @keydown.enter="handleSearch"
          >
            <template #prefix>
              <NIcon class="text-nb-muted"><SearchOutline /></NIcon>
            </template>
          </NInput>
        </div>

        <NSelect
          v-model:value="query.department"
          :options="DEPARTMENT_OPTIONS as unknown as Array<{ label: string; value: string }>"
          placeholder="全部学院"
          clearable
          :consistent-menu-width="false"
          :style="{ width: '196px' }"
          @update:value="handleSearch"
        />

        <NSelect
          v-model:value="query.status"
          :options="statusOptions"
          placeholder="设备状态"
          clearable
          :consistent-menu-width="false"
          :style="{ width: '150px' }"
          @update:value="handleSearch"
        />

        <div v-if="isAdmin" class="flex items-center gap-2 text-sm text-nb-secondary whitespace-nowrap">
          <NSwitch v-model:value="query.dueOnly" @update:value="handleSearch" />
          <span>仅看更换预警</span>
        </div>
      </div>
    </div>

    <NAlert v-if="isAdmin && dueCount > 0" type="warning" :bordered="false">
      <div class="flex items-center justify-between gap-3 flex-wrap">
        <span>
          硬件定期更换预警：当前共有 <strong>{{ dueCount }}</strong> 台设备已达到或临近定期更换年限，请及时核查并办理报废移交。
        </span>
        <NButton size="tiny" secondary type="warning" @click="router.push('/admin/maintenance/updates')">
          前往软硬件更新处理
        </NButton>
      </div>
    </NAlert>

    <div class="flex items-center gap-2 flex-wrap">
      <button
        class="px-3.5 py-1.5 rounded-lg text-sm font-medium transition-colors border cursor-pointer"
        :class="
          query.category === null
            ? 'bg-[#0D9488] text-white border-[#0D9488]'
            : 'bg-surface text-nb-secondary border-nb hover:text-nb hover:border-teal-500/40'
        "
        @click="handleCategoryChip(null)"
      >
        全部类型
      </button>
      <button
        v-for="opt in categoryOptions"
        :key="opt.value"
        class="px-3.5 py-1.5 rounded-lg text-sm font-medium transition-colors border cursor-pointer"
        :class="
          query.category === opt.value
            ? 'bg-[#0D9488] text-white border-[#0D9488]'
            : 'bg-surface text-nb-secondary border-nb hover:text-nb hover:border-teal-500/40'
        "
        @click="handleCategoryChip(opt.value)"
      >
        {{ opt.label }}
      </button>
    </div>

    <div class="text-xs text-nb-muted">
      共 <strong class="text-nb tabular-nums">{{ totalGroupCount }}</strong> 类设备，合计
      <strong class="text-nb tabular-nums">{{ totalUnitCount }}</strong> 台
    </div>

    <NSpin :show="loading">
      <NResult v-if="isError" status="error" title="加载失败" description="无法获取设备列表，请稍后重试" />
      <div v-else-if="pagedGroups.length" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
        <div
          v-for="(group, index) in pagedGroups"
          :key="group.key"
          data-e2e="hover-card"
          class="eq-card nb-card overflow-hidden flex flex-col group cursor-pointer hover:border-teal-500/40 transition-all animate-fade-in-up"
          :style="{ animationDelay: index * 35 + 'ms' }"
          @click="handleDetail(group.representative.id)"
        >
          <div class="relative h-36 bg-gradient-to-br from-teal-50 via-slate-50 to-sky-50 dark:from-teal-950/35 dark:via-zinc-900 dark:to-sky-950/35 overflow-hidden border-b border-nb">
            <img
              v-if="group.representative.image"
              :src="group.representative.image"
              :alt="group.representative.name"
              class="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
            />
            <div class="absolute top-2.5 left-2.5 flex items-center gap-1.5">
              <span class="px-2 py-0.5 rounded-full text-[11px] font-medium bg-surface/90 backdrop-blur text-primary border border-nb">
                {{ dictStore.getDictLabel('equipmentCategory', group.representative.category) }}
              </span>
              <span
                v-if="group.hasReplacementAlert"
                class="px-2 py-0.5 rounded-full text-[11px] font-medium bg-amber-500/90 text-white"
              >
                含更换预警
              </span>
            </div>
            <div class="absolute top-2.5 right-2.5">
              <span class="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-[#0D9488] text-white shadow-xs tabular-nums">
                共 {{ group.totalCount }} 台
              </span>
            </div>
          </div>

          <div class="p-4 flex-1 flex flex-col justify-between gap-3">
            <div class="space-y-2">
              <div>
                <h3 class="text-sm font-semibold text-nb group-hover:text-primary transition-colors line-clamp-1">
                  {{ group.representative.name }}
                </h3>
                <p class="text-xs text-nb-muted truncate mt-0.5">
                  {{ group.representative.model || '标准型号' }}
                </p>
              </div>

              <div class="flex items-center gap-1.5 flex-wrap text-[11px] tabular-nums">
                <span class="px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300 font-medium">
                  可用 {{ group.availableCount }}
                </span>
                <span
                  v-if="group.inUseCount > 0"
                  class="px-2 py-0.5 rounded-full bg-sky-50 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300 font-medium"
                >
                  使用中 {{ group.inUseCount }}
                </span>
                <span
                  v-if="group.maintenanceCount > 0"
                  class="px-2 py-0.5 rounded-full bg-rose-50 text-rose-700 dark:bg-rose-500/15 dark:text-rose-300 font-medium"
                >
                  维护 {{ group.maintenanceCount }}
                </span>
                <span
                  v-if="group.scrappedCount > 0"
                  class="px-2 py-0.5 rounded-full bg-surface-alt text-nb-muted font-medium"
                >
                  报废 {{ group.scrappedCount }}
                </span>
              </div>

              <div class="space-y-1 pt-0.5 text-xs text-nb-secondary">
                <div class="flex items-center gap-1.5">
                  <NIcon :size="13" class="text-nb-muted shrink-0"><BusinessOutline /></NIcon>
                  <span class="truncate">{{ formatDepartmentSummary(group.departments) }}</span>
                </div>
                <div class="flex items-center gap-1.5">
                  <NIcon :size="13" class="text-nb-muted shrink-0"><LocationOutline /></NIcon>
                  <span class="truncate">{{ formatLabSummary(group.labNames, group.units) }}</span>
                </div>
              </div>
            </div>

            <div class="pt-2.5 border-t border-nb flex items-center justify-between text-xs">
              <span class="text-nb-muted font-mono truncate max-w-[140px]">
                {{ group.totalCount === 1 ? group.representative.serialNumber : `${group.representative.serialNumber} 等` }}
              </span>
              <span class="inline-flex items-center gap-0.5 font-medium text-primary shrink-0">
                查看明细
                <NIcon :size="13"><ChevronForwardOutline /></NIcon>
              </span>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="nb-card py-16 flex flex-col items-center">
        <div class="w-14 h-14 rounded-2xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
          <NIcon :size="28"><HardwareChipOutline /></NIcon>
        </div>
        <p class="text-sm font-medium text-nb mb-1">暂无设备</p>
        <p class="text-xs text-nb-muted mb-4">
          {{ hasActiveFilters ? '没有找到符合条件的设备，试试其他筛选条件' : '还没有添加任何设备' }}
        </p>
        <NButton v-if="isAdmin" type="primary" @click="router.push('/admin/equipment/create')">
          <template #icon><NIcon><AddOutline /></NIcon></template>
          添加设备
        </NButton>
      </div>
    </NSpin>

    <div v-if="totalGroupCount > query.size" class="flex justify-center">
      <NPagination
        :page="query.page"
        :page-count="Math.ceil(totalGroupCount / query.size)"
        @update:page="(p) => { query.page = p }"
      />
    </div>
  </div>
</template>
