<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
  NButton,
  NDatePicker,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NModal,
  NPopconfirm,
  NResult,
  NSelect,
  NSpin,
  NTag,
  useMessage,
} from 'naive-ui'
import {
  AppsOutline,
  ArrowBackOutline,
  BusinessOutline,
  CalendarOutline,
  CallOutline,
  CloudDownloadOutline,
  CreateOutline,
  FlaskOutline,
  LockClosedOutline,
  PersonOutline,
  ShieldCheckmarkOutline,
  TrashOutline,
} from '@vicons/ionicons5'
import { useRoute, useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { createLabClosure, getLabList } from '@/api/modules/lab'
import {
  completeSoftwareUpdate,
  deleteSoftware,
  getSoftwareDetail,
  updateSoftware,
} from '@/api/modules/software'
import { softwareKeys } from '@/api/query-keys'
import type { Lab } from '@/api/types/lab'
import type { SoftwareUpdateStatus } from '@/api/types/software'

const route = useRoute()
const router = useRouter()
const message = useMessage()
const queryClient = useQueryClient()

const softwareId = computed(() => Number(route.params.id) || 0)

const categoryOptions = [
  { label: '金融经管软件', value: '金融经管软件' },
  { label: '外语语音软件', value: '外语语音软件' },
  { label: '理工仿真软件', value: '理工仿真软件' },
  { label: '计算机与网络', value: '计算机与网络' },
  { label: '数字媒体软件', value: '数字媒体软件' },
  { label: '人工智能软件', value: '人工智能软件' },
  { label: '专业教学软件', value: '专业教学软件' },
]

const licenseTypeOptions = [
  { label: '校园年度订阅', value: '校园年度订阅' },
  { label: '永久买断授权', value: '永久买断授权' },
  { label: '开源/教育免费', value: '开源/教育免费' },
  { label: '硬件绑定授权', value: '硬件绑定授权' },
  { label: '云端+本地混合授权', value: '云端+本地混合授权' },
]

const STATUS_LABELS: Record<SoftwareUpdateStatus, string> = {
  normal: '版本正常',
  due_soon: '临近更新预警',
  overdue: '超期需更新',
}

const STATUS_TYPES: Record<SoftwareUpdateStatus, 'success' | 'warning' | 'error'> = {
  normal: 'success',
  due_soon: 'warning',
  overdue: 'error',
}

const { data: software, isLoading, isError } = useQuery({
  queryKey: [...softwareKeys.root, 'detail', softwareId],
  queryFn: () => getSoftwareDetail(softwareId.value).then((r) => r.data.data),
  enabled: computed(() => softwareId.value > 0),
})

const { data: allLabsData } = useQuery({
  queryKey: ['labs', 'software-detail-select'],
  queryFn: () => getLabList({ page: 1, size: 100 }).then((r) => r.data.data),
})
const allLabOptions = computed(() =>
  (allLabsData.value?.records ?? []).map((lab: Lab) => ({
    label: `${lab.name}（${lab.location}）`,
    value: lab.id,
  })),
)

// Edit Software Modal
const showEditModal = ref(false)
const editForm = reactive({
  name: '',
  version: '',
  category: '专业教学软件',
  publisher: '',
  vendorContact: '',
  vendorPhone: '',
  licenseType: '校园年度订阅',
  features: '',
  lastUpdatedDate: null as string | null,
  nextUpdateDate: null as string | null,
  remark: '',
  labIds: [] as number[],
})

function openEditModal() {
  if (!software.value) return
  editForm.name = software.value.name
  editForm.version = software.value.version
  editForm.category = software.value.category || '专业教学软件'
  editForm.publisher = software.value.publisher || ''
  editForm.vendorContact = software.value.vendorContact || ''
  editForm.vendorPhone = software.value.vendorPhone || ''
  editForm.licenseType = software.value.licenseType || '校园年度订阅'
  editForm.features = software.value.features || ''
  editForm.lastUpdatedDate = software.value.lastUpdatedDate ?? null
  editForm.nextUpdateDate = software.value.nextUpdateDate ?? null
  editForm.remark = software.value.remark || ''
  editForm.labIds = [...(software.value.labIds ?? [])]
  showEditModal.value = true
}

const editMut = useMutation({
  mutationFn: () =>
    updateSoftware(softwareId.value, {
      name: editForm.name.trim(),
      version: editForm.version.trim(),
      category: editForm.category,
      publisher: editForm.publisher.trim(),
      vendorContact: editForm.vendorContact.trim() || undefined,
      vendorPhone: editForm.vendorPhone.trim() || undefined,
      licenseType: editForm.licenseType || undefined,
      features: editForm.features.trim() || undefined,
      lastUpdatedDate: editForm.lastUpdatedDate,
      nextUpdateDate: editForm.nextUpdateDate,
      remark: editForm.remark.trim() || undefined,
      labIds: editForm.labIds,
    }),
  onSuccess: () => {
    message.success('软件档案已更新')
    showEditModal.value = false
    queryClient.invalidateQueries({ queryKey: [...softwareKeys.root] })
    queryClient.invalidateQueries({ queryKey: ['labs'] })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '更新失败'),
})

// Close Related Labs Modal (for software upgrade window)
const showClosureModal = ref(false)
const closureForm = reactive({
  labIds: [] as number[],
  range: null as [string, string] | null,
  reason: '',
})

const deployedLabOptions = computed(() =>
  (software.value?.deployedLabs ?? []).map((lab) => ({
    label: `${lab.name}（${lab.location}）`,
    value: lab.id,
  })),
)

function openClosureModal() {
  if (!software.value) return
  closureForm.labIds = (software.value.deployedLabs ?? []).map((l) => l.id)
  closureForm.range = null
  closureForm.reason = `软件升级维护：${software.value.name}`
  showClosureModal.value = true
}

const closureMut = useMutation({
  mutationFn: async () => {
    const [startAt, endAt] = closureForm.range!
    for (const labId of closureForm.labIds) {
      await createLabClosure(labId, {
        startAt,
        endAt,
        reason: closureForm.reason.trim(),
      })
    }
  },
  onSuccess: () => {
    message.success(`已为选中的 ${closureForm.labIds.length} 间实验室登记维护封闭时段`)
    showClosureModal.value = false
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '登记场地封闭失败，请检查时段是否与现有预约冲突'),
})

function submitClosure() {
  if (!closureForm.labIds.length || !closureForm.range || !closureForm.reason.trim()) {
    message.warning('请选择实验室、封闭时间段并填写封闭原因')
    return
  }
  closureMut.mutate()
}

// Complete version update modal
const showUpdateModal = ref(false)
const updateForm = reactive({
  version: '',
  nextUpdateDate: null as string | null,
  remark: '',
})

function openUpdateModal() {
  if (!software.value) return
  updateForm.version = software.value.version
  updateForm.nextUpdateDate = null
  updateForm.remark = ''
  showUpdateModal.value = true
}

const completeMut = useMutation({
  mutationFn: () =>
    completeSoftwareUpdate(softwareId.value, {
      version: updateForm.version.trim(),
      nextUpdateDate: updateForm.nextUpdateDate,
      remark: updateForm.remark.trim() || undefined,
    }),
  onSuccess: () => {
    message.success('已完成软件版本更新登记')
    showUpdateModal.value = false
    queryClient.invalidateQueries({ queryKey: [...softwareKeys.root] })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '登记更新失败'),
})

const deleteMut = useMutation({
  mutationFn: () => deleteSoftware(softwareId.value),
  onSuccess: () => {
    message.success('软件档案已删除')
    queryClient.invalidateQueries({ queryKey: [...softwareKeys.root] })
    router.push('/admin/software')
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '删除失败'),
})
</script>

<template>
  <div class="max-w-4xl mx-auto space-y-5">
    <button
      class="inline-flex items-center gap-1.5 text-sm font-medium text-nb-secondary hover:text-primary border border-nb rounded-lg bg-surface px-3.5 py-1.5 transition-colors cursor-pointer"
      @click="router.push('/admin/software')"
    >
      <NIcon :size="16"><ArrowBackOutline /></NIcon>
      返回软件列表
    </button>

    <NSpin :show="isLoading">
      <NResult v-if="isError" status="error" title="加载失败" description="未找到该软件档案" />

      <div v-else-if="software" class="space-y-5">
        <!-- Hero Card -->
        <div class="nb-card p-6 md:p-8 flex flex-col md:flex-row md:items-start justify-between gap-4">
          <div class="space-y-2">
            <div class="flex items-center gap-2.5 flex-wrap">
              <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center">
                <NIcon :size="22"><AppsOutline /></NIcon>
              </div>
              <h1 class="text-2xl font-semibold text-nb tracking-tight">{{ software.name }}</h1>
              <NTag :type="STATUS_TYPES[software.status]" size="small">
                {{ STATUS_LABELS[software.status] }}
              </NTag>
            </div>
            <p class="text-sm text-nb-secondary tabular-nums">
              当前版本：<strong class="text-nb">{{ software.version }}</strong>
              · 分类：{{ software.category }}
              <template v-if="software.licenseType"> · {{ software.licenseType }}</template>
            </p>
          </div>

          <div class="flex items-center gap-2 flex-wrap shrink-0">
            <NButton type="primary" @click="openUpdateModal">
              <template #icon><NIcon><CloudDownloadOutline /></NIcon></template>
              登记版本更新
            </NButton>
            <NButton
              v-if="software.deployedLabs?.length"
              secondary
              type="warning"
              @click="openClosureModal"
            >
              <template #icon><NIcon><LockClosedOutline /></NIcon></template>
              封闭相关场地
            </NButton>
            <NButton secondary @click="openEditModal">
              <template #icon><NIcon><CreateOutline /></NIcon></template>
              编辑
            </NButton>
            <NPopconfirm @positive-click="deleteMut.mutate()">
              <template #trigger>
                <NButton type="error" ghost>
                  <template #icon><NIcon><TrashOutline /></NIcon></template>
                  删除
                </NButton>
              </template>
              确认删除该软件档案及实验室部署关联？
            </NPopconfirm>
          </div>
        </div>

        <!-- Features Card -->
        <div class="nb-card p-6 space-y-2">
          <h2 class="text-base font-semibold text-nb">软件功能与教学特征</h2>
          <p class="text-sm text-nb-secondary leading-relaxed">
            {{ software.features || '暂无功能特征说明' }}
          </p>
          <p v-if="software.remark" class="text-xs text-amber-600 dark:text-amber-300 pt-1">
            维护备注：{{ software.remark }}
          </p>
        </div>

        <!-- Publisher & Contact + Update Cycle -->
        <div class="nb-card p-6">
          <h2 class="text-base font-semibold text-nb mb-4">发行商联系信息与更新周期</h2>
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div class="rounded-xl border border-nb bg-surface p-4 flex items-start gap-3">
              <div class="w-8 h-8 rounded-lg bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center shrink-0">
                <NIcon :size="16"><BusinessOutline /></NIcon>
              </div>
              <div>
                <p class="text-xs text-nb-muted">发行公司 / 开发商</p>
                <p class="text-sm font-medium text-nb mt-0.5">{{ software.publisher || '未登记' }}</p>
              </div>
            </div>

            <div class="rounded-xl border border-nb bg-surface p-4 flex items-start gap-3">
              <div class="w-8 h-8 rounded-lg bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center shrink-0">
                <NIcon :size="16"><PersonOutline /></NIcon>
              </div>
              <div>
                <p class="text-xs text-nb-muted">厂商售后联系人</p>
                <p class="text-sm font-medium text-nb mt-0.5">{{ software.vendorContact || '未登记' }}</p>
              </div>
            </div>

            <div class="rounded-xl border border-nb bg-surface p-4 flex items-start gap-3 sm:col-span-2">
              <div class="w-8 h-8 rounded-lg bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center shrink-0">
                <NIcon :size="16"><CallOutline /></NIcon>
              </div>
              <div>
                <p class="text-xs text-nb-muted">联系方式（售后电话 / 支持邮箱）</p>
                <p class="text-sm font-medium text-nb mt-0.5 tabular-nums">{{ software.vendorPhone || '未登记' }}</p>
              </div>
            </div>

            <div class="rounded-xl border border-nb bg-surface p-4 flex items-start gap-3">
              <div class="w-8 h-8 rounded-lg bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center shrink-0">
                <NIcon :size="16"><ShieldCheckmarkOutline /></NIcon>
              </div>
              <div>
                <p class="text-xs text-nb-muted">最近更新日期</p>
                <p class="text-sm font-medium text-nb mt-0.5 tabular-nums">{{ software.lastUpdatedDate || '未记录' }}</p>
              </div>
            </div>

            <div class="rounded-xl border border-nb bg-surface p-4 flex items-start gap-3">
              <div class="w-8 h-8 rounded-lg bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center shrink-0">
                <NIcon :size="16"><CalendarOutline /></NIcon>
              </div>
              <div>
                <p class="text-xs text-nb-muted">下次计划更新日期</p>
                <p
                  class="text-sm font-medium mt-0.5 tabular-nums"
                  :class="software.updateAlert ? 'text-amber-600 dark:text-amber-300' : 'text-nb'"
                >
                  {{ software.nextUpdateDate || '长期有效' }}
                  <template v-if="software.daysUntilUpdate !== undefined && software.daysUntilUpdate !== null">
                    （{{ software.daysUntilUpdate < 0 ? `已超期 ${Math.abs(software.daysUntilUpdate)} 天` : `剩余 ${software.daysUntilUpdate} 天` }}）
                  </template>
                </p>
              </div>
            </div>
          </div>
        </div>

        <!-- Deployed Labs -->
        <div class="nb-card p-6">
          <div class="flex items-center justify-between mb-4">
            <h2 class="text-base font-semibold text-nb">已部署实验室场地</h2>
            <NButton
              v-if="software.deployedLabs?.length"
              size="tiny"
              secondary
              type="warning"
              @click="openClosureModal"
            >
              <template #icon><NIcon><LockClosedOutline /></NIcon></template>
              一键封闭升级窗口
            </NButton>
          </div>
          <div v-if="software.deployedLabs?.length" class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div
              v-for="lab in software.deployedLabs"
              :key="lab.id"
              class="rounded-xl border border-nb bg-surface p-4 flex items-center justify-between gap-3 hover:border-teal-500/40 transition-colors cursor-pointer"
              @click="router.push(`/admin/labs/${lab.id}`)"
            >
              <div class="flex items-center gap-3 min-w-0">
                <div class="w-8 h-8 rounded-lg bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center shrink-0">
                  <NIcon :size="16"><FlaskOutline /></NIcon>
                </div>
                <div class="min-w-0">
                  <p class="text-sm font-medium text-nb truncate">{{ lab.name }}</p>
                  <p class="text-xs text-nb-muted truncate">{{ lab.location }}</p>
                </div>
              </div>
              <span class="text-xs text-primary shrink-0">查看场地</span>
            </div>
          </div>
          <p v-else class="text-sm text-nb-muted">暂未关联部署到具体实验室</p>
        </div>
      </div>
    </NSpin>

    <!-- Close Related Labs Modal -->
    <NModal v-model:show="showClosureModal" preset="card" title="封闭相关实验室场地（软件升级维护）" class="max-w-lg">
      <NForm label-placement="top">
        <NFormItem label="选择需封闭的部署实验室" required>
          <NSelect
            v-model:value="closureForm.labIds"
            multiple
            :options="deployedLabOptions"
            placeholder="请选择要封闭的实验室"
          />
        </NFormItem>
        <NFormItem label="封闭维护时间段" required>
          <NDatePicker
            v-model:formatted-value="closureForm.range"
            type="datetimerange"
            value-format="yyyy-MM-dd'T'HH:mm:ss"
            class="w-full"
          />
        </NFormItem>
        <NFormItem label="封闭事由" required>
          <NInput v-model:value="closureForm.reason" type="textarea" :rows="2" placeholder="如：软件升级维护" />
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex justify-end gap-2.5">
          <NButton @click="showClosureModal = false">取消</NButton>
          <NButton type="primary" :loading="closureMut.isPending.value" @click="submitClosure">
            确认封闭场地
          </NButton>
        </div>
      </template>
    </NModal>

    <!-- Edit Software Modal -->
    <NModal v-model:show="showEditModal" preset="card" title="编辑软件档案" class="max-w-2xl">
      <NForm label-placement="top" class="grid grid-cols-1 sm:grid-cols-2 gap-x-4">
        <NFormItem label="软件名称" required>
          <NInput v-model:value="editForm.name" />
        </NFormItem>
        <NFormItem label="当前版本号" required>
          <NInput v-model:value="editForm.version" />
        </NFormItem>
        <NFormItem label="软件分类">
          <NSelect v-model:value="editForm.category" :options="categoryOptions" />
        </NFormItem>
        <NFormItem label="授权方式">
          <NSelect v-model:value="editForm.licenseType" :options="licenseTypeOptions" />
        </NFormItem>
        <NFormItem label="发行公司 / 开发商" class="sm:col-span-2">
          <NInput v-model:value="editForm.publisher" />
        </NFormItem>
        <NFormItem label="售后联系人">
          <NInput v-model:value="editForm.vendorContact" />
        </NFormItem>
        <NFormItem label="联系方式（电话 / 邮箱）">
          <NInput v-model:value="editForm.vendorPhone" />
        </NFormItem>
        <NFormItem label="最近更新日期">
          <NDatePicker v-model:formatted-value="editForm.lastUpdatedDate" type="date" value-format="yyyy-MM-dd" clearable class="w-full" />
        </NFormItem>
        <NFormItem label="下次计划更新日期">
          <NDatePicker v-model:formatted-value="editForm.nextUpdateDate" type="date" value-format="yyyy-MM-dd" clearable class="w-full" />
        </NFormItem>
        <NFormItem label="软件功能与实验特征描述" class="sm:col-span-2">
          <NInput v-model:value="editForm.features" type="textarea" :rows="3" />
        </NFormItem>
        <NFormItem label="部署关联实验室（可多选）" class="sm:col-span-2">
          <NSelect v-model:value="editForm.labIds" multiple filterable clearable :options="allLabOptions" />
        </NFormItem>
        <NFormItem label="维护备注" class="sm:col-span-2">
          <NInput v-model:value="editForm.remark" />
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex justify-end gap-2.5">
          <NButton @click="showEditModal = false">取消</NButton>
          <NButton type="primary" :loading="editMut.isPending.value" @click="editMut.mutate()">保存修改</NButton>
        </div>
      </template>
    </NModal>

    <!-- Complete Update Modal -->
    <NModal v-model:show="showUpdateModal" preset="card" title="登记软件版本更新" class="max-w-md">
      <NForm label-placement="top">
        <NFormItem label="更新后版本号" required>
          <NInput v-model:value="updateForm.version" placeholder="输入升级后的最新版本号" />
        </NFormItem>
        <NFormItem label="下次计划更新日期（不填默认顺延6个月）">
          <NDatePicker v-model:formatted-value="updateForm.nextUpdateDate" type="date" value-format="yyyy-MM-dd" clearable class="w-full" />
        </NFormItem>
        <NFormItem label="本次更新说明">
          <NInput v-model:value="updateForm.remark" type="textarea" :rows="2" placeholder="如：已完成新学期题库与补丁同步" />
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex justify-end gap-2.5">
          <NButton @click="showUpdateModal = false">取消</NButton>
          <NButton type="primary" :loading="completeMut.isPending.value" @click="completeMut.mutate()">
            确认完成更新
          </NButton>
        </div>
      </template>
    </NModal>
  </div>
</template>
