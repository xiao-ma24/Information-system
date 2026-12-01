<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
  NAlert,
  NButton,
  NDatePicker,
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
  NSwitch,
  NTabPane,
  NTabs,
  NTag,
  useDialog,
  useMessage,
} from 'naive-ui'
import {
  AddOutline,
  AlertCircleOutline,
  AppsOutline,
  BuildOutline,
  CloudDownloadOutline,
  CubeOutline,
  DocumentTextOutline,
  EyeOutline,
  HammerOutline,
  HardwareChipOutline,
  LockClosedOutline,
  SearchOutline,
} from '@vicons/ionicons5'
import { useRoute, useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  getDueReplacementEquipments,
  getEquipmentList,
} from '@/api/modules/equipment'
import { createLabClosure } from '@/api/modules/lab'
import {
  acceptFault,
  completeFault,
  completeMaterialRequest,
  createConsumable,
  createEquipmentScrap,
  createFaultClosure,
  getAllMaterialRequests,
  getConsumableList,
  getConsumableMovements,
  getFaultList,
  getFaultLogs,
  getLowStockConsumables,
  getScrapList,
  issueMaterialRequest,
  linkMaterialRequest,
  repairFault,
  stockInConsumable,
  stockOutConsumable,
  submitFault,
  submitMaterialRequest,
  triageFault,
  updateConsumable,
} from '@/api/modules/maintenance'
import {
  getDueUpdateSoftware,
  getSoftwareList,
} from '@/api/modules/software'
import { maintenanceKeys, softwareKeys } from '@/api/query-keys'
import type { Equipment } from '@/api/types/equipment'
import type {
  ConsumableMovement,
  ConsumableStock,
  FaultLogItem,
  FaultSeverity,
  FaultStatus,
  FaultTicket,
  MaterialRequestItem,
  MaterialRequestStatus,
} from '@/api/types/maintenance'
import type { LabSoftware } from '@/api/types/software'

type MaintenanceSection = 'faults' | 'updates' | 'consumables' | 'scraps'

const route = useRoute()
const router = useRouter()
const message = useMessage()
const dialog = useDialog()
const queryClient = useQueryClient()

const currentSection = computed<MaintenanceSection>(() => {
  const metaSec = route?.meta?.section as MaintenanceSection | undefined
  if (metaSec) return metaSec
  const path = route?.path ?? ''
  if (path.endsWith('/updates')) return 'updates'
  if (path.endsWith('/consumables')) return 'consumables'
  if (path.endsWith('/scraps')) return 'scraps'
  return 'faults'
})

const consumableSubTab = ref<'stock' | 'requests'>('stock')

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

const SEVERITY_LABELS: Record<FaultSeverity, string> = {
  low: '一般故障',
  medium: '中度故障',
  high: '严重故障',
}

const MATERIAL_STATUS_LABELS: Record<string, string> = {
  submitted: '待处理',
  linked: '已申报待到库',
  completed: '已到库',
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

function isFaultReported(status?: string | null) {
  return status === 'reported' || status === 'submitted'
}

function isFaultAwaiting(status?: string | null) {
  return status === 'awaiting_acceptance' || status === 'completed'
}

function isFaultClosed(status?: string | null) {
  return status === 'closed' || status === 'accepted'
}

// Equipment records (for fault vendor lookup & scrap dropdown)
const { data: equipData } = useQuery({
  queryKey: ['equipment', 'maintenance-options'],
  queryFn: () => getEquipmentList({ page: 1, size: 200 }).then((r) => r.data.data),
})
const equipmentRecords = computed<Equipment[]>(() => equipData.value?.records ?? [])
const equipmentMap = computed(() => {
  const map = new Map<number, Equipment>()
  for (const eq of equipmentRecords.value) map.set(eq.id, eq)
  return map
})
const allEquipmentOptions = computed(() =>
  equipmentRecords.value
    .filter((e: Equipment) => e.status !== 'scrapped')
    .map((e: Equipment) => ({
      label: `${e.name}（${e.labName || '待分配'} · ${e.serialNumber}）`,
      value: e.id,
    })),
)

// ===== 1. Faults (Minimalist list + closed-loop detail modal) =====
const faultFilter = reactive({ status: null as FaultStatus | null, page: 1, size: 10 })
const faultParams = computed(() => ({
  status: faultFilter.status ?? undefined,
  page: faultFilter.page,
  size: faultFilter.size,
}))

const { data: faultData, isLoading: loadingFaults, isError: faultError } = useQuery({
  queryKey: [...maintenanceKeys.faults, faultParams],
  queryFn: () => getFaultList(faultParams.value).then((r) => r.data.data),
  enabled: computed(() => currentSection.value === 'faults'),
})

const faults = computed(() => faultData.value?.records ?? [])
const faultPageCount = computed(() => Math.ceil((faultData.value?.total ?? 0) / faultFilter.size))

const newFaultOpen = ref(false)
const newFaultForm = reactive({ equipmentId: null as number | null, description: '' })
const submitFaultMut = useMutation({
  mutationFn: () =>
    submitFault({
      equipmentId: newFaultForm.equipmentId!,
      description: newFaultForm.description.trim(),
    }),
  onSuccess: () => {
    message.success('故障报修已登记')
    newFaultOpen.value = false
    newFaultForm.equipmentId = null
    newFaultForm.description = ''
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.faults })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '报修提交失败'),
})

// Fault Detail Modal
const faultDetailOpen = ref(false)
const currentFault = ref<FaultTicket | null>(null)
const detailLogsLoading = ref(false)
const detailLogs = ref<FaultLogItem[]>([])

const currentFaultEquipment = computed<Equipment | null>(() =>
  currentFault.value ? (equipmentMap.value.get(currentFault.value.equipmentId) ?? null) : null,
)

async function openFaultDetail(ticket: FaultTicket) {
  currentFault.value = ticket
  faultDetailOpen.value = true
  detailLogsLoading.value = true
  try {
    const res = await getFaultLogs(ticket.id)
    detailLogs.value = res.data.data ?? []
  } catch {
    detailLogs.value = []
  } finally {
    detailLogsLoading.value = false
  }
}

type FaultActionType = 'triage' | 'repair' | 'complete' | 'accept' | 'closure'
const faultActionOpen = ref(false)
const faultActionType = ref<FaultActionType>('triage')
const faultActionForm = reactive({
  severity: 'medium' as FaultSeverity,
  vendor: '',
  repairNote: '',
  acceptSuccess: true,
  acceptNote: '',
  closureRange: null as [string, string] | null,
  closureReason: '',
})

function openFaultAction(ticket: FaultTicket, type: FaultActionType) {
  currentFault.value = ticket
  faultActionType.value = type
  faultActionForm.severity = ticket.severity ?? 'medium'
  const eq = equipmentMap.value.get(ticket.equipmentId)
  faultActionForm.vendor = ticket.vendor || eq?.manufacturer || ''
  faultActionForm.repairNote = ticket.repairNote ?? ''
  faultActionForm.acceptSuccess = true
  faultActionForm.acceptNote = ''
  faultActionForm.closureRange = null
  faultActionForm.closureReason = `设备故障检修封闭：${ticket.equipmentName}`
  faultActionOpen.value = true
}

const faultActionMut = useMutation({
  mutationFn: async () => {
    const id = currentFault.value!.id
    switch (faultActionType.value) {
      case 'triage':
        return triageFault(id, { severity: faultActionForm.severity })
      case 'repair':
        return repairFault(id, { vendor: faultActionForm.vendor.trim() })
      case 'complete':
        return completeFault(id, { repairNote: faultActionForm.repairNote.trim() })
      case 'accept':
        return acceptFault(id, {
          success: faultActionForm.acceptSuccess,
          note:
            faultActionForm.acceptNote.trim() ||
            (faultActionForm.acceptSuccess ? '验收合格，恢复设备可用' : '验收不合格，退回继续维修'),
        })
      case 'closure':
        return createFaultClosure(id, {
          startAt: faultActionForm.closureRange![0],
          endAt: faultActionForm.closureRange![1],
          reason: faultActionForm.closureReason.trim(),
        })
    }
  },
  onSuccess: () => {
    message.success('故障工单状态已更新')
    faultActionOpen.value = false
    faultDetailOpen.value = false
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.faults })
    queryClient.invalidateQueries({ queryKey: ['equipment'] })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '操作失败'),
})

function submitFaultAction() {
  if (faultActionType.value === 'repair' && !faultActionForm.vendor.trim()) {
    message.warning('请填写承修厂商或维修人')
    return
  }
  if (faultActionType.value === 'complete' && !faultActionForm.repairNote.trim()) {
    message.warning('请填写维修处理说明')
    return
  }
  if (faultActionType.value === 'closure' && (!faultActionForm.closureRange || !faultActionForm.closureReason.trim())) {
    message.warning('请完整选择封闭时间段并填写事由')
    return
  }
  faultActionMut.mutate()
}

function openScrapFromFault(ticket: FaultTicket) {
  faultDetailOpen.value = false
  scrapForm.equipmentId = ticket.equipmentId
  scrapForm.handoverNo = `SCRAP-${new Date().getFullYear()}-${String(ticket.equipmentId).padStart(3, '0')}`
  scrapForm.reason = `故障工单 #${ticket.id} 经鉴定无法修复（${ticket.description}），申请办理设备报废。`
  scrapModalOpen.value = true
}

// ===== 2. Software & Hardware Updates =====
const { data: dueSoftwareRes, isLoading: loadingDueSoftware } = useQuery({
  queryKey: [...softwareKeys.dueUpdates],
  queryFn: () =>
    typeof getDueUpdateSoftware === 'function'
      ? getDueUpdateSoftware().then((r) => r.data.data)
      : Promise.resolve([]),
  enabled: computed(() => currentSection.value === 'updates'),
})

const { data: allSoftwareRes } = useQuery({
  queryKey: [...softwareKeys.root, 'maintenance-all'],
  queryFn: () =>
    typeof getSoftwareList === 'function'
      ? getSoftwareList({ page: 1, size: 50 }).then((r) => r.data.data)
      : Promise.resolve({ records: [], total: 0, page: 1, size: 50, pages: 0 }),
  enabled: computed(() => currentSection.value === 'updates'),
})

const { data: dueHardwareRes, isLoading: loadingDueHardware } = useQuery({
  queryKey: ['equipment', 'due-replacements'],
  queryFn: () =>
    typeof getDueReplacementEquipments === 'function'
      ? getDueReplacementEquipments().then((r) => r.data.data)
      : Promise.resolve([]),
  enabled: computed(() => currentSection.value === 'updates'),
})

const dueSoftwares = computed<LabSoftware[]>(() => dueSoftwareRes.value ?? [])
const allSoftwares = computed<LabSoftware[]>(() => allSoftwareRes.value?.records ?? [])
const dueHardwares = computed<Equipment[]>(() => dueHardwareRes.value ?? [])

// Hardware Replacement Detail Modal + Optional Lab Closure before scrap handover
const hwDetailOpen = ref(false)
const currentDueHw = ref<Equipment | null>(null)

function openHwDetail(eq: Equipment) {
  currentDueHw.value = eq
  hwDetailOpen.value = true
}

const hwClosureOpen = ref(false)
const hwClosureForm = reactive({
  labId: null as number | null,
  labName: '',
  range: null as [string, string] | null,
  reason: '',
})

function openHwClosureModal(eq: Equipment) {
  if (!eq.labId) {
    message.warning('该设备暂未关联实验室，可直接办理报废移交')
    return
  }
  hwClosureForm.labId = eq.labId
  hwClosureForm.labName = eq.labName || '所属实验室'
  hwClosureForm.range = null
  hwClosureForm.reason = `设备报废拆机与物资移交清场：${eq.name}`
  hwClosureOpen.value = true
}

const hwClosureMut = useMutation({
  mutationFn: () =>
    createLabClosure(hwClosureForm.labId!, {
      startAt: hwClosureForm.range![0],
      endAt: hwClosureForm.range![1],
      reason: hwClosureForm.reason.trim(),
    }),
  onSuccess: () => {
    message.success(`已为「${hwClosureForm.labName}」登记拆机搬运封闭时段`)
    hwClosureOpen.value = false
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '登记场地封闭失败，请检查时段是否与现有预约冲突'),
})

function submitHwClosure() {
  if (!hwClosureForm.labId || !hwClosureForm.range || !hwClosureForm.reason.trim()) {
    message.warning('请选择封闭时间段并填写事由')
    return
  }
  hwClosureMut.mutate()
}

function openScrapFromHardware(eq: Equipment) {
  hwDetailOpen.value = false
  scrapForm.equipmentId = eq.id
  scrapForm.handoverNo = `SCRAP-${new Date().getFullYear()}-${String(eq.id).padStart(3, '0')}`
  scrapForm.reason = `设备「${eq.name}」购入于 ${eq.purchaseDate || '早期批次'}，已达到 ${eq.serviceLifeYears ?? 10} 年定期更换年限，办理报废。`
  scrapModalOpen.value = true
}

// ===== 3. Consumables & Material Requisition Mapping =====
const stockFilter = reactive({ keyword: '', lowStock: false, page: 1, size: 10 })
const stockParams = computed(() => ({
  keyword: stockFilter.keyword.trim() || undefined,
  lowStock: stockFilter.lowStock ? true : undefined,
  page: stockFilter.page,
  size: stockFilter.size,
}))

const { data: stockData, isLoading: loadingStock } = useQuery({
  queryKey: [...maintenanceKeys.consumables, stockParams],
  queryFn: () => getConsumableList(stockParams.value).then((r) => r.data.data),
  enabled: computed(() => currentSection.value === 'consumables'),
})
const { data: lowStockData } = useQuery({
  queryKey: [...maintenanceKeys.consumables, 'low-stock'],
  queryFn: () => getLowStockConsumables().then((r) => r.data.data),
})

const consumables = computed(() => stockData.value?.records ?? [])
const stockPageCount = computed(() => Math.ceil((stockData.value?.total ?? 0) / stockFilter.size))
const lowStockCount = computed(() => lowStockData.value?.length ?? 0)

const stockModalOpen = ref(false)
const editingStock = ref<ConsumableStock | null>(null)
const stockForm = reactive({ name: '', unit: '件', quantity: 20, warningThreshold: 5 })

function openCreateStock() {
  editingStock.value = null
  stockForm.name = ''
  stockForm.unit = '件'
  stockForm.quantity = 20
  stockForm.warningThreshold = 5
  stockModalOpen.value = true
}

function openEditStock(item: ConsumableStock) {
  editingStock.value = item
  stockForm.name = item.name
  stockForm.unit = item.unit
  stockForm.quantity = item.quantity
  stockForm.warningThreshold = item.warningThreshold
  stockModalOpen.value = true
}

const saveStockMut = useMutation({
  mutationFn: () =>
    editingStock.value
      ? updateConsumable(editingStock.value.id, {
          name: stockForm.name.trim(),
          unit: stockForm.unit.trim(),
          warningThreshold: stockForm.warningThreshold,
        })
      : createConsumable({
          name: stockForm.name.trim(),
          unit: stockForm.unit.trim(),
          quantity: stockForm.quantity,
          warningThreshold: stockForm.warningThreshold,
        }),
  onSuccess: () => {
    message.success(editingStock.value ? '耗材信息已更新' : '新增耗材成功')
    stockModalOpen.value = false
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.consumables })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '保存耗材失败'),
})

const moveModalOpen = ref(false)
const moveType = ref<'in' | 'out'>('in')
const moveTarget = ref<ConsumableStock | null>(null)
const moveForm = reactive({ quantity: 1, reason: '' })

function openStockMove(item: ConsumableStock, type: 'in' | 'out') {
  moveTarget.value = item
  moveType.value = type
  moveForm.quantity = 1
  moveForm.reason = type === 'in' ? '物资管理部门领用补库' : '实验教学日常领用'
  moveModalOpen.value = true
}

const stockMoveMut = useMutation({
  mutationFn: () =>
    moveType.value === 'in'
      ? stockInConsumable(moveTarget.value!.id, { quantity: moveForm.quantity, reason: moveForm.reason.trim() })
      : stockOutConsumable(moveTarget.value!.id, { quantity: moveForm.quantity, reason: moveForm.reason.trim() }),
  onSuccess: () => {
    message.success(moveType.value === 'in' ? '入库登记成功' : '出库登记成功')
    moveModalOpen.value = false
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.consumables })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '库存变更失败'),
})

const movementsOpen = ref(false)
const movementsList = ref<ConsumableMovement[]>([])
async function viewMovements(item: ConsumableStock) {
  moveTarget.value = item
  movementsOpen.value = true
  try {
    const res = await getConsumableMovements(item.id)
    movementsList.value = res.data.data ?? []
  } catch {
    message.error('获取库存流水失败')
  }
}

// Admin Material Replenishment / Requisition Modal
const adminMatModalOpen = ref(false)
const adminMatForm = reactive({ itemName: '', quantity: 10, purpose: '' })

function openAdminReplenish(stock?: ConsumableStock) {
  adminMatForm.itemName = stock ? stock.name : ''
  adminMatForm.quantity = stock ? Math.max(10, stock.warningThreshold * 2) : 10
  adminMatForm.purpose = stock
    ? `低库存补库申报：当前库存 ${stock.quantity} ${stock.unit}（低于阈值 ${stock.warningThreshold} ${stock.unit}），向校内物资管理部门申报补库`
    : '实验室日常运行耗材补库，向校内物资管理部门申报'
  adminMatModalOpen.value = true
}

const adminSubmitMatMut = useMutation({
  mutationFn: () =>
    submitMaterialRequest({
      itemName: adminMatForm.itemName.trim(),
      quantity: adminMatForm.quantity,
      purpose: adminMatForm.purpose.trim(),
    }),
  onSuccess: () => {
    message.success('补库申报已生成，请向校内物资管理部门提交后登记物资申报序号')
    adminMatModalOpen.value = false
    consumableSubTab.value = 'requests'
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.materialRequests })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '发起补库申报失败'),
})

// Material Requests (Minimalist list + detail modal)
const matFilter = reactive({ status: null as MaterialRequestStatus | null, page: 1, size: 10 })
const matParams = computed(() => ({
  status: matFilter.status ?? undefined,
  page: matFilter.page,
  size: matFilter.size,
}))

const { data: matData, isLoading: loadingMats } = useQuery({
  queryKey: [...maintenanceKeys.materialRequests, matParams],
  queryFn: () => getAllMaterialRequests(matParams.value).then((r) => r.data.data),
  enabled: computed(() => currentSection.value === 'consumables'),
})
const materials = computed(() => matData.value?.records ?? [])
const matPageCount = computed(() => Math.ceil((matData.value?.total ?? 0) / matFilter.size))

const matDetailOpen = ref(false)
const currentMat = ref<MaterialRequestItem | null>(null)

function openMatDetail(item: MaterialRequestItem) {
  currentMat.value = item
  matDetailOpen.value = true
}

const matActionOpen = ref(false)
const matActionMode = ref<'link' | 'complete'>('link')
const matActionInput = ref('')

function openMatAction(item: MaterialRequestItem, mode: 'link' | 'complete') {
  currentMat.value = item
  matActionMode.value = mode
  matActionInput.value = mode === 'link' ? (item.externalOrderNo ?? '') : ''
  matActionOpen.value = true
}

const issueMatMut = useMutation({
  mutationFn: (id: number) => issueMaterialRequest(id),
  onSuccess: () => {
    message.success('已同意发放并自动扣减实验室库存')
    matDetailOpen.value = false
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.materialRequests })
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.consumables })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '发放失败，请检查库存余量'),
})

const matActionMut = useMutation({
  mutationFn: () =>
    matActionMode.value === 'link'
      ? linkMaterialRequest(currentMat.value!.id, { externalOrderNo: matActionInput.value.trim() })
      : completeMaterialRequest(currentMat.value!.id, { resultNote: matActionInput.value.trim() }),
  onSuccess: () => {
    message.success(matActionMode.value === 'link' ? '物资申报序号已登记' : '已确认到库并同步更新匹配耗材库存')
    matActionOpen.value = false
    matDetailOpen.value = false
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.materialRequests })
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.consumables })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '处理失败'),
})

// ===== 4. Scraps =====
const scrapPage = ref(1)
const { data: scrapData, isLoading: loadingScraps } = useQuery({
  queryKey: [...maintenanceKeys.scraps, scrapPage],
  queryFn: () => getScrapList({ page: scrapPage.value, size: 10 }).then((r) => r.data.data),
  enabled: computed(() => currentSection.value === 'scraps'),
})
const scraps = computed(() => scrapData.value?.records ?? [])
const scrapPageCount = computed(() => Math.ceil((scrapData.value?.total ?? 0) / 10))

const scrapModalOpen = ref(false)
const scrapForm = reactive({ equipmentId: null as number | null, handoverNo: '', reason: '' })
const createScrapMut = useMutation({
  mutationFn: () =>
    createEquipmentScrap(scrapForm.equipmentId!, {
      handoverNo: scrapForm.handoverNo.trim(),
      reason: scrapForm.reason.trim(),
    }),
  onSuccess: () => {
    const scrappedEq = scrapForm.equipmentId ? equipmentMap.value.get(scrapForm.equipmentId) : null
    const labId = scrappedEq?.labId ?? null
    const labName = scrappedEq?.labName ?? ''
    const remainingInLab = labId
      ? equipmentRecords.value.filter((e) => e.labId === labId && e.id !== scrapForm.equipmentId && e.status !== 'scrapped').length
      : -1

    message.success('设备已办理报废，记录已同步至报废页面')
    scrapModalOpen.value = false
    scrapForm.equipmentId = null
    scrapForm.handoverNo = ''
    scrapForm.reason = ''
    scrapPage.value = 1
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.scraps })
    queryClient.invalidateQueries({ queryKey: ['equipment'] })
    queryClient.invalidateQueries({ queryKey: ['labs'] })
    queryClient.invalidateQueries({ queryKey: maintenanceKeys.faults })

    if (currentSection.value !== 'scraps') {
      router.push('/admin/maintenance/scraps')
    }

    if (labId && remainingInLab === 0) {
      dialog.warning({
        title: '实验室有效设备已归零',
        content: `「${labName}」已无剩余在用设备，是否立即前往该实验室详情页将其状态调整为「维护中」或「已关闭」？`,
        positiveText: '前往调整实验室状态',
        negativeText: '暂不调整',
        onPositiveClick: () => router.push(`/admin/labs/${labId}`),
      })
    }
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '登记报废失败'),
})
</script>

<template>
  <div class="space-y-5">
    <!-- ==================== SECTION 1: 故障报修 ==================== -->
    <template v-if="currentSection === 'faults'">
      <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
        <div class="flex items-center gap-3.5">
          <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
            <NIcon :size="22"><BuildOutline /></NIcon>
          </div>
          <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">故障报修</h1>
        </div>
        <NButton type="primary" @click="newFaultOpen = true">
          <template #icon><NIcon><AddOutline /></NIcon></template>
          新建故障报修
        </NButton>
      </div>

      <div class="nb-card p-5 space-y-4">
        <div class="flex items-center gap-3 flex-wrap">
          <NSelect
            v-model:value="faultFilter.status"
            clearable
            placeholder="全部工单状态"
            :consistent-menu-width="false"
            :style="{ width: '176px' }"
            :options="[
              { label: '待维修', value: 'reported' },
              { label: '维修中（已定级）', value: 'triaged' },
              { label: '维修中', value: 'repairing' },
              { label: '待验收', value: 'awaiting_acceptance' },
              { label: '已修复', value: 'closed' },
            ]"
            @update:value="faultFilter.page = 1"
          />
        </div>

        <NSpin :show="loadingFaults">
          <NResult v-if="faultError" status="error" title="报修列表加载失败" />
          <div v-else-if="faults.length" class="space-y-2.5">
            <div
              v-for="t in faults"
              :key="t.id"
              class="rounded-xl border border-nb bg-surface px-5 py-3.5 flex items-center justify-between gap-3 hover:border-teal-500/40 transition-colors cursor-pointer"
              @click="openFaultDetail(t)"
            >
              <div class="flex items-center gap-2.5 flex-wrap min-w-0">
                <span class="font-semibold text-nb truncate">{{ t.equipmentName }}</span>
                <span class="text-xs text-nb-muted truncate">
                  {{ t.labName }}<template v-if="t.labLocation"> · {{ t.labLocation }}</template>
                </span>
                <NTag :type="getFaultStatusType(t.status)" size="small">
                  {{ getFaultStatusLabel(t.status) }}
                </NTag>
              </div>
              <NButton size="small" type="primary" ghost class="shrink-0" @click.stop="openFaultDetail(t)">
                <template #icon><NIcon><EyeOutline /></NIcon></template>
                查看详情
              </NButton>
            </div>
          </div>
          <div v-else class="py-12 text-center text-sm text-nb-muted">暂无故障报修工单</div>
        </NSpin>

        <div v-if="faultPageCount > 1" class="flex justify-center pt-2">
          <NPagination :page="faultFilter.page" :page-count="faultPageCount" @update:page="(p: number) => { faultFilter.page = p }" />
        </div>
      </div>
    </template>

    <!-- ==================== SECTION 2: 软硬件更新 ==================== -->
    <template v-else-if="currentSection === 'updates'">
      <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
        <div class="flex items-center gap-3.5">
          <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
            <NIcon :size="22"><CloudDownloadOutline /></NIcon>
          </div>
          <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">软硬件更新</h1>
        </div>
        <NButton secondary type="primary" @click="router.push('/admin/software')">
          <template #icon><NIcon><AppsOutline /></NIcon></template>
          软件管理台账
        </NButton>
      </div>

      <NAlert v-if="dueSoftwares.length > 0 || dueHardwares.length > 0" type="warning" :bordered="false">
        当前共有 <strong>{{ dueSoftwares.length }}</strong> 款实验软件到达更新周期，<strong>{{ dueHardwares.length }}</strong> 台硬件设备达到定期更换年限。
      </NAlert>

      <!-- Minimalist Due Software List -->
      <div class="nb-card p-5 space-y-3.5">
        <div class="flex items-center justify-between">
          <h2 class="text-base font-semibold text-nb">待更新软件预警清单</h2>
          <span class="text-xs text-nb-muted tabular-nums">在库 {{ allSoftwares.length }} 款</span>
        </div>

        <NSpin :show="loadingDueSoftware">
          <div v-if="dueSoftwares.length" class="space-y-2.5">
            <div
              v-for="sw in dueSoftwares"
              :key="sw.id"
              class="rounded-xl border border-amber-300/60 dark:border-amber-500/30 bg-amber-50/40 dark:bg-amber-500/10 px-5 py-3.5 flex items-center justify-between gap-3 cursor-pointer"
              @click="router.push(`/admin/software/${sw.id}`)"
            >
              <div class="flex items-center gap-2.5 flex-wrap min-w-0">
                <span class="font-semibold text-nb truncate">{{ sw.name }}</span>
                <NTag size="small" :bordered="false" class="tabular-nums">{{ sw.version }}</NTag>
                <NTag :type="sw.status === 'overdue' ? 'error' : 'warning'" size="small">
                  {{
                    sw.status === 'overdue'
                      ? `已超期 ${Math.abs(sw.daysUntilUpdate ?? 0)} 天`
                      : `剩余 ${sw.daysUntilUpdate ?? 0} 天`
                  }}
                </NTag>
              </div>
              <NButton size="small" type="primary" ghost class="shrink-0" @click.stop="router.push(`/admin/software/${sw.id}`)">
                <template #icon><NIcon><EyeOutline /></NIcon></template>
                查看详情
              </NButton>
            </div>
          </div>
          <div v-else class="py-8 text-center text-sm text-nb-muted">
            当前所有实验软件均在有效更新周期内
          </div>
        </NSpin>
      </div>

      <!-- Minimalist Periodic Hardware Replacement Alert List -->
      <div class="nb-card p-5 space-y-3.5">
        <div class="flex items-center justify-between gap-3">
          <div class="flex items-center gap-2">
            <NIcon :size="18" class="text-primary"><HardwareChipOutline /></NIcon>
            <h2 class="text-base font-semibold text-nb">硬件定期更换预警清单</h2>
          </div>
          <span class="text-xs text-nb-muted">可按需先封场拆机，再办理报废</span>
        </div>

        <NSpin :show="loadingDueHardware">
          <div v-if="dueHardwares.length" class="space-y-2.5">
            <div
              v-for="eq in dueHardwares"
              :key="eq.id"
              class="rounded-xl border border-rose-300/60 dark:border-rose-500/30 bg-rose-50/40 dark:bg-rose-500/10 px-5 py-3.5 flex items-center justify-between gap-3 cursor-pointer"
              @click="openHwDetail(eq)"
            >
              <div class="flex items-center gap-2.5 flex-wrap min-w-0">
                <span class="font-semibold text-nb truncate">{{ eq.name }}</span>
                <span class="text-xs text-nb-muted truncate">{{ eq.labName || '待分配池' }}</span>
                <NTag :type="(eq.daysUntilReplacement ?? 0) < 0 ? 'error' : 'warning'" size="small">
                  {{
                    (eq.daysUntilReplacement ?? 0) < 0
                      ? `已超服役年限 ${Math.abs(eq.daysUntilReplacement ?? 0)} 天`
                      : `临期更换 · 剩 ${eq.daysUntilReplacement ?? 0} 天`
                  }}
                </NTag>
              </div>
              <NButton size="small" type="primary" ghost class="shrink-0" @click.stop="openHwDetail(eq)">
                <template #icon><NIcon><EyeOutline /></NIcon></template>
                查看详情
              </NButton>
            </div>
          </div>
          <div v-else class="py-8 text-center text-sm text-nb-muted">
            暂无到达定期更换年限的硬件设备
          </div>
        </NSpin>
      </div>
    </template>

    <!-- ==================== SECTION 3: 耗材管理 ==================== -->
    <template v-else-if="currentSection === 'consumables'">
      <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
        <div class="flex items-center gap-3.5">
          <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
            <NIcon :size="22"><CubeOutline /></NIcon>
          </div>
          <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">耗材管理</h1>
        </div>
        <div class="flex items-center gap-2.5 flex-wrap">
          <NButton type="primary" @click="openAdminReplenish()">
            <template #icon><NIcon><DocumentTextOutline /></NIcon></template>
            发起物资申报
          </NButton>
        </div>
      </div>

      <NAlert v-if="lowStockCount > 0" type="warning" :bordered="false">
        库存预警：当前共有 <strong>{{ lowStockCount }}</strong> 项耗材库存低于或等于安全阈值，可直接点击卡片上的「申报补库」向校内物资管理部门申报。
      </NAlert>

      <div class="nb-card p-5">
        <NTabs v-model:value="consumableSubTab" type="line" animated>
          <NTabPane name="stock" tab="耗材库存与出入库">
            <div class="space-y-4 pt-2">
              <div class="flex items-center justify-between gap-3 flex-wrap">
                <div class="flex items-center gap-3 flex-wrap">
                  <NInput
                    v-model:value="stockFilter.keyword"
                    clearable
                    placeholder="搜索耗材名称"
                    :style="{ width: '240px' }"
                    @keyup.enter="stockFilter.page = 1"
                  >
                    <template #prefix><NIcon :size="15"><SearchOutline /></NIcon></template>
                  </NInput>
                  <label class="inline-flex items-center gap-2 text-sm text-nb-secondary">
                    <NSwitch v-model:value="stockFilter.lowStock" @update:value="stockFilter.page = 1" />
                    仅看低库存预警
                  </label>
                </div>
              </div>

              <NSpin :show="loadingStock">
                <div v-if="consumables.length" class="grid grid-cols-1 md:grid-cols-2 gap-3">
                  <div
                    v-for="item in consumables"
                    :key="item.id"
                    class="rounded-xl border border-nb bg-surface p-4 flex items-center justify-between gap-3"
                  >
                    <div>
                      <div class="flex items-center gap-2 flex-wrap">
                        <span
                          v-if="item.materialCode"
                          class="px-1.5 py-0.5 rounded bg-surface-alt border border-nb text-[11px] font-mono text-nb-secondary"
                        >
                          {{ item.materialCode }}
                        </span>
                        <span class="font-semibold text-nb">{{ item.name }}</span>
                        <NTag v-if="item.lowStock" type="error" size="small">
                          <template #icon><NIcon><AlertCircleOutline /></NIcon></template>
                          库存预警
                        </NTag>
                      </div>
                      <p class="text-sm text-nb-secondary mt-1 tabular-nums">
                        当前库存：<strong class="text-nb">{{ item.quantity }}</strong> {{ item.unit }}
                        · 预警阈值：{{ item.warningThreshold }} {{ item.unit }}
                      </p>
                    </div>
                    <div class="flex flex-wrap gap-1.5 justify-end">
                      <NButton v-if="item.lowStock" size="tiny" type="warning" secondary @click="openAdminReplenish(item)">
                        申报补库
                      </NButton>
                      <NButton size="tiny" type="primary" secondary @click="openStockMove(item, 'in')">入库</NButton>
                      <NButton size="tiny" secondary @click="openStockMove(item, 'out')">出库</NButton>
                      <NButton size="tiny" quaternary @click="openEditStock(item)">编辑</NButton>
                      <NButton size="tiny" quaternary @click="viewMovements(item)">流水</NButton>
                    </div>
                  </div>
                </div>
                <div v-else class="py-12 text-center text-sm text-nb-muted">暂无耗材台账</div>
              </NSpin>

              <div v-if="stockPageCount > 1" class="flex justify-center pt-2">
                <NPagination :page="stockFilter.page" :page-count="stockPageCount" @update:page="(p: number) => { stockFilter.page = p }" />
              </div>
            </div>
          </NTabPane>

          <NTabPane name="requests" tab="耗材申购与物资申报">
            <div class="space-y-4 pt-2">
              <div class="flex items-center justify-between gap-3 flex-wrap">
                <NSelect
                  v-model:value="matFilter.status"
                  clearable
                  placeholder="全部状态"
                  :consistent-menu-width="false"
                  :style="{ width: '176px' }"
                  :options="[
                    { label: '待处理', value: 'submitted' },
                    { label: '已申报待到库', value: 'linked' },
                    { label: '已到库', value: 'completed' },
                    { label: '已撤回', value: 'cancelled' },
                  ]"
                  @update:value="matFilter.page = 1"
                />
                <NButton size="small" secondary type="primary" @click="openAdminReplenish()">
                  <template #icon><NIcon><AddOutline /></NIcon></template>
                  发起物资补库申报
                </NButton>
              </div>

              <NSpin :show="loadingMats">
                <div v-if="materials.length" class="space-y-2.5">
                  <div
                    v-for="m in materials"
                    :key="m.id"
                    class="rounded-xl border border-nb bg-surface px-5 py-3.5 flex items-center justify-between gap-3 hover:border-teal-500/40 transition-colors cursor-pointer"
                    @click="openMatDetail(m)"
                  >
                    <div class="flex items-center gap-2.5 flex-wrap min-w-0">
                      <span class="font-semibold text-nb truncate">{{ m.itemName }}</span>
                      <NTag size="small" :bordered="false" class="tabular-nums">× {{ m.quantity }}</NTag>
                      <NTag
                        :type="m.status === 'completed' ? 'success' : m.status === 'linked' ? 'info' : m.status === 'submitted' ? 'warning' : 'default'"
                        size="small"
                      >
                        {{ MATERIAL_STATUS_LABELS[m.status] ?? m.status }}
                      </NTag>
                    </div>
                    <div class="flex items-center gap-2 shrink-0" @click.stop>
                      <NButton
                        v-if="m.status === 'submitted'"
                        size="small"
                        type="primary"
                        :loading="issueMatMut.isPending.value"
                        @click="issueMatMut.mutate(m.id)"
                      >
                        同意发放
                      </NButton>
                      <NButton size="small" type="primary" ghost @click="openMatDetail(m)">
                        <template #icon><NIcon><EyeOutline /></NIcon></template>
                        查看详情
                      </NButton>
                    </div>
                  </div>
                </div>
                <div v-else class="py-12 text-center text-sm text-nb-muted">暂无耗材申购与物资申报记录</div>
              </NSpin>

              <div v-if="matPageCount > 1" class="flex justify-center pt-2">
                <NPagination :page="matFilter.page" :page-count="matPageCount" @update:page="(p: number) => { matFilter.page = p }" />
              </div>
            </div>
          </NTabPane>
        </NTabs>
      </div>
    </template>

    <!-- ==================== SECTION 4: 报废移交 ==================== -->
    <template v-else-if="currentSection === 'scraps'">
      <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
        <div class="flex items-center gap-3.5">
          <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
            <NIcon :size="22"><HammerOutline /></NIcon>
          </div>
          <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">报废移交</h1>
        </div>
        <NButton type="primary" @click="scrapModalOpen = true">
          <template #icon><NIcon><AddOutline /></NIcon></template>
          登记设备报废
        </NButton>
      </div>

      <div class="nb-card p-5 space-y-4">
        <NSpin :show="loadingScraps">
          <div v-if="scraps.length" class="space-y-3">
            <div
              v-for="s in scraps"
              :key="s.id"
              class="rounded-xl border border-nb bg-surface px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
            >
              <div>
                <div class="flex items-center gap-2 flex-wrap">
                  <span class="font-semibold text-nb">{{ s.equipmentName }}</span>
                  <NTag
                    v-if="equipmentMap.get(s.equipmentId)?.serialNumber"
                    size="small"
                    :bordered="false"
                    class="font-mono"
                  >
                    {{ equipmentMap.get(s.equipmentId)?.serialNumber }}
                  </NTag>
                  <NTag size="small" type="error" :bordered="false" class="tabular-nums">报废单号 {{ s.handoverNo }}</NTag>
                </div>
                <p v-if="equipmentMap.get(s.equipmentId)?.labName" class="text-xs text-nb-muted mt-1">
                  原属实验室：{{ equipmentMap.get(s.equipmentId)?.labName }}
                </p>
                <p class="text-sm text-nb-secondary mt-1">报废原因：{{ s.reason }}</p>
              </div>
              <div class="text-xs text-nb-muted tabular-nums sm:text-right">
                <div>经办人：{{ s.operatorName }}</div>
                <div class="mt-0.5">{{ formatDateTime(s.createdAt) }}</div>
              </div>
            </div>
          </div>
          <div v-else class="py-12 text-center text-sm text-nb-muted">暂无设备报废移交记录</div>
        </NSpin>

        <div v-if="scrapPageCount > 1" class="flex justify-center pt-2">
          <NPagination :page="scrapPage" :page-count="scrapPageCount" @update:page="(p: number) => { scrapPage = p }" />
        </div>
      </div>
    </template>

    <!-- ==================== DETAIL & ACTION MODALS ==================== -->

    <!-- Fault Detail Modal (Closed-loop workflow + Chinese logs) -->
    <NModal v-model:show="faultDetailOpen" preset="card" title="故障工单详情与处理" class="max-w-2xl">
      <div v-if="currentFault" class="space-y-4">
        <div class="flex items-center justify-between gap-2 flex-wrap">
          <div class="flex items-center gap-2 flex-wrap">
            <span class="text-base font-semibold text-nb">{{ currentFault.equipmentName }}</span>
            <span class="text-xs text-nb-muted">
              {{ currentFault.labName }}<template v-if="currentFault.labLocation"> · {{ currentFault.labLocation }}</template>
            </span>
            <NTag :type="getFaultStatusType(currentFault.status)" size="small">
              {{ getFaultStatusLabel(currentFault.status) }}
            </NTag>
            <NTag v-if="currentFault.severity" size="small" :bordered="false">
              {{ SEVERITY_LABELS[currentFault.severity] }}
            </NTag>
            <NTag v-if="currentFault.closureId" size="small" type="error" :bordered="false">
              已封闭场地 #{{ currentFault.closureId }}
            </NTag>
          </div>
          <span class="text-xs text-nb-muted tabular-nums">{{ formatDateTime(currentFault.createdAt) }}</span>
        </div>

        <div class="rounded-xl border border-nb bg-surface-alt/50 p-4 space-y-2 text-sm">
          <p><span class="text-nb-secondary">故障描述：</span><span class="text-nb">{{ currentFault.description }}</span></p>
          <p class="text-xs text-nb-secondary">
            报修人：{{ currentFault.reporterName }}
            <template v-if="currentFault.vendor"> · 承修单位：{{ currentFault.vendor }}</template>
            <template v-if="currentFault.repairNote"> · 维修说明：{{ currentFault.repairNote }}</template>
          </p>
        </div>

        <!-- Auto-loaded Equipment Vendor Contact -->
        <div v-if="currentFaultEquipment" class="rounded-xl border border-teal-500/25 bg-teal-50/40 dark:bg-teal-500/10 p-4 space-y-1.5 text-xs">
          <p class="font-semibold text-nb text-sm">设备厂商售后信息</p>
          <p class="text-nb-secondary">
            生产厂家：<strong class="text-nb">{{ currentFaultEquipment.manufacturer || '未登记' }}</strong>
            <template v-if="currentFaultEquipment.model"> · 型号：{{ currentFaultEquipment.model }}</template>
            <template v-if="currentFaultEquipment.serialNumber"> · 序列号：{{ currentFaultEquipment.serialNumber }}</template>
          </p>
          <p class="text-nb-secondary tabular-nums">
            售后联系人：{{ currentFaultEquipment.vendorContact || '未登记' }} · 联系方式：{{ currentFaultEquipment.vendorPhone || '未登记' }}
          </p>
        </div>

        <!-- Action Buttons -->
        <div class="flex flex-wrap items-center gap-2 pt-1">
          <NButton v-if="isFaultReported(currentFault.status)" size="small" type="primary" @click="openFaultAction(currentFault, 'triage')">
            开始维修（受理定级）
          </NButton>
          <NButton v-if="currentFault.status === 'triaged'" size="small" type="primary" @click="openFaultAction(currentFault, 'repair')">
            联系厂商送修
          </NButton>
          <NButton v-if="currentFault.status === 'repairing'" size="small" type="primary" @click="openFaultAction(currentFault, 'complete')">
            维修完成
          </NButton>
          <NButton v-if="isFaultAwaiting(currentFault.status)" size="small" type="primary" @click="openFaultAction(currentFault, 'accept')">
            验收恢复
          </NButton>
          <NButton
            v-if="!isFaultClosed(currentFault.status) && !currentFault.closureId"
            size="small"
            secondary
            type="warning"
            @click="openFaultAction(currentFault, 'closure')"
          >
            <template #icon><NIcon><LockClosedOutline /></NIcon></template>
            封闭场地
          </NButton>
          <NButton
            v-if="!isFaultClosed(currentFault.status)"
            size="small"
            type="error"
            ghost
            @click="openScrapFromFault(currentFault)"
          >
            <template #icon><NIcon><HammerOutline /></NIcon></template>
            无法修复 → 转报废移交
          </NButton>
        </div>

        <!-- Chinese Flow Logs -->
        <div class="pt-2 border-t border-nb space-y-2">
          <p class="text-xs font-semibold text-nb-secondary">处理流转记录</p>
          <NSpin :show="detailLogsLoading">
            <div v-if="detailLogs.length" class="space-y-2 max-h-48 overflow-y-auto">
              <div v-for="l in detailLogs" :key="l.id" class="rounded-lg border border-nb p-2.5 text-xs">
                <div class="flex items-center justify-between gap-2">
                  <span class="font-medium text-nb">
                    {{ getFaultActionLabel(l.action) }}（{{ getFaultStatusLabel(l.fromStatus) }} → {{ getFaultStatusLabel(l.toStatus) }}）
                  </span>
                  <span class="text-nb-muted tabular-nums shrink-0">{{ formatDateTime(l.createdAt) }}</span>
                </div>
                <p class="text-nb-secondary mt-0.5">操作人：{{ l.operatorName }} <template v-if="l.note">· {{ l.note }}</template></p>
              </div>
            </div>
            <p v-else class="text-xs text-nb-muted py-3 text-center">暂无流转记录</p>
          </NSpin>
        </div>
      </div>
    </NModal>

    <!-- Hardware Replacement Detail Modal (with optional Lab Closure before Scrap) -->
    <NModal v-model:show="hwDetailOpen" preset="card" title="硬件定期更换详情" class="max-w-lg">
      <div v-if="currentDueHw" class="space-y-4 text-sm">
        <div class="flex items-center justify-between gap-2 flex-wrap">
          <span class="text-base font-semibold text-nb">{{ currentDueHw.name }}</span>
          <NTag :type="(currentDueHw.daysUntilReplacement ?? 0) < 0 ? 'error' : 'warning'" size="small">
            {{
              (currentDueHw.daysUntilReplacement ?? 0) < 0
                ? `已超年限 ${Math.abs(currentDueHw.daysUntilReplacement ?? 0)} 天`
                : `剩余 ${currentDueHw.daysUntilReplacement ?? 0} 天`
            }}
          </NTag>
        </div>
        <div class="rounded-xl border border-nb bg-surface-alt/50 p-4 space-y-2 text-xs text-nb-secondary">
          <p>所属实验室：<strong class="text-nb">{{ currentDueHw.labName || '待分配池' }}</strong></p>
          <p class="tabular-nums">设备型号：{{ currentDueHw.model }} · 序列号：{{ currentDueHw.serialNumber }}</p>
          <p class="tabular-nums">
            购入日期：{{ currentDueHw.purchaseDate || '未记录' }} · 规定服役年限：{{ currentDueHw.serviceLifeYears ?? 10 }} 年 · 计划更换日期：{{ currentDueHw.replacementDueDate || '—' }}
          </p>
          <p v-if="currentDueHw.manufacturer">
            生产厂家：{{ currentDueHw.manufacturer }}
            <template v-if="currentDueHw.vendorPhone">（{{ currentDueHw.vendorPhone }}）</template>
          </p>
          <p v-if="currentDueHw.description">设备说明：{{ currentDueHw.description }}</p>
        </div>
        <p class="text-xs text-nb-muted">
          提示：大型或批量设备需拆机搬运清场时，可先点击「封闭相关场地」登记维护时段；小型设备可直接办理报废。
        </p>
        <div class="flex justify-end gap-2 flex-wrap pt-1">
          <NButton @click="hwDetailOpen = false">关闭</NButton>
          <NButton v-if="currentDueHw.labId" secondary type="warning" @click="openHwClosureModal(currentDueHw)">
            <template #icon><NIcon><LockClosedOutline /></NIcon></template>
            封闭相关场地
          </NButton>
          <NButton type="error" @click="openScrapFromHardware(currentDueHw)">
            <template #icon><NIcon><HammerOutline /></NIcon></template>
            办理报废
          </NButton>
        </div>
      </div>
    </NModal>

    <!-- Hardware Scrap Lab Closure Modal -->
    <NModal v-model:show="hwClosureOpen" preset="card" title="封闭相关实验室场地（拆机与物资移交清场）" class="max-w-lg">
      <NForm label-placement="top">
        <NFormItem label="封闭实验室">
          <NInput :value="hwClosureForm.labName" readonly />
        </NFormItem>
        <NFormItem label="拆机搬运封闭时间段" required>
          <NDatePicker
            v-model:formatted-value="hwClosureForm.range"
            type="datetimerange"
            value-format="yyyy-MM-dd'T'HH:mm:ss"
            class="w-full"
          />
        </NFormItem>
        <NFormItem label="封闭事由" required>
          <NInput v-model:value="hwClosureForm.reason" type="textarea" :rows="2" />
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex justify-end gap-2">
          <NButton @click="hwClosureOpen = false">取消</NButton>
          <NButton type="primary" :loading="hwClosureMut.isPending.value" @click="submitHwClosure">确认封闭场地</NButton>
        </div>
      </template>
    </NModal>

    <!-- Material Request Detail Modal -->
    <NModal v-model:show="matDetailOpen" preset="card" title="耗材申购与物资申报详情" class="max-w-lg">
      <div v-if="currentMat" class="space-y-4 text-sm">
        <div class="flex items-center justify-between gap-2 flex-wrap">
          <div class="flex items-center gap-2">
            <span class="text-base font-semibold text-nb">{{ currentMat.itemName }}</span>
            <NTag size="small" :bordered="false" class="tabular-nums">× {{ currentMat.quantity }}</NTag>
          </div>
          <NTag
            :type="currentMat.status === 'completed' ? 'success' : currentMat.status === 'linked' ? 'info' : currentMat.status === 'submitted' ? 'warning' : 'default'"
            size="small"
          >
            {{ MATERIAL_STATUS_LABELS[currentMat.status] ?? currentMat.status }}
          </NTag>
        </div>

        <div class="rounded-xl border border-nb bg-surface-alt/50 p-4 space-y-2 text-xs text-nb-secondary">
          <p>申报人：<strong class="text-nb">{{ currentMat.requesterName }}</strong> · 提交时间：{{ formatDateTime(currentMat.createdAt) }}</p>
          <p>用途说明：<span class="text-nb">{{ currentMat.purpose }}</span></p>
          <p v-if="currentMat.externalOrderNo" class="tabular-nums">
            校内物资申报序号：<strong class="text-primary">{{ currentMat.externalOrderNo }}</strong>
          </p>
          <p v-if="currentMat.resultNote">到库说明：<span class="text-nb">{{ currentMat.resultNote }}</span></p>
        </div>

        <div class="flex justify-end gap-2 pt-1 flex-wrap">
          <NButton @click="matDetailOpen = false">关闭</NButton>
          <NButton
            v-if="currentMat.status === 'submitted'"
            type="primary"
            :loading="issueMatMut.isPending.value"
            @click="issueMatMut.mutate(currentMat.id)"
          >
            同意发放（扣减库存）
          </NButton>
          <NButton v-if="currentMat.status === 'submitted'" secondary @click="openMatAction(currentMat, 'link')">
            <template #icon><NIcon><DocumentTextOutline /></NIcon></template>
            登记外部采购序号
          </NButton>
          <NButton
            v-if="currentMat.status === 'linked'"
            type="primary"
            @click="openMatAction(currentMat, 'complete')"
          >
            确认到库
          </NButton>
        </div>
      </div>
    </NModal>

    <!-- Admin Replenishment Modal -->
    <NModal v-model:show="adminMatModalOpen" preset="card" title="发起耗材补库物资申报" class="max-w-md">
      <NForm label-placement="top">
        <NFormItem label="选择物资目录中的标准耗材" required>
          <NSelect
            v-model:value="adminMatForm.itemName"
            :options="consumables.map((c) => ({
              label: `${c.materialCode ? `[${c.materialCode}] ` : ''}${c.name}（当前 ${c.quantity} / 阈值 ${c.warningThreshold} ${c.unit}）`,
              value: c.name,
            }))"
            filterable
            clearable
            placeholder="请从物资库标准目录中选择耗材"
          />
        </NFormItem>
        <NFormItem label="申报数量" required>
          <NInputNumber v-model:value="adminMatForm.quantity" :min="1" :max="1000" class="w-full" />
        </NFormItem>
        <NFormItem label="补库用途说明" required>
          <NInput v-model:value="adminMatForm.purpose" type="textarea" :rows="3" maxlength="500" />
        </NFormItem>
        <div class="flex justify-end gap-2">
          <NButton @click="adminMatModalOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!adminMatForm.itemName.trim() || !adminMatForm.purpose.trim()"
            :loading="adminSubmitMatMut.isPending.value"
            @click="adminSubmitMatMut.mutate()"
          >
            提交申报
          </NButton>
        </div>
      </NForm>
    </NModal>

    <!-- Create Fault Modal -->
    <NModal v-model:show="newFaultOpen" preset="card" title="新建设备故障报修" class="max-w-md">
      <NForm label-placement="top">
        <NFormItem label="故障设备" required>
          <NSelect v-model:value="newFaultForm.equipmentId" :options="allEquipmentOptions" filterable placeholder="选择报修设备" />
        </NFormItem>
        <NFormItem label="故障现象描述" required>
          <NInput v-model:value="newFaultForm.description" type="textarea" :rows="3" maxlength="500" placeholder="请描述异常症状、报错代码等" />
        </NFormItem>
        <div class="flex justify-end gap-2">
          <NButton @click="newFaultOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!newFaultForm.equipmentId || !newFaultForm.description.trim()"
            :loading="submitFaultMut.isPending.value"
            @click="submitFaultMut.mutate()"
          >
            提交工单
          </NButton>
        </div>
      </NForm>
    </NModal>

    <!-- Fault Action Modal -->
    <NModal v-model:show="faultActionOpen" preset="card" title="处理故障工单" class="max-w-md">
      <div class="space-y-4">
        <template v-if="faultActionType === 'triage'">
          <p class="text-sm text-nb-secondary">受理后设备将自动转为「维修中」状态，阻止后续预约冲突。</p>
          <NSelect
            v-model:value="faultActionForm.severity"
            :options="[
              { label: '一般故障 (Low)', value: 'low' },
              { label: '中度故障 (Medium)', value: 'medium' },
              { label: '严重故障 (High)', value: 'high' },
            ]"
          />
        </template>
        <template v-else-if="faultActionType === 'repair'">
          <p class="text-xs text-nb-secondary">已自动带出设备生产厂家，可按实际承修方调整：</p>
          <NInput v-model:value="faultActionForm.vendor" maxlength="200" placeholder="请输入承修厂商或维修工程师姓名" />
        </template>
        <template v-else-if="faultActionType === 'complete'">
          <NInput v-model:value="faultActionForm.repairNote" type="textarea" :rows="3" maxlength="500" placeholder="请填写更换部件及维修处理说明" />
        </template>
        <template v-else-if="faultActionType === 'accept'">
          <label class="inline-flex items-center gap-2 text-sm text-nb">
            <NSwitch v-model:value="faultActionForm.acceptSuccess" />
            <span>{{ faultActionForm.acceptSuccess ? '验收合格（自动恢复设备为可用）' : '验收不合格（退回维修中）' }}</span>
          </label>
          <NInput v-model:value="faultActionForm.acceptNote" type="textarea" :rows="3" maxlength="500" placeholder="验收意见说明（可选）" />
        </template>
        <template v-else-if="faultActionType === 'closure'">
          <p class="text-sm text-nb-secondary">为所在实验室创建检修封闭窗口，期间禁止新预约或签到。</p>
          <NDatePicker
            v-model:formatted-value="faultActionForm.closureRange"
            type="datetimerange"
            value-format="yyyy-MM-dd'T'HH:mm:ss"
            class="w-full"
          />
          <NInput v-model:value="faultActionForm.closureReason" type="textarea" :rows="2" maxlength="500" placeholder="场地封闭原因" />
        </template>
        <div class="flex justify-end gap-2">
          <NButton @click="faultActionOpen = false">取消</NButton>
          <NButton type="primary" :loading="faultActionMut.isPending.value" @click="submitFaultAction">确认提交</NButton>
        </div>
      </div>
    </NModal>

    <!-- Scrap Modal -->
    <NModal v-model:show="scrapModalOpen" preset="card" title="办理设备报废" class="max-w-md">
      <NForm label-placement="top">
        <NFormItem label="报废设备" required>
          <NSelect v-model:value="scrapForm.equipmentId" :options="allEquipmentOptions" filterable placeholder="选择待报废设备" />
        </NFormItem>
        <NFormItem label="报废单号" required>
          <NInput v-model:value="scrapForm.handoverNo" maxlength="100" placeholder="例如 SCRAP-2026-005" />
        </NFormItem>
        <NFormItem label="报废原因说明" required>
          <NInput v-model:value="scrapForm.reason" type="textarea" :rows="3" maxlength="500" placeholder="请说明达到服役年限或无法修复原因" />
        </NFormItem>
        <div class="flex justify-end gap-2">
          <NButton @click="scrapModalOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!scrapForm.equipmentId || !scrapForm.handoverNo.trim() || !scrapForm.reason.trim()"
            :loading="createScrapMut.isPending.value"
            @click="createScrapMut.mutate()"
          >
            确认报废
          </NButton>
        </div>
      </NForm>
    </NModal>

    <!-- Stock Modals -->
    <NModal v-model:show="stockModalOpen" preset="card" :title="editingStock ? '编辑耗材阈值' : '新增实验耗材'" class="max-w-md">
      <NForm label-placement="top">
        <NFormItem label="耗材名称" required>
          <NInput v-model:value="stockForm.name" maxlength="100" placeholder="例如 无尘擦镜纸" />
        </NFormItem>
        <div class="grid grid-cols-2 gap-3">
          <NFormItem label="计量单位" required>
            <NInput v-model:value="stockForm.unit" maxlength="20" placeholder="盒 / 包 / 件" />
          </NFormItem>
          <NFormItem v-if="!editingStock" label="初始库存" required>
            <NInputNumber v-model:value="stockForm.quantity" :min="0" class="w-full" />
          </NFormItem>
          <NFormItem label="低库存预警阈值" required>
            <NInputNumber v-model:value="stockForm.warningThreshold" :min="0" class="w-full" />
          </NFormItem>
        </div>
        <div class="flex justify-end gap-2">
          <NButton @click="stockModalOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!stockForm.name.trim() || !stockForm.unit.trim()"
            :loading="saveStockMut.isPending.value"
            @click="saveStockMut.mutate()"
          >
            保存
          </NButton>
        </div>
      </NForm>
    </NModal>

    <NModal
      v-model:show="moveModalOpen"
      preset="card"
      :title="moveType === 'in' ? '耗材入库登记' : '耗材出库领用'"
      class="max-w-md"
    >
      <div class="space-y-4">
        <p v-if="moveTarget" class="text-sm text-nb">
          耗材：<span class="font-semibold">{{ moveTarget.name }}</span>（当前余量 {{ moveTarget.quantity }} {{ moveTarget.unit }}）
        </p>
        <NInputNumber v-model:value="moveForm.quantity" :min="1" class="w-full" />
        <NInput v-model:value="moveForm.reason" maxlength="200" placeholder="出入库事由（必填）" />
        <div class="flex justify-end gap-2">
          <NButton @click="moveModalOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!moveForm.reason.trim()"
            :loading="stockMoveMut.isPending.value"
            @click="stockMoveMut.mutate()"
          >
            确认登记
          </NButton>
        </div>
      </div>
    </NModal>

    <NModal v-model:show="movementsOpen" preset="card" title="耗材出入库流水" class="max-w-lg">
      <div v-if="movementsList.length" class="space-y-2 max-h-80 overflow-y-auto">
        <div v-for="mv in movementsList" :key="mv.id" class="rounded-lg border border-nb p-3 text-sm flex items-center justify-between">
          <div>
            <span
              class="font-semibold tabular-nums"
              :class="mv.changeQuantity > 0 ? 'text-emerald-600' : 'text-rose-600'"
            >
              {{ mv.changeQuantity > 0 ? `+${mv.changeQuantity}` : mv.changeQuantity }}
            </span>
            <span class="ml-2 text-nb">{{ mv.reason }}</span>
            <p class="text-xs text-nb-muted mt-0.5">经办人：{{ mv.operatorName }}</p>
          </div>
          <span class="text-xs text-nb-muted tabular-nums">{{ formatDateTime(mv.createdAt) }}</span>
        </div>
      </div>
      <p v-else class="text-sm text-nb-muted py-6 text-center">暂无流水记录</p>
    </NModal>

    <!-- Material Action Modal -->
    <NModal
      v-model:show="matActionOpen"
      preset="card"
      :title="matActionMode === 'link' ? '登记物资申报序号' : '确认耗材到库'"
      class="max-w-md"
    >
      <div class="space-y-4">
        <p v-if="currentMat" class="text-sm text-nb-secondary">
          耗材：<strong class="text-nb">{{ currentMat.itemName }} × {{ currentMat.quantity }}</strong>（申报人：{{ currentMat.requesterName }}）
        </p>
        <NInput
          v-model:value="matActionInput"
          :type="matActionMode === 'complete' ? 'textarea' : 'text'"
          :placeholder="matActionMode === 'link' ? '请输入向校内物资管理部门申报的序号（如 WZ-2026-090）' : '请输入耗材到库验收入库说明'"
        />
        <div class="flex justify-end gap-2">
          <NButton @click="matActionOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!matActionInput.trim()"
            :loading="matActionMut.isPending.value"
            @click="matActionMut.mutate()"
          >
            确认
          </NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
