<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { NAlert, NButton, NIcon, NResult, NSpin, useDialog, useMessage } from 'naive-ui'
import {
  ArrowBackOutline,
  BarcodeOutline,
  BuildOutline,
  BusinessOutline,
  CalendarOutline,
  CallOutline,
  CashOutline,
  ConstructOutline,
  CreateOutline,
  DocumentTextOutline,
  FlaskOutline,
  GridOutline,
  OpenOutline,
  PersonOutline,
  SettingsOutline,
  TrashOutline,
} from '@vicons/ionicons5'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  deleteEquipment,
  getEquipmentConfig,
  getEquipmentDetail,
  getEquipmentList,
  saveEquipmentConfig,
  transitionEquipmentState,
} from '@/api/modules/equipment'
import type { Equipment, EquipmentConfig } from '@/api/types/equipment'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { usePermission } from '@/composables/usePermission'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { ROLE_ADMIN } from '@/constants/roles'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'
import { formatDate } from '@/utils/date'

useScrollAnimation()

const route = useRoute()
const router = useRouter()
const message = useMessage()
const dialog = useDialog()
const queryClient = useQueryClient()
const authStore = useAuthStore()
const dictStore = useDictStore()
const { hasRole } = usePermission()
const isAdmin = computed(() => hasRole(ROLE_ADMIN))

function canBookUnitLab(unit: Equipment): boolean {
  if (isAdmin.value || !unit.labId || unit.status === 'scrapped') return false
  const unitDept = unit.department?.trim()
  if (!unitDept) return true
  return unitDept === authStore.user?.department?.trim()
}

const equipmentId = computed(() => {
  const n = Number(route.params.id)
  return Number.isFinite(n) ? n : 0
})

const pathPrefix = computed(() => (route.path.startsWith('/admin') ? '/admin' : ''))

const { data: equipment, isLoading: loading, isError } = useQuery({
  queryKey: ['equipment', 'detail', equipmentId],
  queryFn: () => getEquipmentDetail(equipmentId.value).then((r) => r.data.data),
})

const sameNameKeyword = computed(() => equipment.value?.name?.trim() ?? '')
const { data: siblingPage } = useQuery({
  queryKey: ['equipment', 'siblings', sameNameKeyword],
  queryFn: () =>
    typeof getEquipmentList === 'function'
      ? getEquipmentList({ keyword: sameNameKeyword.value, page: 1, size: 100 }).then((r) => r.data.data)
      : Promise.resolve({ records: [] as Equipment[], total: 0, page: 1, size: 100 }),
  enabled: computed(() => !!sameNameKeyword.value),
})

const siblingUnits = computed<Equipment[]>(() => {
  const current = equipment.value
  if (!current) return []
  const records = siblingPage.value?.records ?? []
  const currentModel = (current.model ?? '').trim()
  const matched = records.filter(
    (item) => item.name === current.name && (item.model ?? '').trim() === currentModel,
  )
  if (!matched.some((item) => item.id === current.id)) {
    matched.unshift(current)
  }
  return matched.sort((a, b) => (a.serialNumber || '').localeCompare(b.serialNumber || ''))
})

const siblingStats = computed(() => {
  const list = siblingUnits.value
  return {
    total: list.length,
    available: list.filter((e) => e.status === 'available').length,
    inUse: list.filter((e) => e.status === 'in-use').length,
    maintenance: list.filter((e) => e.status === 'maintenance').length,
    scrapped: list.filter((e) => e.status === 'scrapped').length,
  }
})

watch(equipmentId, () => {
  loadConfig()
})

const equipConfig = ref<EquipmentConfig | null>(null)
const showConfigEditor = ref(false)
const configForm = reactive({
  os: '',
  software: '',
  spec: '',
  remark: '',
})
const savingConfig = ref(false)

async function loadConfig() {
  if (!equipmentId.value || typeof getEquipmentConfig !== 'function') return
  try {
    const res = await getEquipmentConfig(equipmentId.value)
    equipConfig.value = res?.data?.data ?? null
  } catch {
    equipConfig.value = null
  }
}

onMounted(() => {
  loadConfig()
})

function openConfigEditor() {
  configForm.os = equipConfig.value?.os ?? ''
  configForm.software = equipConfig.value?.software ?? ''
  configForm.spec = equipConfig.value?.spec ?? ''
  configForm.remark = equipConfig.value?.remark ?? ''
  showConfigEditor.value = true
}

async function handleSaveConfig() {
  savingConfig.value = true
  try {
    const res = await saveEquipmentConfig(equipmentId.value, {
      os: configForm.os.trim() || undefined,
      software: configForm.software.trim() || undefined,
      spec: configForm.spec.trim() || undefined,
      remark: configForm.remark.trim() || undefined,
    })
    equipConfig.value = res.data.data
    showConfigEditor.value = false
    message.success('软硬件配置已更新')
  } catch (err) {
    message.error(err instanceof Error ? err.message : '保存配置失败')
  } finally {
    savingConfig.value = false
  }
}

const showStateEditor = ref(false)
const stateForm = reactive({
  status: 'maintenance' as 'maintenance' | 'available' | 'scrapped',
  reason: '',
})
const savingState = ref(false)

async function handleStateTransition() {
  if (!stateForm.reason.trim()) {
    message.error('请填写状态变更事由')
    return
  }
  savingState.value = true
  try {
    await transitionEquipmentState(equipmentId.value, {
      status: stateForm.status,
      reason: stateForm.reason.trim(),
    })
    showStateEditor.value = false
    stateForm.reason = ''
    message.success('设备运行状态已变更')
    queryClient.invalidateQueries({ queryKey: ['equipment'] })
  } catch (err) {
    message.error(err instanceof Error ? err.message : '状态变更失败')
  } finally {
    savingState.value = false
  }
}

const deleteMutation = useMutation({
  mutationFn: (targetId: number) => deleteEquipment(targetId),
  onSuccess: (_res, targetId) => {
    message.success('设备已删除')
    queryClient.invalidateQueries({ queryKey: ['equipment'] })
    if (targetId === equipmentId.value) {
      const remaining = siblingUnits.value.find((u) => u.id !== targetId)
      if (remaining) {
        router.replace(`${pathPrefix.value}/equipment/${remaining.id}`)
      } else {
        router.push(`${pathPrefix.value}/equipment`)
      }
    }
  },
  onError: (err) => message.error(err instanceof Error ? err.message : '删除失败'),
})

function handleDelete(target?: Equipment) {
  const item = target ?? equipment.value
  if (!item) return
  dialog.warning({
    title: '确认删除',
    content: `确定要删除设备「${item.name}（${item.serialNumber}）」吗？已有预约或运维记录的设备将被系统保护。`,
    positiveText: '确认删除',
    negativeText: '取消',
    onPositiveClick: () => deleteMutation.mutate(item.id),
  })
}

const infoCards = computed(() => {
  if (!equipment.value) return []
  const e = equipment.value
  const cards = [
    { label: '资产编号（序列号）', value: e.serialNumber, icon: BarcodeOutline },
    ...(e.assetId ? [{ label: '固定资产主键', value: e.assetId, icon: BarcodeOutline }] : []),
    { label: '设备分类', value: dictStore.getDictLabel('equipmentCategory', e.category), icon: GridOutline },
    { label: '归属学院', value: e.department || '未设置', icon: BusinessOutline },
    { label: '所属实验室', value: e.labName || '待分配至实验室', icon: FlaskOutline },
  ]
  if (e.manufacturer) {
    cards.push({ label: '生产厂家 / 供应商', value: e.manufacturer, icon: BusinessOutline })
  }
  if (e.vendorContact) {
    cards.push({ label: '厂商售后联系人', value: e.vendorContact, icon: PersonOutline })
  }
  if (e.vendorPhone) {
    cards.push({ label: '厂商联系方式', value: e.vendorPhone, icon: CallOutline })
  }
  if (e.purchaseDate) {
    cards.push({ label: '购入日期', value: formatDate(e.purchaseDate), icon: CalendarOutline })
  }
  if (e.serviceLifeYears) {
    const dueText = e.replacementDueDate ? `（预计 ${e.replacementDueDate} 更换）` : ''
    cards.push({ label: '定期更换年限', value: `${e.serviceLifeYears} 年${dueText}`, icon: CalendarOutline })
  }
  if (e.value) {
    cards.push({ label: '设备价值', value: `¥${e.value.toLocaleString()}`, icon: CashOutline })
  }
  return cards
})
</script>

<template>
  <div class="space-y-6">
    <div v-if="loading" class="flex items-center justify-center min-h-[60vh]">
      <NSpin size="large" />
    </div>

    <NResult v-else-if="isError" status="error" title="加载失败" description="无法获取设备详情，请稍后重试" />

    <template v-else-if="equipment">
      <div class="flex items-center gap-2 text-sm">
        <button
          class="flex items-center gap-1 text-nb-secondary hover:text-primary transition-colors cursor-pointer"
          @click="router.push(`${pathPrefix}/equipment`)"
        >
          <NIcon :size="16"><ArrowBackOutline /></NIcon>
          <span>设备列表</span>
        </button>
        <span class="text-nb-muted">/</span>
        <span class="text-nb font-medium truncate max-w-[240px]">{{ equipment.name }}</span>
      </div>

      <NAlert v-if="isAdmin && equipment.replacementAlert" type="warning" :bordered="false">
        <div class="flex items-center justify-between gap-3 flex-wrap">
          <span>
            定期更换预警：该设备购入于 {{ equipment.purchaseDate }}，服役年限 {{ equipment.serviceLifeYears ?? 10 }} 年（计划更换日期 {{ equipment.replacementDueDate }}，{{
              (equipment.daysUntilReplacement ?? 0) < 0
                ? `已超期 ${Math.abs(equipment.daysUntilReplacement ?? 0)} 天`
                : `剩余 ${equipment.daysUntilReplacement ?? 0} 天`
            }}）。
          </span>
          <NButton size="tiny" type="error" secondary @click="router.push('/admin/maintenance/updates')">
            前往办理报废移交
          </NButton>
        </div>
      </NAlert>

      <div class="nb-card overflow-hidden">
        <div class="relative h-52 lg:h-68 overflow-hidden border-b border-nb bg-gradient-to-br from-teal-50 via-slate-50 to-sky-50 dark:from-teal-950/35 dark:via-zinc-900 dark:to-sky-950/35">
          <img
            v-if="equipment.image"
            :src="equipment.image"
            :alt="equipment.name"
            class="w-full h-full object-cover"
          />
          <div class="absolute top-4 right-4">
            <StatusBadge :status="equipment.status" />
          </div>
        </div>

        <div class="p-6 lg:p-8 space-y-4">
          <div class="flex items-start justify-between gap-4 flex-wrap">
            <div>
              <div class="flex items-center gap-2.5 flex-wrap">
                <h1 class="text-2xl lg:text-3xl font-semibold text-nb">{{ equipment.name }}</h1>
                <span class="px-2.5 py-0.5 rounded-md bg-surface-alt border border-nb text-xs font-mono text-nb-secondary">
                  {{ equipment.serialNumber }}
                </span>
              </div>
              <p v-if="equipment.model" class="text-sm text-nb-secondary mt-1">{{ equipment.model }}</p>
            </div>
            <div class="flex items-center gap-2 flex-wrap">
              <span class="px-3 py-1 rounded-full bg-teal-50 text-primary dark:bg-teal-500/15 text-xs font-medium">
                {{ dictStore.getDictLabel('equipmentCategory', equipment.category) }}
              </span>
              <span
                v-if="equipment.department"
                class="px-3 py-1 rounded-full bg-indigo-50 text-indigo-600 dark:bg-indigo-500/15 dark:text-indigo-300 text-xs font-medium"
              >
                {{ equipment.department }}
              </span>
              <span class="text-sm text-nb-secondary">{{ equipment.labName || '待分配至实验室' }}</span>
            </div>
          </div>

          <p v-if="equipment.description" class="text-sm text-nb-secondary leading-relaxed max-w-3xl">
            {{ equipment.description }}
          </p>

          <div class="flex flex-wrap gap-2.5 pt-2">
            <NButton
              v-if="equipment.labId && !isAdmin && canBookUnitLab(equipment)"
              type="primary"
              @click="router.push(`/lab-reservation?labId=${equipment.labId}`)"
            >
              <template #icon><NIcon><CalendarOutline /></NIcon></template>
              预约所属实验室
            </NButton>
            <NButton v-else-if="equipment.labId && !isAdmin" secondary disabled>
              仅限 {{ equipment.department }} 师生预约
            </NButton>
            <NButton
              v-if="!isAdmin && equipment.status !== 'scrapped'"
              secondary
              @click="router.push(`/maintenance/faults?equipmentId=${equipment.id}`)"
            >
              <template #icon><NIcon><BuildOutline /></NIcon></template>
              故障报修
            </NButton>
            <NButton v-if="isAdmin" type="primary" @click="router.push(`/admin/equipment/${equipment.id}/edit`)">
              <template #icon><NIcon><CreateOutline /></NIcon></template>
              编辑设备
            </NButton>
            <NButton v-if="isAdmin" secondary @click="openConfigEditor">
              <template #icon><NIcon><SettingsOutline /></NIcon></template>
              配置软硬件环境
            </NButton>
            <NButton v-if="isAdmin && equipment.status !== 'scrapped'" secondary @click="showStateEditor = !showStateEditor">
              <template #icon><NIcon><ConstructOutline /></NIcon></template>
              状态流转
            </NButton>
            <NButton v-if="isAdmin" type="error" ghost :loading="deleteMutation.isPending.value" @click="handleDelete()">
              <template #icon><NIcon><TrashOutline /></NIcon></template>
            </NButton>
          </div>

          <div v-if="showStateEditor && isAdmin" class="mt-4 p-4 rounded-xl border border-nb bg-surface-alt/60 space-y-3">
            <p class="text-xs font-semibold text-nb">变更设备运行状态（记录状态审计日志）</p>
            <div class="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <select v-model="stateForm.status" class="nb-input bg-surface px-3 py-2 text-sm text-nb">
                <option value="maintenance">转为维护中 (maintenance)</option>
                <option value="available">恢复空闲可用 (available)</option>
                <option value="scrapped">标记已报废 (scrapped)</option>
              </select>
              <input
                v-model="stateForm.reason"
                placeholder="请输入状态变更事由（必填）"
                class="nb-input bg-surface px-3 py-2 text-sm text-nb sm:col-span-2"
              />
            </div>
            <div class="flex justify-end gap-2">
              <NButton size="small" @click="showStateEditor = false">取消</NButton>
              <NButton size="small" type="primary" :loading="savingState" @click="handleStateTransition">确认变更</NButton>
            </div>
          </div>

          <div v-if="showConfigEditor && isAdmin" class="mt-4 p-4 rounded-xl border border-nb bg-surface-alt/60 space-y-3">
            <p class="text-xs font-semibold text-nb">维护设备软硬件环境（用于场地检索匹配）</p>
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <input
                v-model="configForm.os"
                placeholder="操作系统（如 Ubuntu 22.04 / Windows 11）"
                class="nb-input bg-surface px-3 py-2 text-sm text-nb"
              />
              <input
                v-model="configForm.spec"
                placeholder="核心硬件参数（如 RTX 4060 / 500MHz 4通道）"
                class="nb-input bg-surface px-3 py-2 text-sm text-nb"
              />
              <input
                v-model="configForm.software"
                placeholder="预装软件（如 MATLAB R2024b, PyTorch 2.4）"
                class="nb-input bg-surface px-3 py-2 text-sm text-nb sm:col-span-2"
              />
              <input
                v-model="configForm.remark"
                placeholder="配置备注（可选）"
                class="nb-input bg-surface px-3 py-2 text-sm text-nb sm:col-span-2"
              />
            </div>
            <div class="flex justify-end gap-2">
              <NButton size="small" @click="showConfigEditor = false">取消</NButton>
              <NButton size="small" type="primary" :loading="savingConfig" @click="handleSaveConfig">保存配置</NButton>
            </div>
          </div>
        </div>
      </div>

      <div class="nb-card p-5 space-y-3.5">
        <div class="flex items-center justify-between gap-3 flex-wrap">
          <div class="flex items-center gap-2 flex-wrap">
            <h2 class="text-base font-semibold text-nb">具体设备明细（{{ equipment.name }}）</h2>
            <span class="px-2.5 py-0.5 rounded-full bg-surface-alt text-nb-secondary text-xs font-medium tabular-nums">
              共 {{ siblingStats.total }} 台
            </span>
            <span class="px-2.5 py-0.5 rounded-full bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300 text-xs font-medium tabular-nums">
              空闲可用 {{ siblingStats.available }} 台
            </span>
            <span
              v-if="siblingStats.inUse > 0"
              class="px-2.5 py-0.5 rounded-full bg-sky-50 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300 text-xs font-medium tabular-nums"
            >
              使用中 {{ siblingStats.inUse }} 台
            </span>
            <span
              v-if="siblingStats.maintenance > 0"
              class="px-2.5 py-0.5 rounded-full bg-rose-50 text-rose-700 dark:bg-rose-500/15 dark:text-rose-300 text-xs font-medium tabular-nums"
            >
              维护中 {{ siblingStats.maintenance }} 台
            </span>
            <span
              v-if="siblingStats.scrapped > 0"
              class="px-2.5 py-0.5 rounded-full bg-surface-alt text-nb-muted text-xs font-medium tabular-nums"
            >
              已报废 {{ siblingStats.scrapped }} 台
            </span>
          </div>
          <span class="text-xs text-nb-muted">点击任意一行可切换查看该台设备的详细档案与配置</span>
        </div>

        <div class="overflow-x-auto rounded-xl border border-nb">
          <table class="w-full text-left text-xs">
            <thead class="bg-surface-alt/70 text-nb-secondary border-b border-nb">
              <tr>
                <th class="px-3.5 py-2.5 font-medium">资产编号</th>
                <th class="px-3.5 py-2.5 font-medium">归属学院</th>
                <th class="px-3.5 py-2.5 font-medium">所属实验室</th>
                <th class="px-3.5 py-2.5 font-medium">购入日期 / 年限</th>
                <th class="px-3.5 py-2.5 font-medium">当前状态</th>
                <th class="px-3.5 py-2.5 font-medium text-right">单台操作</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-nb">
              <tr
                v-for="unit in siblingUnits"
                :key="unit.id"
                class="transition-colors cursor-pointer"
                :class="unit.id === equipment.id
                  ? 'bg-teal-50/50 dark:bg-teal-500/10'
                  : 'hover:bg-surface-alt/40'"
                @click="unit.id !== equipment.id && router.push(`${pathPrefix}/equipment/${unit.id}`)"
              >
                <td class="px-3.5 py-2.5 whitespace-nowrap">
                  <div class="flex items-center gap-1.5">
                    <span class="font-mono font-semibold text-nb">{{ unit.serialNumber }}</span>
                    <span
                      v-if="unit.id === equipment.id"
                      class="px-1.5 py-0.5 rounded bg-[#0D9488] text-white text-[10px] font-medium"
                    >
                      当前
                    </span>
                  </div>
                </td>
                <td class="px-3.5 py-2.5 text-nb-secondary whitespace-nowrap">
                  {{ unit.department || '未设置学院' }}
                </td>
                <td class="px-3.5 py-2.5 text-nb-secondary whitespace-nowrap">
                  {{ unit.labName || '待分配池' }}
                </td>
                <td class="px-3.5 py-2.5 text-nb-muted tabular-nums whitespace-nowrap">
                  {{ unit.purchaseDate ? formatDate(unit.purchaseDate) : '—' }}
                  <span v-if="unit.serviceLifeYears"> / {{ unit.serviceLifeYears }}年</span>
                </td>
                <td class="px-3.5 py-2.5 whitespace-nowrap">
                  <StatusBadge :status="unit.status" />
                </td>
                <td class="px-3.5 py-2.5 whitespace-nowrap text-right" @click.stop>
                  <div class="inline-flex items-center gap-1.5">
                    <template v-if="isAdmin">
                      <NButton size="tiny" secondary @click="router.push(`/admin/equipment/${unit.id}/edit`)">
                        编辑
                      </NButton>
                      <NButton
                        size="tiny"
                        type="error"
                        quaternary
                        :loading="deleteMutation.isPending.value"
                        @click="handleDelete(unit)"
                      >
                        删除
                      </NButton>
                    </template>
                    <template v-else>
                      <NButton
                        v-if="canBookUnitLab(unit)"
                        size="tiny"
                        type="primary"
                        secondary
                        @click="router.push(`/lab-reservation?labId=${unit.labId}`)"
                      >
                        预约实验室
                      </NButton>
                      <NButton
                        v-if="unit.status !== 'scrapped'"
                        size="tiny"
                        secondary
                        @click="router.push(`/maintenance/faults?equipmentId=${unit.id}`)"
                      >
                        报修
                      </NButton>
                    </template>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div v-if="equipConfig" class="nb-card p-5 space-y-3">
        <div class="flex items-center justify-between">
          <h2 class="text-sm font-semibold text-nb">软硬件环境配置</h2>
          <span v-if="equipConfig.remark" class="text-xs text-nb-muted">{{ equipConfig.remark }}</span>
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-3 gap-3 text-sm">
          <div class="rounded-lg bg-surface-alt/60 p-3">
            <p class="text-xs text-nb-muted">操作系统</p>
            <p class="font-medium text-nb mt-0.5">{{ equipConfig.os || '—' }}</p>
          </div>
          <div class="rounded-lg bg-surface-alt/60 p-3">
            <p class="text-xs text-nb-muted">硬件规格</p>
            <p class="font-medium text-nb mt-0.5">{{ equipConfig.spec || '—' }}</p>
          </div>
          <div class="rounded-lg bg-surface-alt/60 p-3">
            <p class="text-xs text-nb-muted">预装软件</p>
            <p class="font-medium text-nb mt-0.5">{{ equipConfig.software || '—' }}</p>
          </div>
        </div>
      </div>

      <div class="grid grid-cols-2 lg:grid-cols-3 gap-4">
        <div v-for="card in infoCards" :key="card.label" class="nb-card p-5">
          <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center">
            <NIcon :size="19"><component :is="card.icon" /></NIcon>
          </div>
          <p class="text-xs text-nb-muted mt-3">{{ card.label }}</p>
          <p class="text-sm font-semibold text-nb mt-0.5 tabular-nums">{{ card.value }}</p>
        </div>
      </div>

      <a
        v-if="equipment.manualUrl"
        :href="equipment.manualUrl"
        target="_blank"
        rel="noopener noreferrer"
        class="nb-card p-4 flex items-center gap-3 cursor-pointer"
      >
        <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center flex-shrink-0">
          <NIcon :size="20"><DocumentTextOutline /></NIcon>
        </div>
        <div class="flex-1 min-w-0">
          <p class="text-sm font-medium text-nb">查看设备操作手册</p>
          <p class="text-xs text-nb-muted truncate">{{ equipment.manualUrl }}</p>
        </div>
        <NIcon :size="16" class="text-nb-secondary flex-shrink-0"><OpenOutline /></NIcon>
      </a>
    </template>
  </div>
</template>
