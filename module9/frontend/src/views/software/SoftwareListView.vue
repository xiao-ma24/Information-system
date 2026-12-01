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
  NPagination,
  NResult,
  NSelect,
  NSpin,
  NSwitch,
  NTag,
  useMessage,
} from 'naive-ui'
import {
  AddOutline,
  AppsOutline,
  EyeOutline,
  SearchOutline,
} from '@vicons/ionicons5'
import { useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { getLabList } from '@/api/modules/lab'
import {
  createSoftware,
  getSoftwareList,
} from '@/api/modules/software'
import { softwareKeys } from '@/api/query-keys'
import type { Lab } from '@/api/types/lab'
import type { SoftwareUpdateStatus } from '@/api/types/software'

const router = useRouter()
const message = useMessage()
const queryClient = useQueryClient()

const query = reactive({
  keyword: '',
  category: null as string | null,
  dueOnly: false,
  page: 1,
  size: 12,
})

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
  due_soon: '临近更新',
  overdue: '超期需更新',
}

const STATUS_TYPES: Record<SoftwareUpdateStatus, 'success' | 'warning' | 'error'> = {
  normal: 'success',
  due_soon: 'warning',
  overdue: 'error',
}

const queryParams = computed(() => ({
  keyword: query.keyword.trim() || undefined,
  category: query.category ?? undefined,
  dueOnly: query.dueOnly || undefined,
  page: query.page,
  size: query.size,
}))

const { data: pageData, isLoading, isError } = useQuery({
  queryKey: [...softwareKeys.root, 'list', queryParams],
  queryFn: () => getSoftwareList(queryParams.value).then((r) => r.data.data),
})

const { data: labsData } = useQuery({
  queryKey: ['labs', 'software-select'],
  queryFn: () => getLabList({ page: 1, size: 100 }).then((r) => r.data.data),
})

const labOptions = computed(() =>
  (labsData.value?.records ?? []).map((lab: Lab) => ({
    label: `${lab.name}（${lab.location}）`,
    value: lab.id,
  })),
)

const softwares = computed(() => pageData.value?.records ?? [])
const total = computed(() => pageData.value?.total ?? 0)
const pageCount = computed(() => Math.ceil(total.value / query.size))

// Create Modal
const showModal = ref(false)
const form = reactive({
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

function openCreate() {
  form.name = ''
  form.version = ''
  form.category = '专业教学软件'
  form.publisher = ''
  form.vendorContact = ''
  form.vendorPhone = ''
  form.licenseType = '校园年度订阅'
  form.features = ''
  form.lastUpdatedDate = null
  form.nextUpdateDate = null
  form.remark = ''
  form.labIds = []
  showModal.value = true
}

const saveMut = useMutation({
  mutationFn: () =>
    createSoftware({
      name: form.name.trim(),
      version: form.version.trim(),
      category: form.category,
      publisher: form.publisher.trim(),
      vendorContact: form.vendorContact.trim() || undefined,
      vendorPhone: form.vendorPhone.trim() || undefined,
      licenseType: form.licenseType || undefined,
      features: form.features.trim() || undefined,
      lastUpdatedDate: form.lastUpdatedDate,
      nextUpdateDate: form.nextUpdateDate,
      remark: form.remark.trim() || undefined,
      labIds: form.labIds,
    }),
  onSuccess: () => {
    message.success('软件档案已创建')
    showModal.value = false
    queryClient.invalidateQueries({ queryKey: [...softwareKeys.root] })
    queryClient.invalidateQueries({ queryKey: ['labs'] })
  },
  onError: (e) => message.error(e instanceof Error ? e.message : '保存软件档案失败'),
})

function handleSave() {
  if (!form.name.trim() || !form.version.trim()) {
    message.warning('请填写软件名称与当前版本号')
    return
  }
  saveMut.mutate()
}

function goDetail(id: number) {
  router.push(`/admin/software/${id}`)
}
</script>

<template>
  <div class="space-y-5">
    <!-- Header -->
    <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
      <div class="flex items-center gap-3.5">
        <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
          <NIcon :size="22"><AppsOutline /></NIcon>
        </div>
        <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">软件管理</h1>
      </div>

      <NButton type="primary" @click="openCreate">
        <template #icon><NIcon><AddOutline /></NIcon></template>
        新增软件
      </NButton>
    </div>

    <!-- Single-row Horizontal Filter Bar -->
    <div class="nb-card p-4 md:px-5 flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap items-center gap-3 flex-1 min-w-0">
        <NInput
          v-model:value="query.keyword"
          clearable
          placeholder="搜索软件名称或发行公司"
          :style="{ width: '260px', maxWidth: '100%' }"
          @update:value="query.page = 1"
        >
          <template #prefix><NIcon :size="16"><SearchOutline /></NIcon></template>
        </NInput>

        <NSelect
          v-model:value="query.category"
          :options="categoryOptions"
          clearable
          placeholder="全部软件分类"
          :consistent-menu-width="false"
          :style="{ width: '168px' }"
          @update:value="query.page = 1"
        />

        <div class="flex items-center gap-2 text-sm text-nb-secondary whitespace-nowrap">
          <NSwitch v-model:value="query.dueOnly" @update:value="query.page = 1" />
          <span>仅看待更新预警</span>
        </div>
      </div>

      <span class="text-xs text-nb-secondary whitespace-nowrap">
        共 <strong class="text-nb tabular-nums">{{ total }}</strong> 款软件
      </span>
    </div>

    <!-- Minimalist Card Grid -->
    <NSpin :show="isLoading">
      <NResult v-if="isError" status="error" title="加载失败" description="无法获取软件台账，请稍后重试" />

      <div v-else-if="softwares.length" class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
        <div
          v-for="item in softwares"
          :key="item.id"
          class="nb-card p-5 flex flex-col justify-between gap-4 hover:border-teal-500/40 transition-colors cursor-pointer"
          @click="goDetail(item.id)"
        >
          <div class="space-y-1.5">
            <div class="flex items-start justify-between gap-2">
              <h3 class="text-base font-semibold text-nb leading-snug">{{ item.name }}</h3>
              <NTag :type="STATUS_TYPES[item.status]" size="small" class="shrink-0">
                {{ STATUS_LABELS[item.status] }}
              </NTag>
            </div>
            <p class="text-xs text-nb-muted tabular-nums">
              版本 {{ item.version }} · {{ item.category }}
            </p>
          </div>

          <div class="flex items-center justify-between pt-3 border-t border-nb" @click.stop>
            <span class="text-xs text-nb-secondary truncate">
              {{ item.deployedLabs?.length ? `已部署 ${item.deployedLabs.length} 间实验室` : '暂未关联实验室' }}
            </span>
            <NButton size="small" type="primary" ghost @click="goDetail(item.id)">
              <template #icon><NIcon><EyeOutline /></NIcon></template>
              查看详情
            </NButton>
          </div>
        </div>
      </div>

      <div v-else class="nb-card py-16 text-center text-sm text-nb-muted">
        暂无符合条件的软件记录
      </div>
    </NSpin>

    <div v-if="pageCount > 1" class="flex justify-center pt-2">
      <NPagination :page="query.page" :page-count="pageCount" @update:page="(p: number) => { query.page = p }" />
    </div>

    <!-- Create Software Modal -->
    <NModal v-model:show="showModal" preset="card" title="新增软件档案" class="max-w-2xl">
      <NForm label-placement="top" class="grid grid-cols-1 sm:grid-cols-2 gap-x-4">
        <NFormItem label="软件名称" required>
          <NInput v-model:value="form.name" placeholder="如 Wind 金融终端（高校版）" />
        </NFormItem>
        <NFormItem label="当前版本号" required>
          <NInput v-model:value="form.version" placeholder="如 24.10.2" />
        </NFormItem>
        <NFormItem label="软件分类">
          <NSelect v-model:value="form.category" :options="categoryOptions" />
        </NFormItem>
        <NFormItem label="授权方式">
          <NSelect v-model:value="form.licenseType" :options="licenseTypeOptions" />
        </NFormItem>
        <NFormItem label="发行公司 / 开发商" class="sm:col-span-2">
          <NInput v-model:value="form.publisher" placeholder="如 万得信息技术股份有限公司" />
        </NFormItem>
        <NFormItem label="售后联系人">
          <NInput v-model:value="form.vendorContact" placeholder="如 周大客户经理" />
        </NFormItem>
        <NFormItem label="联系方式（电话 / 邮箱）">
          <NInput v-model:value="form.vendorPhone" placeholder="如 400-820-9463 / edu@wind.com.cn" />
        </NFormItem>
        <NFormItem label="最近更新日期">
          <NDatePicker v-model:formatted-value="form.lastUpdatedDate" type="date" value-format="yyyy-MM-dd" clearable class="w-full" />
        </NFormItem>
        <NFormItem label="下次计划更新日期">
          <NDatePicker v-model:formatted-value="form.nextUpdateDate" type="date" value-format="yyyy-MM-dd" clearable class="w-full" />
        </NFormItem>
        <NFormItem label="软件功能与实验特征描述" class="sm:col-span-2">
          <NInput v-model:value="form.features" type="textarea" :rows="3" placeholder="说明该软件支持的核心实验功能、模块及专业特征" />
        </NFormItem>
        <NFormItem label="部署关联实验室（可多选）" class="sm:col-span-2">
          <NSelect
            v-model:value="form.labIds"
            multiple
            filterable
            clearable
            :options="labOptions"
            placeholder="可选择已安装该软件的实验室，也可后续在新建实验室时关联"
          />
        </NFormItem>
        <NFormItem label="维护备注" class="sm:col-span-2">
          <NInput v-model:value="form.remark" placeholder="选填，如季度数据包升级提醒等" />
        </NFormItem>
      </NForm>

      <template #footer>
        <div class="flex justify-end gap-2.5">
          <NButton @click="showModal = false">取消</NButton>
          <NButton type="primary" :loading="saveMut.isPending.value" @click="handleSave">保存</NButton>
        </div>
      </template>
    </NModal>
  </div>
</template>
