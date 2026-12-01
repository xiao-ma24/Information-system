<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  NButton,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  NModal,
  NPagination,
  NResult,
  NSelect,
  NSpin,
  useMessage,
} from 'naive-ui'
import {
  AddOutline,
  FlaskOutline,
  HardwareChipOutline,
  LocationOutline,
  PeopleOutline,
  SearchOutline,
  TimeOutline,
} from '@vicons/ionicons5'
import { refDebounced } from '@vueuse/core'
import { getEquipmentList } from '@/api/modules/equipment'
import { createLab, getLabList, searchLabs, updateLab } from '@/api/modules/lab'
import { getSoftwareList } from '@/api/modules/software'
import { getUserList } from '@/api/modules/user'
import type { Equipment } from '@/api/types/equipment'
import type { Lab, LabCreateParams, LabType } from '@/api/types/lab'
import type { LabSoftware } from '@/api/types/software'
import { useOverlayScrollLock } from '@/composables/useOverlayScrollLock'
import { usePermission } from '@/composables/usePermission'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { DEPARTMENT_OPTIONS, buildLabCode } from '@/constants/department'
import {
  LAB_FORM_RULES_MESSAGE,
  LAB_MESSAGE,
  LAB_STATUS_BADGE,
  LAB_STATUS_FILTERS,
  LAB_TYPE_LABELS,
  LAB_TYPE_OPTIONS,
} from '@/constants/lab'
import { ROLE_ADMIN } from '@/constants/roles'
import { useAuthStore } from '@/stores/auth'

useScrollAnimation()

const router = useRouter()
const route = useRoute()
const message = useMessage()
const queryClient = useQueryClient()
const authStore = useAuthStore()
const { hasRole } = usePermission()
const isAdmin = computed(() => hasRole(ROLE_ADMIN))
const isStudent = computed(() => authStore.user?.role === 'student')
const studentCanBook = computed(
  () => !isStudent.value || ((authStore.user?.grade ?? 0) >= 3 && authStore.user?.bookingPermission !== false),
)

const pathPrefix = computed(() => (route.path.startsWith('/admin') ? '/admin' : ''))

const keyword = ref('')
const debouncedKeyword = refDebounced(keyword, 300)

const configKeyword = ref('')
const debouncedConfigKeyword = refDebounced(configKeyword, 300)

const activeLabType = ref<LabType | null>(null)
const activeDepartment = ref<string | null>(null)
const activeStatus = ref<string | null>(null)
const statusFilters = LAB_STATUS_FILTERS

const useAdvancedSearch = computed(
  () => activeLabType.value !== null,
)

const { data: pageData, isLoading: loading, isError } = useQuery({
  queryKey: ['labs', 'list', { page: 1, size: 200 }],
  queryFn: () => getLabList({ page: 1, size: 200 }).then((r) => r.data.data),
})

const { data: allEquipData } = useQuery({
  queryKey: ['equipment', 'list', 'for-lab-search'],
  queryFn: () => getEquipmentList({ page: 1, size: 200 }).then((r) => r.data.data),
})

const equipmentByLabId = computed(() => {
  const map = new Map<number, Equipment[]>()
  for (const eq of allEquipData.value?.records ?? []) {
    if (!eq.labId || eq.status === 'scrapped') continue
    const list = map.get(eq.labId) ?? []
    list.push(eq)
    map.set(eq.labId, list)
  }
  return map
})

const labs = computed<Lab[]>(() => pageData.value?.records ?? [])

const filteredLabs = computed(() => {
  let result = labs.value
  if (activeStatus.value) {
    result = result.filter((l) => l.status === activeStatus.value)
  }
  if (activeLabType.value) {
    result = result.filter((l) => (l.labType ?? 'shared') === activeLabType.value)
  }
  if (activeDepartment.value) {
    result = result.filter((l) => l.department === activeDepartment.value)
  }
  if (debouncedKeyword.value) {
    const kw = debouncedKeyword.value.toLowerCase()
    result = result.filter(
      (l) =>
        l.name.toLowerCase().includes(kw) ||
        l.labCode?.toLowerCase().includes(kw) ||
        l.assetRoomId?.toLowerCase().includes(kw) ||
        l.scheduleRoomId?.toLowerCase().includes(kw) ||
        l.building?.toLowerCase().includes(kw) ||
        l.roomNumber?.toLowerCase().includes(kw),
    )
  }
  if (debouncedConfigKeyword.value?.trim()) {
    const ckw = debouncedConfigKeyword.value.trim().toLowerCase()
    result = result.filter((l) => {
      const swMatch =
        l.softwareFeatures?.toLowerCase().includes(ckw) ||
        (l.softwareList ?? []).some(
          (sw) => sw.name.toLowerCase().includes(ckw) || sw.category?.toLowerCase().includes(ckw),
        )
      const eqMatch = (equipmentByLabId.value.get(l.id) ?? []).some(
        (eq) => eq.name.toLowerCase().includes(ckw) || eq.model?.toLowerCase().includes(ckw),
      )
      return swMatch || eqMatch
    })
  }
  return result
})

function isSameDepartment(lab: Lab) {
  if (!lab.department) return true
  return lab.department === authStore.user?.department
}

function canQuickBook(lab: Lab) {
  if (isAdmin.value || lab.status !== 'open') return false
  if (!isSameDepartment(lab)) return false
  const t = lab.labType ?? 'shared'
  return isStudent.value ? t === 'shared' && studentCanBook.value : t === 'shared' || t === 'research'
}

const statusCounts = computed(() => ({
  all: labs.value.length,
  open: labs.value.filter((l) => l.status === 'open').length,
  closed: labs.value.filter((l) => l.status === 'closed').length,
  maintenance: labs.value.filter((l) => l.status === 'maintenance').length,
}))

const pageSize = 12
const currentPage = ref(1)
const paginatedLabs = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredLabs.value.slice(start, start + pageSize)
})
const totalFiltered = computed(() => filteredLabs.value.length)

function setStatusFilter(value: string | null) {
  activeStatus.value = value
  currentPage.value = 1
}

function getStatusBadge(status: string) {
  return LAB_STATUS_BADGE[status] ?? LAB_STATUS_BADGE.open
}

const showModal = ref(false)
const editingLab = ref<Lab | null>(null)
const formRef = ref<InstanceType<typeof NForm> | null>(null)
const { lock: lockOverlayScroll, unlock: unlockOverlayScroll } = useOverlayScrollLock('lab-list-modal')
const formData = reactive<LabCreateParams>({
  labCode: '',
  name: '',
  department: '计算机与通信工程学院',
  location: '',
  building: '',
  floor: 1,
  roomNumber: '',
  managerId: 0,
  capacity: 30,
  openTime: '08:00',
  closeTime: '22:00',
  description: '',
  softwareFeatures: '',
  labType: 'shared',
  status: 'open',
  softwareIds: [],
  equipmentIds: [],
})

watch(showModal, (visible) => {
  if (visible) {
    lockOverlayScroll()
    loadSelectableResources()
    return
  }
  unlockOverlayScroll()
})

const selectableSoftwares = ref<LabSoftware[]>([])
const selectableEquipments = ref<Equipment[]>([])

async function loadSelectableResources() {
  if (typeof getSoftwareList === 'function') {
    try {
      const res = await getSoftwareList({ page: 1, size: 100 })
      selectableSoftwares.value = res?.data?.data?.records ?? []
    } catch {
      selectableSoftwares.value = []
    }
  }
  if (typeof getEquipmentList === 'function') {
    try {
      const res = await getEquipmentList({ page: 1, size: 100 })
      selectableEquipments.value = res?.data?.data?.records ?? []
    } catch {
      selectableEquipments.value = []
    }
  }
}

const softwareOptions = computed(() =>
  selectableSoftwares.value.map((s) => ({
    label: `${s.name}（${s.version} · ${s.category}）`,
    value: s.id,
  })),
)

const equipmentOptions = computed(() =>
  selectableEquipments.value
    .filter((e) => e.status !== 'scrapped' && !e.labId)
    .map((e) => ({
      label: `[${e.serialNumber}] ${e.name}（${e.model}${e.department ? ` · ${e.department}` : ''}）`,
      value: e.id,
    })),
)

function resetForm() {
  formData.labCode = ''
  formData.name = ''
  formData.department = '计算机与通信工程学院'
  formData.location = ''
  formData.building = ''
  formData.floor = 1
  formData.roomNumber = ''
  formData.managerId = 0
  formData.capacity = 30
  formData.openTime = '08:00'
  formData.closeTime = '22:00'
  formData.description = ''
  formData.softwareFeatures = ''
  formData.labType = 'shared'
  formData.status = 'open'
  formData.softwareIds = []
  formData.equipmentIds = []
}

function openCreate() {
  editingLab.value = null
  resetForm()
  showModal.value = true
}

const { data: userPageData } = useQuery({
  queryKey: ['users', 'list', { page: 1, size: 100 }],
  queryFn: () => getUserList({ page: 1, size: 100 }).then((r) => r.data.data),
  enabled: showModal,
})
const userOptions = computed(() =>
  (userPageData.value?.records ?? []).map((u) => ({ label: u.realName, value: u.id })),
)

const saveMutation = useMutation({
  mutationFn: () => {
    const payload = {
      ...formData,
      labCode: formData.labCode?.trim() || buildLabCode(formData.department, formData.roomNumber),
      location: formData.location?.trim() || `${formData.building}${formData.floor}楼${formData.roomNumber}室`,
    }
    return editingLab.value ? updateLab(editingLab.value.id, payload) : createLab(payload)
  },
  onSuccess: () => {
    message.success(editingLab.value ? LAB_MESSAGE.updateSuccess : LAB_MESSAGE.createSuccess)
    queryClient.invalidateQueries({ queryKey: ['labs'] })
    showModal.value = false
  },
  onError: () => message.error(LAB_MESSAGE.operationFailed),
})

function handleSave() {
  saveMutation.mutate()
}

function navigateToLab(lab: Lab) {
  router.push(`${pathPrefix.value}/labs/${lab.id}`)
}

const formRules = {
  name: { required: true, message: LAB_FORM_RULES_MESSAGE.nameRequired, trigger: 'blur' },
  building: { required: true, message: LAB_FORM_RULES_MESSAGE.buildingRequired, trigger: 'blur' },
  roomNumber: { required: true, message: LAB_FORM_RULES_MESSAGE.roomNumberRequired, trigger: 'blur' },
  capacity: { type: 'number' as const, required: true, message: LAB_FORM_RULES_MESSAGE.capacityRequired, trigger: 'blur' },
  openTime: { required: true, message: LAB_FORM_RULES_MESSAGE.openTimeRequired, trigger: 'blur' },
  closeTime: { required: true, message: LAB_FORM_RULES_MESSAGE.closeTimeRequired, trigger: 'blur' },
}
</script>

<template>
  <div class="space-y-6">
    <div class="nb-card p-6 md:p-7 space-y-5">
      <div class="flex items-center justify-between gap-4 flex-wrap">
        <h1 class="text-xl lg:text-2xl font-semibold tracking-tight text-nb">
          {{ isAdmin ? '实验室管理' : '实验室预约' }}
        </h1>
        <NButton v-if="isAdmin" type="primary" @click="openCreate">
          <template #icon><NIcon><AddOutline /></NIcon></template>
          新建实验室
        </NButton>
      </div>

      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
        <NInput v-model:value="keyword" placeholder="搜索实验室名称、编号或楼栋..." clearable>
          <template #prefix>
            <NIcon class="text-nb-muted"><SearchOutline /></NIcon>
          </template>
        </NInput>

        <NInput v-model:value="configKeyword" placeholder="按设备或预装软件筛选（如 示波器、Wind）" clearable>
          <template #prefix>
            <NIcon class="text-nb-muted"><HardwareChipOutline /></NIcon>
          </template>
        </NInput>

        <NSelect
          v-model:value="activeDepartment"
          :options="DEPARTMENT_OPTIONS as unknown as Array<{ label: string; value: string }>"
          clearable
          placeholder="全部学院"
        />

        <NSelect
          v-model:value="activeLabType"
          :options="LAB_TYPE_OPTIONS as unknown as Array<{ label: string; value: string }>"
          clearable
          placeholder="全部场地用途"
        />
      </div>
    </div>

    <div class="flex items-center gap-2 flex-wrap">
      <button
        v-for="filter in statusFilters"
        :key="String(filter.value)"
        class="px-3.5 py-1.5 rounded-lg text-sm font-medium transition-colors border flex items-center gap-2 cursor-pointer"
        :class="
          activeStatus === filter.value
            ? 'bg-[#0D9488] text-white border-[#0D9488]'
            : 'bg-surface text-nb-secondary border-nb hover:text-nb hover:border-teal-500/40'
        "
        @click="setStatusFilter(filter.value)"
      >
        {{ filter.label }}
        <span
          class="inline-flex items-center justify-center min-w-5 h-5 px-1.5 rounded-full text-xs tabular-nums"
          :class="activeStatus === filter.value ? 'bg-white/20 text-white' : 'bg-surface-alt text-nb-secondary'"
        >
          {{
            filter.value === null
              ? statusCounts.all
              : filter.value === 'open'
                ? statusCounts.open
                : filter.value === 'closed'
                  ? statusCounts.closed
                  : statusCounts.maintenance
          }}
        </span>
      </button>
    </div>

    <NSpin :show="loading">
      <NResult v-if="isError" status="error" title="加载失败" description="无法获取实验室列表，请稍后重试" />

      <div v-else-if="paginatedLabs.length" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
        <div
          v-for="lab in paginatedLabs"
          :key="lab.id"
          data-e2e="hover-card"
          class="nb-card overflow-hidden cursor-pointer group flex flex-col"
          @click="navigateToLab(lab)"
        >
          <div class="relative h-32 overflow-hidden border-b border-nb bg-gradient-to-br from-teal-50 via-slate-50 to-sky-50 dark:from-teal-950/35 dark:via-zinc-900 dark:to-sky-950/30">
            <div
              v-if="lab.image"
              class="absolute inset-0 bg-cover bg-center group-hover:scale-[1.03] transition-transform duration-300"
              :style="{ backgroundImage: `url(${lab.image})` }"
            />
            <div v-else class="absolute inset-0 flex items-center justify-center">
              <NIcon :size="44" class="text-teal-600/25 dark:text-teal-400/20"><FlaskOutline /></NIcon>
            </div>

            <div class="absolute top-3 left-3">
              <span class="px-2.5 py-0.5 rounded-full text-xs font-medium bg-white/90 dark:bg-zinc-900/90 text-nb border border-nb backdrop-blur-xs">
                {{ LAB_TYPE_LABELS[lab.labType ?? 'shared'] ?? '开放共享' }}
              </span>
            </div>

            <div class="absolute top-3 right-3">
              <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 text-xs" :class="getStatusBadge(lab.status).cls">
                <span class="w-1.5 h-1.5 rounded-full" :class="getStatusBadge(lab.status).dot" />
                {{ getStatusBadge(lab.status).text }}
              </span>
            </div>
          </div>

          <div class="p-5 flex-1 flex flex-col justify-between space-y-3.5">
            <div>
              <div class="flex items-center justify-between gap-2">
                <h3 class="text-base font-semibold text-nb truncate">{{ lab.name }}</h3>
                <span
                  v-if="lab.labCode"
                  class="px-2 py-0.5 rounded bg-surface-alt border border-nb text-[11px] font-mono font-medium text-nb-secondary shrink-0"
                >
                  {{ lab.labCode }}
                </span>
              </div>
              <p v-if="lab.department" class="text-xs text-primary mt-0.5 truncate">{{ lab.department }}</p>
              <div class="mt-2 space-y-1.5 text-sm text-nb-secondary">
                <div class="flex items-center gap-2">
                  <NIcon :size="15" class="text-nb-muted flex-shrink-0"><LocationOutline /></NIcon>
                  <span class="truncate">{{ lab.building }} {{ lab.roomNumber }}</span>
                </div>
                <div class="flex items-center gap-2 tabular-nums">
                  <NIcon :size="15" class="text-nb-muted flex-shrink-0"><TimeOutline /></NIcon>
                  <span>{{ lab.openTime }} - {{ lab.closeTime }}</span>
                </div>
              </div>
            </div>

            <div class="pt-3 border-t border-nb flex items-center justify-between gap-2 text-xs text-nb-secondary">
              <div class="flex items-center gap-2 min-w-0">
                <span class="flex items-center gap-1 bg-surface-alt px-2 py-0.5 rounded-md tabular-nums">
                  <NIcon :size="12"><PeopleOutline /></NIcon>
                  {{ lab.capacity }}人
                </span>
                <span class="flex items-center gap-1 bg-teal-50 dark:bg-teal-500/15 text-primary px-2 py-0.5 rounded-md tabular-nums">
                  <NIcon :size="12"><HardwareChipOutline /></NIcon>
                  {{ lab.equipmentCount }}台设备
                </span>
              </div>
              <NButton
                v-if="canQuickBook(lab)"
                size="tiny"
                type="primary"
                @click.stop="router.push(`/lab-reservation?labId=${lab.id}`)"
              >
                立即预约
              </NButton>
              <span
                v-else-if="!isAdmin && !isSameDepartment(lab)"
                class="text-[11px] text-nb-muted shrink-0"
              >
                仅限{{ lab.department }}
              </span>
              <span
                v-else-if="!isAdmin && lab.labType === 'teaching'"
                class="text-[11px] text-nb-muted shrink-0"
              >
                仅限教学排课
              </span>
              <span
                v-else-if="!isAdmin && isStudent && lab.labType === 'research'"
                class="text-[11px] text-nb-muted shrink-0"
              >
                仅限教师科研
              </span>
              <span
                v-else-if="!isAdmin && isStudent && !studentCanBook && lab.status === 'open' && (lab.labType ?? 'shared') === 'shared'"
                class="text-[11px] text-amber-600 dark:text-amber-400 shrink-0"
              >
                大三及以上可约
              </span>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="nb-card flex flex-col items-center py-16">
        <div class="w-14 h-14 rounded-2xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
          <NIcon :size="28"><FlaskOutline /></NIcon>
        </div>
        <p class="text-nb font-medium mb-4">暂无符合条件的实验室数据</p>
        <NButton v-if="isAdmin" type="primary" @click="openCreate">
          <template #icon><NIcon><AddOutline /></NIcon></template>
          新建实验室
        </NButton>
      </div>
    </NSpin>

    <div v-if="totalFiltered > pageSize" class="flex justify-center">
      <NPagination
        :page="currentPage"
        :page-count="Math.ceil(totalFiltered / pageSize)"
        @update:page="(p: number) => { currentPage = p }"
      />
    </div>

    <NModal
      v-model:show="showModal"
      preset="card"
      :title="editingLab ? '编辑实验室' : '新建实验室'"
      class="!w-[640px] !max-w-[92vw]"
    >
      <NForm ref="formRef" :model="formData" :rules="formRules" label-placement="top">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5 gap-y-1">
          <NFormItem label="实验室名称" path="name">
            <NInput v-model:value="formData.name" placeholder="请输入实验室名称" />
          </NFormItem>
          <NFormItem label="实验室编号" path="labCode">
            <div class="flex gap-2 w-full">
              <NInput v-model:value="formData.labCode" placeholder="留空自动生成，如 011-01-01" />
              <NButton secondary @click="formData.labCode = buildLabCode(formData.department, formData.roomNumber)">
                自动生成
              </NButton>
            </div>
          </NFormItem>
          <NFormItem label="归属学院" path="department">
            <NSelect
              v-model:value="formData.department"
              :options="DEPARTMENT_OPTIONS as unknown as Array<{ label: string; value: string }>"
              placeholder="请选择归属学院"
            />
          </NFormItem>
          <NFormItem label="场地用途" path="labType">
            <NSelect
              v-model:value="formData.labType"
              :options="LAB_TYPE_OPTIONS as unknown as Array<{ label: string; value: string }>"
            />
          </NFormItem>
          <NFormItem label="楼栋" path="building">
            <NInput v-model:value="formData.building" placeholder="请输入楼栋" />
          </NFormItem>
          <div class="grid grid-cols-2 gap-3">
            <NFormItem label="楼层" path="floor">
              <NInputNumber v-model:value="formData.floor" :min="1" :max="50" class="w-full" />
            </NFormItem>
            <NFormItem label="房间号" path="roomNumber">
              <NInput v-model:value="formData.roomNumber" placeholder="如 301" />
            </NFormItem>
          </div>
          <NFormItem label="容纳人数" path="capacity">
            <NInputNumber v-model:value="formData.capacity" :min="1" :max="500" class="w-full" />
          </NFormItem>
          <NFormItem label="负责人" path="managerId">
            <NSelect v-model:value="formData.managerId" :options="userOptions" placeholder="请选择负责人" filterable />
          </NFormItem>
          <NFormItem label="开放时间" path="openTime">
            <NInput v-model:value="formData.openTime" placeholder="如 08:00" />
          </NFormItem>
          <NFormItem label="关闭时间" path="closeTime">
            <NInput v-model:value="formData.closeTime" placeholder="如 22:00" />
          </NFormItem>
          <NFormItem label="关联实验设备（仅显示待分配池中尚未归属实验室的设备）" class="sm:col-span-2">
            <NSelect
              v-model:value="formData.equipmentIds"
              multiple
              filterable
              clearable
              :options="equipmentOptions"
              placeholder="仅列出未分配的待分配池设备"
            />
          </NFormItem>
          <NFormItem label="关联预装软件（从已建档软件库勾选挂载）" class="sm:col-span-2">
            <NSelect
              v-model:value="formData.softwareIds"
              multiple
              filterable
              clearable
              :options="softwareOptions"
              placeholder="请勾选本机房已部署的专业软件（如 Wind 金融终端、NewClass 同传系统等）"
            />
          </NFormItem>
          <NFormItem label="实验室软件环境特征说明" path="softwareFeatures" class="sm:col-span-2">
            <NInput
              v-model:value="formData.softwareFeatures"
              type="textarea"
              placeholder="请写明本机房的核心软件环境特征（如：全席位部署 Wind 金融终端、同花顺 iFinD 与模拟撮合交易环境）"
              :rows="2"
            />
          </NFormItem>
          <NFormItem label="场地简介" path="description" class="sm:col-span-2">
            <NInput v-model:value="formData.description" type="textarea" placeholder="请输入实验室简介与硬件特色（选填）" :rows="2" />
          </NFormItem>
        </div>
      </NForm>
      <template #footer>
        <div class="flex justify-end gap-2.5">
          <NButton @click="showModal = false">取消</NButton>
          <NButton type="primary" :loading="saveMutation.isPending.value" @click="handleSave">
            {{ editingLab ? '保存修改' : '创建' }}
          </NButton>
        </div>
      </template>
    </NModal>
  </div>
</template>
