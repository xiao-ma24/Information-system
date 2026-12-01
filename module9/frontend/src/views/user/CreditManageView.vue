<script setup lang="ts">
import { computed, h, ref, watch } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { useRoute, useRouter } from 'vue-router'
import {
  NDataTable,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  NModal,
  NResult,
  NSpin,
  NTag,
  useMessage,
  type DataTableColumns,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import { AddOutline, ArrowBackOutline } from '@vicons/ionicons5'
import { adjustCredit, getCreditRecords, getUser } from '@/api/modules/user'
import type { CreditRecord } from '@/api/types/user'
import { useOverlayScrollLock } from '@/composables/useOverlayScrollLock'
import { formatDateTime } from '@/utils/date'

const route = useRoute()
const router = useRouter()
const message = useMessage()
const queryClient = useQueryClient()

const showModal = ref(false)
const formRef = ref<FormInst | null>(null)
const saving = ref(false)
const adjustModel = ref({ change: 0, reason: '' })
const { lock: lockOverlayScroll, unlock: unlockOverlayScroll } = useOverlayScrollLock('credit-manage-modal')

watch(showModal, (visible) => {
  if (visible) {
    lockOverlayScroll()
    return
  }
  unlockOverlayScroll()
})

const formRules: FormRules = {
  change: { required: true, type: 'number', message: '请输入变动值', trigger: 'blur' },
  reason: { required: true, message: '请输入原因', trigger: 'blur' },
}

const columns: DataTableColumns<CreditRecord> = [
  {
    title: '变动',
    key: 'change',
    width: 100,
    render: (row) =>
      h(
        NTag,
        { type: row.change > 0 ? 'success' : 'error', size: 'small', bordered: false },
        () => `${row.change > 0 ? '+' : ''}${row.change}`,
      ),
  },
  { title: '原因', key: 'reason' },
  { title: '时间', key: 'createdAt', width: 180, render: (row) => formatDateTime(row.createdAt) },
]

const userId = computed(() => {
  const n = Number(route.params.id)
  return Number.isFinite(n) ? n : 0
})

const { data: user, isLoading: userLoading, isError: userError } = useQuery({
  queryKey: ['users', 'detail', userId],
  queryFn: () => getUser(userId.value).then((r) => r.data.data),
})

const { data: creditData, isLoading: creditLoading, isError: creditError } = useQuery({
  queryKey: ['users', 'credit-records', userId, { page: 1, size: 50 }],
  queryFn: () => getCreditRecords(userId.value, { page: 1, size: 50 }).then((r) => r.data.data),
})

const records = computed(() => creditData.value?.records ?? [])
const total = computed(() => creditData.value?.total ?? 0)
const loading = computed(() => userLoading.value || creditLoading.value)
const hasError = computed(() => userError.value || creditError.value)

const adjustMutation = useMutation({
  mutationFn: (params: { change: number; reason: string }) => adjustCredit(userId.value, params),
  onSuccess: () => {
    message.success('积分已调整')
    showModal.value = false
    queryClient.invalidateQueries({ queryKey: ['users'] })
  },
  onError: () => {
    message.error('操作失败')
  },
  onSettled: () => {
    saving.value = false
  },
})

async function handleAdjust() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  saving.value = true
  adjustMutation.mutate(adjustModel.value)
}
</script>

<template>
  <div class="space-y-5 max-w-5xl mx-auto">
    <button
      class="inline-flex items-center gap-1.5 text-sm font-medium text-nb-secondary hover:text-primary bg-surface border border-nb rounded-lg px-3.5 py-1.5 transition-colors cursor-pointer"
      @click="router.back()"
    >
      <NIcon><ArrowBackOutline /></NIcon>
      返回
    </button>

    <NSpin :show="loading">
      <NResult v-if="hasError" status="error" title="加载失败" description="无法获取信用信息，请稍后重试" />
      <template v-else-if="user">
        <div class="nb-card p-6 flex items-center justify-between flex-wrap gap-4 mb-5">
          <div>
            <h1 class="text-xl lg:text-2xl font-semibold tracking-tight text-nb">{{ user.realName }} 的信用管理</h1>
            <p class="text-xs text-nb-muted mt-1">@{{ user.username }} · {{ user.department || '未填院系' }}</p>
          </div>
          <button
            class="bg-[#0D9488] hover:bg-[#0F766E] text-white rounded-lg px-4 py-2 font-medium text-sm transition-colors flex items-center gap-1.5 cursor-pointer"
            @click="
              showModal = true;
              adjustModel = { change: 0, reason: '' };
            "
          >
            <NIcon><AddOutline /></NIcon>
            调整积分
          </button>
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-3 gap-4 mb-5">
          <div class="nb-card p-5">
            <p class="text-xs font-medium text-nb-secondary">当前积分</p>
            <div class="flex items-baseline gap-2.5 mt-1.5">
              <p class="text-3xl font-semibold text-nb tabular-nums">{{ user.creditScore }}</p>
              <span
                v-if="user.creditScore >= 80"
                class="px-2 py-0.5 bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300 rounded-full text-xs font-medium"
              >
                信用良好
              </span>
              <span
                v-else-if="user.creditScore >= 60"
                class="px-2 py-0.5 bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300 rounded-full text-xs font-medium"
              >
                信用一般
              </span>
              <span
                v-else
                class="px-2 py-0.5 bg-rose-50 text-rose-700 dark:bg-rose-500/15 dark:text-rose-300 rounded-full text-xs font-medium"
              >
                信用较低
              </span>
            </div>
          </div>

          <div class="nb-card p-5">
            <p class="text-xs font-medium text-nb-secondary">用户角色</p>
            <p class="text-2xl font-semibold text-nb mt-1.5 capitalize">{{ user.role }}</p>
          </div>

          <div class="nb-card p-5">
            <p class="text-xs font-medium text-nb-secondary">变动记录</p>
            <p class="text-3xl font-semibold text-nb mt-1.5 tabular-nums">{{ total }}</p>
          </div>
        </div>

        <div class="nb-card overflow-hidden">
          <div class="px-6 py-4 border-b border-nb bg-surface-alt/50">
            <h3 class="font-semibold text-sm text-nb">积分变动记录</h3>
          </div>
          <NDataTable :columns="columns" :data="records" :bordered="false" />
        </div>
      </template>
    </NSpin>

    <NModal v-model:show="showModal" :auto-focus="false" transform-origin="center" class="max-w-md">
      <div class="bg-surface border border-nb rounded-xl nb-shadow-lg overflow-hidden">
        <div class="px-6 py-4 border-b border-nb bg-surface-alt/50">
          <h3 class="font-semibold text-base text-nb">调整信用积分</h3>
        </div>
        <div class="p-6">
          <NForm ref="formRef" :model="adjustModel" :rules="formRules" label-placement="top">
            <NFormItem path="change" label="积分变动（正数加分，负数扣分）">
              <NInputNumber v-model:value="adjustModel.change" class="w-full" />
            </NFormItem>
            <NFormItem path="reason" label="原因">
              <NInput v-model:value="adjustModel.reason" type="textarea" :rows="3" placeholder="请输入调整原因" />
            </NFormItem>
            <div class="flex gap-2.5 justify-end">
              <button
                type="button"
                class="bg-surface text-nb border border-nb rounded-lg px-4 py-2 font-medium text-sm hover:bg-surface-alt cursor-pointer"
                @click="showModal = false"
              >
                取消
              </button>
              <button
                type="button"
                class="bg-[#0D9488] hover:bg-[#0F766E] text-white rounded-lg px-4 py-2 font-medium text-sm disabled:opacity-50 cursor-pointer"
                :disabled="saving"
                @click="handleAdjust"
              >
                {{ saving ? '处理中...' : '确认' }}
              </button>
            </div>
          </NForm>
        </div>
      </div>
    </NModal>
  </div>
</template>
