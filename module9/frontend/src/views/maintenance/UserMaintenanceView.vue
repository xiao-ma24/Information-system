<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  NButton,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  NModal,
  NPagination,
  NPopconfirm,
  NSelect,
  NSpin,
  NTag,
  useMessage,
} from 'naive-ui'
import {
  AddOutline,
  BuildOutline,
  CubeOutline,
  LocationOutline,
  TimeOutline,
} from '@vicons/ionicons5'
import { useRoute } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { getEquipmentList } from '@/api/modules/equipment'
import { getLabList } from '@/api/modules/lab'
import {
  getConsumableList,
  getFaultList,
  getFaultLogs,
  getMyMaterialRequests,
  submitFault,
  submitMaterialRequest,
  withdrawMaterialRequest,
} from '@/api/modules/maintenance'
import { maintenanceKeys } from '@/api/query-keys'
import type { Equipment } from '@/api/types/equipment'
import type { Lab } from '@/api/types/lab'
import type {
  ConsumableStock,
  FaultLogItem,
  FaultStatus,
  FaultTicket,
  MaterialRequestStatus,
} from '@/api/types/maintenance'
import { useAuthStore } from '@/stores/auth'
import { validateDescriptiveText } from '@/utils/textValidation'

const route = useRoute()
const message = useMessage()
const queryClient = useQueryClient()
const authStore = useAuthStore()

const currentUserId = computed(() => authStore.user?.id ?? 0)
const isTeacher = computed(() => authStore.user?.role === 'teacher' || authStore.isAdmin)
const currentSection = computed<'faults' | 'materials'>(() =>
  route.meta.section === 'materials' && isTeacher.value ? 'materials' : 'faults',
)

const FAULT_STATUS_LABELS: Record<string, string> = {
  reported: '待维修',
  submitted: '待维修',
  triaged: '维修中（已定级）',
  repairing: '维修中',
  awaiting_acceptance: '待验收',
  completed: '待验收',
  closed: '已修复',
  accepted: '已修复',
}

const FAULT_STATUS_TYPES: Record<string, 'default' | 'success' | 'warning' | 'error' | 'info'> = {
  reported: 'warning',
  submitted: 'warning',
  triaged: 'info',
  repairing: 'error',
  awaiting_acceptance: 'info',
  completed: 'info',
  closed: 'success',
  accepted: 'success',
}

const FAULT_ACTION_LABELS: Record<string, string> = {
  submit: '提交报修',
  triaged: '受理定级',
  'start-repair': '联系厂商送修',
  'complete-repair': '维修完成',
  closed: '验收恢复',
  'accept-failed': '验收退回维修',
  'closure-created': '登记场地封闭',
}

const MATERIAL_STATUS_LABELS: Record<MaterialRequestStatus, string> = {
  submitted: '待管理员发放',
  linked: '已申报待到库',
  completed: '已发放',
  withdrawn: '已撤回',
  cancelled: '已撤回',
}

function formatDateTime(val?: string | null) {
  if (!val) return ''
  return String(val).replace('T', ' ').slice(0, 19)
}

function getFaultStatusLabel(status?: string | null) {
  if (!status) return '初始'
  return FAULT_STATUS_LABELS[status] ?? status
}

function getFaultStatusType(status?: string | null): 'default' | 'success' | 'warning' | 'error' | 'info' {
  if (!status) return 'default'
  return FAULT_STATUS_TYPES[status] ?? 'default'
}

function getFaultActionLabel(action: string) {
  return FAULT_ACTION_LABELS[action] ?? action
}

// Fetch labs & equipment
const { data: labData } = useQuery({
  queryKey: ['labs', 'user-maintenance'],
  queryFn: () => getLabList({ page: 1, size: 200 }).then((r) => r.data.data),
})

const { data: equipData } = useQuery({
  queryKey: ['equipment', 'user-maintenance'],
  queryFn: () => getEquipmentList({ page: 1, size: 100 }).then((r) => r.data.data),
})

const labsList = computed<Lab[]>(() => labData.value?.records ?? [])
const equipmentsList = computed<Equipment[]>(() => equipData.value?.records ?? [])

const equipmentSerialMap = computed(() => {
  const map = new Map<number, string>()
  for (const e of equipmentsList.value) {
    if (e.serialNumber) map.set(e.id, e.serialNumber)
  }
  return map
})

function getEquipStatusText(status?: string) {
  if (status === 'available') return '空闲可用'
  if (status === 'in-use') return '使用中'
  if (status === 'maintenance') return '维护中'
  return status ?? ''
}

const labOptions = computed(() =>
  labsList.value.map((l: Lab) => ({
    label: l.name,
    value: l.id,
  })),
)

// ===== Faults (Own reports only) =====
const faultPage = ref(1)
const { data: faultRes, isLoading: loadingFaults } = useQuery({
  queryKey: computed(() => [...maintenanceKeys.faults, 'user', currentUserId.value, faultPage.value]),
  queryFn: () => getFaultList({ page: faultPage.value, size: 10 }).then((r) => r.data.data),
  enabled: computed(() => currentSection.value === 'faults' && currentUserId.value > 0),
})
const faults = computed(() => faultRes.value?.records ?? [])
const faultPageCount = computed(() => Math.ceil((faultRes.value?.total ?? 0) / 10))

const reportModalOpen = ref(false)
const reportForm = reactive({
  labId: null as number | null,
  equipmentId: null as number | null,
  description: '',
})

const selectedLab = computed<Lab | null>(
  () => labsList.value.find((l) => l.id === reportForm.labId) ?? null,
)

const filteredEquipmentOptions = computed(() =>
  equipmentsList.value
    .filter((e: Equipment) => e.status !== 'scrapped' && (!reportForm.labId || e.labId === reportForm.labId))
    .map((e: Equipment) => {
      const statusText = getEquipStatusText(e.status)
      const labSuffix = !reportForm.labId && e.labName ? ` · ${e.labName}` : ''
      return {
        label: `[${e.serialNumber}] ${e.name}（${e.model} · ${statusText}${labSuffix}）`,
        value: e.id,
      }
    }),
)

function handleReportLabChange(labId: number | null) {
  reportForm.labId = labId
  reportForm.equipmentId = null
}

function handleReportEquipmentChange(equipmentId: number | null) {
  reportForm.equipmentId = equipmentId
  if (equipmentId && !reportForm.labId) {
    const match = equipmentsList.value.find((e) => e.id === equipmentId)
    if (match?.labId) {
      reportForm.labId = match.labId
    }
  }
}

function openReportModal() {
  reportForm.labId = null
  reportForm.equipmentId = null
  reportForm.description = ''
  reportModalOpen.value = true
}

watch(equipmentsList, (list) => {
  const qEquipId = Number(route.query.equipmentId)
  if (Number.isFinite(qEquipId) && qEquipId > 0 && reportModalOpen.value && !reportForm.labId) {
    const match = list.find((e) => e.id === qEquipId)
    if (match?.labId) {
      reportForm.labId = match.labId
      reportForm.equipmentId = match.id
    }
  }
})

onMounted(() => {
  const qEquipId = Number(route.query.equipmentId)
  if (Number.isFinite(qEquipId) && qEquipId > 0 && currentSection.value === 'faults') {
    const match = equipmentsList.value.find((e) => e.id === qEquipId)
    reportForm.labId = match?.labId ?? null
    reportForm.equipmentId = qEquipId
    reportModalOpen.value = true
  }
})

const reportMut = useMutation({
  mutationFn: () => {
    const err = validateDescriptiveText(reportForm.description, '故障描述')
    if (err) return Promise.reject(new Error(err))
    return submitFault({ equipmentId: reportForm.equipmentId!, description: reportForm.description.trim() })
  },
  onSuccess: () => {
    message.success('故障报修已提交，管理员将尽快受理维修')
    reportModalOpen.value = false
    reportForm.labId = null
    reportForm.equipmentId = null
    reportForm.description = ''
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.faults })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '提交报修失败'),
})

// Fault logs
const logsOpen = ref(false)
const logsList = ref<FaultLogItem[]>([])
async function showLogs(ticket: FaultTicket) {
  logsOpen.value = true
  try {
    const res = await getFaultLogs(ticket.id)
    logsList.value = res.data.data ?? []
  } catch {
    message.error('加载流程日志失败')
  }
}

// ===== Material Requests (Teacher only) =====
const matPage = ref(1)
const { data: matRes, isLoading: loadingMats } = useQuery({
  queryKey: computed(() => [...maintenanceKeys.materialRequests, 'mine', currentUserId.value, matPage.value]),
  queryFn: () => getMyMaterialRequests({ page: matPage.value, size: 10 }).then((r) => r.data.data),
  enabled: computed(() => isTeacher.value && currentSection.value === 'materials' && currentUserId.value > 0),
})
const myMaterials = computed(() => matRes.value?.records ?? [])
const matPageCount = computed(() => Math.ceil((matRes.value?.total ?? 0) / 10))

const { data: consumableRes } = useQuery({
  queryKey: [...maintenanceKeys.consumables, 'teacher-options'],
  queryFn: () => getConsumableList({ page: 1, size: 100 }).then((r) => r.data.data),
  enabled: computed(() => isTeacher.value && currentSection.value === 'materials'),
})
const stockList = computed<ConsumableStock[]>(() => consumableRes.value?.records ?? [])
const stockOptions = computed(() =>
  stockList.value.map((c) => ({
    label: `${c.materialCode ? `[${c.materialCode}] ` : ''}${c.name}（当前库存 ${c.quantity} ${c.unit}）`,
    value: c.name,
  })),
)

const matModalOpen = ref(false)
const matForm = reactive({ itemName: '' as string | null, quantity: 1, purpose: '' })
const selectedStock = computed(() =>
  stockList.value.find((c) => c.name === matForm.itemName) ?? null,
)

const submitMatMut = useMutation({
  mutationFn: () => {
    const err = validateDescriptiveText(matForm.purpose, '申请用途')
    if (err) return Promise.reject(new Error(err))
    return submitMaterialRequest({
      itemName: (matForm.itemName ?? '').trim(),
      quantity: matForm.quantity,
      purpose: matForm.purpose.trim(),
    })
  },
  onSuccess: () => {
    message.success('物资领用申请已提交，等待管理员审核发放')
    matModalOpen.value = false
    matForm.itemName = ''
    matForm.quantity = 1
    matForm.purpose = ''
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.materialRequests })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '提交物资申请失败'),
})

const withdrawMut = useMutation({
  mutationFn: (id: number) => withdrawMaterialRequest(id),
  onSuccess: () => {
    message.success('耗材申购已撤回')
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.materialRequests })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '撤回失败'),
})
</script>

<template>
  <div class="space-y-5">
    <!-- Section Header -->
    <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
      <div class="flex items-center gap-4">
        <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
          <NIcon :size="22">
            <CubeOutline v-if="currentSection === 'materials'" />
            <BuildOutline v-else />
          </NIcon>
        </div>
        <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">
          {{ currentSection === 'materials' ? '耗材申购' : '我的故障报修' }}
        </h1>
      </div>

      <NButton v-if="currentSection === 'materials'" type="primary" @click="matModalOpen = true">
        <template #icon><NIcon><AddOutline /></NIcon></template>
        申请领用物资
      </NButton>
      <NButton v-else type="primary" @click="openReportModal">
        <template #icon><NIcon><AddOutline /></NIcon></template>
        提交故障报修
      </NButton>
    </div>

    <!-- Fault Reports Section (Own Reports Only) -->
    <div v-if="currentSection === 'faults'" class="nb-card p-5 space-y-3">
      <NSpin :show="loadingFaults">
        <div v-if="faults.length" class="space-y-3">
          <div
            v-for="t in faults"
            :key="t.id"
            class="rounded-xl border border-nb bg-surface px-5 py-4 flex flex-col lg:flex-row lg:items-center justify-between gap-3"
          >
            <div class="space-y-1">
              <div class="flex items-center gap-2 flex-wrap">
                <span class="font-semibold text-nb">{{ t.equipmentName }}</span>
                <span
                  v-if="equipmentSerialMap.get(t.equipmentId)"
                  class="px-1.5 py-0.5 rounded bg-surface-alt border border-nb text-[11px] font-mono text-nb-secondary"
                >
                  {{ equipmentSerialMap.get(t.equipmentId) }}
                </span>
                <span class="text-xs text-nb-muted">
                  {{ t.labName }}<template v-if="t.labLocation"> · {{ t.labLocation }}</template>
                </span>
                <NTag :type="getFaultStatusType(t.status)" size="small">
                  {{ getFaultStatusLabel(t.status) }}
                </NTag>
              </div>
              <p class="text-sm text-nb">{{ t.description }}</p>
              <p class="text-xs text-nb-secondary tabular-nums">
                提交时间：{{ formatDateTime(t.createdAt) }}
                <template v-if="t.repairNote"> · 维修说明：{{ t.repairNote }}</template>
              </p>
            </div>

            <div class="flex flex-wrap items-center gap-2 shrink-0">
              <NButton size="small" quaternary @click="showLogs(t)">
                <template #icon><NIcon><TimeOutline /></NIcon></template>
                流程日志
              </NButton>
            </div>
          </div>
        </div>
        <div v-else class="py-12 text-center text-sm text-nb-muted">暂无本人提交的故障报修记录</div>
      </NSpin>

      <div v-if="faultPageCount > 1" class="flex justify-center pt-2">
        <NPagination :page="faultPage" :page-count="faultPageCount" @update:page="(p: number) => { faultPage = p }" />
      </div>
    </div>

    <!-- Teacher Material Requests Section -->
    <div v-else class="nb-card p-5 space-y-3">
      <NSpin :show="loadingMats">
        <div v-if="myMaterials.length" class="space-y-3">
          <div
            v-for="m in myMaterials"
            :key="m.id"
            class="rounded-xl border border-nb bg-surface px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
          >
            <div class="space-y-1">
              <div class="flex items-center gap-2 flex-wrap">
                <span class="font-semibold text-nb">{{ m.itemName }}</span>
                <NTag size="small" :bordered="false" class="tabular-nums">× {{ m.quantity }}</NTag>
                <NTag
                  :type="m.status === 'completed' ? 'success' : m.status === 'linked' ? 'info' : m.status === 'submitted' ? 'warning' : 'default'"
                  size="small"
                >
                  {{ MATERIAL_STATUS_LABELS[m.status] ?? m.status }}
                </NTag>
                <NTag v-if="m.externalOrderNo" size="small" type="primary" :bordered="false" class="tabular-nums">
                  物资申报序号 {{ m.externalOrderNo }}
                </NTag>
              </div>
              <p class="text-sm text-nb-secondary">用途：{{ m.purpose }}</p>
              <p v-if="m.resultNote" class="text-xs text-nb-muted">处理结果：{{ m.resultNote }}</p>
            </div>

            <div class="flex items-center gap-2 shrink-0">
              <NPopconfirm v-if="m.status === 'submitted'" @positive-click="withdrawMut.mutate(m.id)">
                <template #trigger>
                  <NButton size="small" type="error" ghost>撤回申请</NButton>
                </template>
                确认撤回该耗材申购？
              </NPopconfirm>
            </div>
          </div>
        </div>
        <div v-else class="py-12 text-center text-sm text-nb-muted">暂无耗材申购记录</div>
      </NSpin>

      <div v-if="matPageCount > 1" class="flex justify-center pt-2">
        <NPagination :page="matPage" :page-count="matPageCount" @update:page="(p: number) => { matPage = p }" />
      </div>
    </div>

    <!-- Cascading Submit Fault Modal -->
    <NModal v-model:show="reportModalOpen" preset="card" title="提交设备故障报修" class="max-w-lg">
      <NForm label-placement="top">
        <NFormItem label="所属实验室" required>
          <NSelect
            :value="reportForm.labId"
            :options="labOptions"
            filterable
            clearable
            placeholder="可先选实验室，或直接在下方输入资产编号自动匹配"
            @update:value="handleReportLabChange"
          />
        </NFormItem>
        <NFormItem label="具体地点">
          <NInput
            :value="selectedLab ? (selectedLab.location || `${selectedLab.building} ${selectedLab.roomNumber}`) : ''"
            readonly
            placeholder="选定实验室或设备后自动带出楼栋与房间号"
          >
            <template #prefix>
              <NIcon class="text-nb-muted"><LocationOutline /></NIcon>
            </template>
          </NInput>
        </NFormItem>
        <NFormItem label="具体设备（按资产编号或名称选择）" required>
          <NSelect
            :value="reportForm.equipmentId"
            :options="filteredEquipmentOptions"
            filterable
            clearable
            :placeholder="reportForm.labId
              ? '请选择或搜索该实验室内的具体编号设备'
              : `输入资产编号（如 ${equipmentsList[0]?.serialNumber || 'G7-07-000101'}）或设备名快速定位`"
            @update:value="handleReportEquipmentChange"
          />
        </NFormItem>
        <NFormItem label="故障描述" required>
          <NInput
            v-model:value="reportForm.description"
            type="textarea"
            :rows="3"
            maxlength="500"
            placeholder="请详细描述故障现象、座位号或异常提示"
          />
        </NFormItem>
        <div class="flex justify-end gap-2">
          <NButton @click="reportModalOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!reportForm.labId || !reportForm.equipmentId || !reportForm.description.trim()"
            :loading="reportMut.isPending.value"
            @click="reportMut.mutate()"
          >
            提交报修
          </NButton>
        </div>
      </NForm>
    </NModal>

    <!-- Submit Material Request Modal -->
    <NModal v-model:show="matModalOpen" preset="card" title="申请领用实验室物资" class="max-w-md">
      <NForm label-placement="top">
        <NFormItem label="选择实验室现有物资" required>
          <div class="w-full space-y-1.5">
            <NSelect
              v-model:value="matForm.itemName"
              :options="stockOptions"
              filterable
              clearable
              placeholder="请从物资库标准目录中选择耗材"
            />
            <p v-if="selectedStock" class="text-xs text-nb-secondary tabular-nums">
              当前在库余量：<strong class="text-primary">{{ selectedStock.quantity }} {{ selectedStock.unit }}</strong>，提交后由管理员审批发放并扣减库存
            </p>
          </div>
        </NFormItem>
        <NFormItem label="申请数量" required>
          <NInputNumber
            v-model:value="matForm.quantity"
            :min="1"
            :max="selectedStock ? Math.max(1, selectedStock.quantity) : 1000"
            class="w-full"
          />
        </NFormItem>
        <NFormItem label="申请用途" required>
          <NInput v-model:value="matForm.purpose" type="textarea" :rows="3" maxlength="500" placeholder="请说明实验课程或科研课题用途" />
        </NFormItem>
        <div class="flex justify-end gap-2">
          <NButton @click="matModalOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!(matForm.itemName ?? '').trim() || !matForm.purpose.trim()"
            :loading="submitMatMut.isPending.value"
            @click="submitMatMut.mutate()"
          >
            提交领用申请
          </NButton>
        </div>
      </NForm>
    </NModal>

    <!-- Chinese Flow Logs Modal -->
    <NModal v-model:show="logsOpen" preset="card" title="故障工单流转日志" class="max-w-lg">
      <div v-if="logsList.length" class="space-y-2.5">
        <div v-for="l in logsList" :key="l.id" class="rounded-lg border border-nb p-3 text-sm">
          <div class="flex items-center justify-between gap-2">
            <span class="font-medium text-nb">
              {{ getFaultActionLabel(l.action) }}（{{ getFaultStatusLabel(l.fromStatus) }} → {{ getFaultStatusLabel(l.toStatus) }}）
            </span>
            <span class="text-xs text-nb-muted tabular-nums shrink-0">{{ formatDateTime(l.createdAt) }}</span>
          </div>
          <p class="text-xs text-nb-secondary mt-1">
            操作人：{{ l.operatorName }} <template v-if="l.note">· {{ l.note }}</template>
          </p>
        </div>
      </div>
      <p v-else class="text-sm text-nb-muted py-6 text-center">暂无流转日志</p>
    </NModal>
  </div>
</template>
