<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { refDebounced } from '@vueuse/core'
import {
  NButton,
  NEmpty,
  NIcon,
  NInput,
  NModal,
  NPagination,
  NResult,
  NSelect,
  NSpin,
  useMessage,
  type SelectOption,
} from 'naive-ui'
import { CheckmarkOutline, CloseOutline, SearchOutline, TimeOutline } from '@vicons/ionicons5'
import { getUserReviewList, submitUserReview } from '@/api/modules/user-review'
import type { UserReviewItem } from '@/api/types/user-review'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { ROLE_STUDENT, ROLE_TEACHER, type UserRole } from '@/constants/roles'

const queryClient = useQueryClient()
const message = useMessage()

useScrollAnimation()

const roleLabels: Record<UserRole, string> = {
  admin: '管理员',
  teacher: '教师',
  student: '学生',
}

const roleOptions: SelectOption[] = [
  { label: '教师', value: ROLE_TEACHER },
  { label: '学生', value: ROLE_STUDENT },
]

const query = reactive({
  keyword: '',
  role: null as UserRole | null,
  page: 1,
  size: 10,
})

const debouncedKeyword = refDebounced(computed(() => query.keyword), 300)

watch([debouncedKeyword, () => query.role], () => {
  query.page = 1
})

const queryParams = computed(() => ({
  keyword: debouncedKeyword.value || undefined,
  role: query.role || undefined,
  page: query.page,
  size: query.size,
}))

const { data: pageData, isLoading, isError } = useQuery({
  queryKey: ['user-reviews', queryParams],
  queryFn: () => getUserReviewList(queryParams.value).then((r) => r.data.data),
  placeholderData: (prev: unknown) => prev,
  refetchInterval: 30000,
  refetchIntervalInBackground: false,
})

const users = computed(() => pageData.value?.records ?? [])
const total = computed(() => pageData.value?.total ?? 0)
const pageCount = computed(() => Math.max(1, Math.ceil(total.value / query.size)))

const approvingUserId = ref<number | null>(null)
const rejectModalVisible = ref(false)
const rejectTarget = ref<UserReviewItem | null>(null)
const rejectComment = ref('')
const rejectingUserId = ref<number | null>(null)

const { mutate: doApprove } = useMutation({
  mutationFn: (userId: number) =>
    submitUserReview({
      userId,
      action: 'approve',
    }),
  onSuccess: () => {
    message.success('已通过用户审核')
    queryClient.invalidateQueries({ queryKey: ['user-reviews'] })
  },
  onError: (error) => {
    message.error(error instanceof Error ? error.message : '用户审核失败')
  },
})

const { mutate: doReject } = useMutation({
  mutationFn: ({ userId, comment }: { userId: number; comment: string }) =>
    submitUserReview({
      userId,
      action: 'reject',
      comment,
    }),
  onSuccess: () => {
    message.success('已驳回用户审核')
    closeRejectModal()
    queryClient.invalidateQueries({ queryKey: ['user-reviews'] })
  },
  onError: (error) => {
    message.error(error instanceof Error ? error.message : '驳回失败')
  },
})

function handleApprove(userId: number) {
  approvingUserId.value = userId
  doApprove(userId, {
    onSettled: () => {
      approvingUserId.value = null
    },
  })
}

function openRejectModal(user: UserReviewItem) {
  rejectTarget.value = user
  rejectComment.value = ''
  rejectModalVisible.value = true
}

function closeRejectModal() {
  rejectModalVisible.value = false
  rejectTarget.value = null
  rejectComment.value = ''
  rejectingUserId.value = null
}

function confirmReject() {
  const target = rejectTarget.value
  if (!target) return

  const comment = rejectComment.value.trim()
  if (!comment) {
    message.warning('请输入驳回备注')
    return
  }

  rejectingUserId.value = target.id
  doReject(
    { userId: target.id, comment },
    {
      onSettled: () => {
        rejectingUserId.value = null
      },
    },
  )
}

function handleRoleUpdate(value: string | number | null) {
  query.role = value ? (value as UserRole) : null
}

function formatDateTime(value: string) {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 19)
}
</script>

<template>
  <div class="space-y-5">
    <div class="nb-card p-6">
      <h1 class="text-xl lg:text-2xl font-semibold tracking-tight text-nb">用户审核</h1>
    </div>

    <div class="nb-card p-5">
      <div class="grid grid-cols-1 lg:grid-cols-[1fr_220px] gap-4">
        <NInput
          v-model:value="query.keyword"
          placeholder="搜索用户名、姓名、邮箱"
          clearable
          @keydown.enter="query.page = 1"
        >
          <template #prefix>
            <NIcon><SearchOutline /></NIcon>
          </template>
        </NInput>
        <NSelect
          :value="query.role"
          :options="roleOptions"
          clearable
          placeholder="按角色筛选"
          @update:value="handleRoleUpdate"
        />
      </div>
    </div>

    <NResult
      v-if="isError"
      status="error"
      title="加载失败"
      description="无法获取待审核用户列表，请稍后重试"
    />

    <div v-else-if="isLoading && !users.length" class="nb-card p-12 flex justify-center">
      <NSpin size="large" />
    </div>

    <div v-else-if="!users.length" class="nb-card py-14">
      <NEmpty description="暂无待审核用户" />
    </div>

    <div v-else class="nb-card overflow-x-auto">
      <table class="min-w-full text-sm">
        <thead class="bg-surface-alt/70 border-b border-nb text-nb-secondary">
          <tr>
            <th class="px-4 py-3 text-left font-semibold text-xs">用户名</th>
            <th class="px-4 py-3 text-left font-semibold text-xs">姓名</th>
            <th class="px-4 py-3 text-left font-semibold text-xs">角色</th>
            <th class="px-4 py-3 text-left font-semibold text-xs">院系</th>
            <th class="px-4 py-3 text-left font-semibold text-xs">注册时间</th>
            <th class="px-4 py-3 text-right font-semibold text-xs">操作</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-nb">
          <tr v-for="user in users" :key="user.id" class="hover:bg-surface-alt/35 transition-colors">
            <td class="px-4 py-3.5 font-medium text-nb tabular-nums">@{{ user.username }}</td>
            <td class="px-4 py-3.5 text-nb">{{ user.realName }}</td>
            <td class="px-4 py-3.5 text-nb-secondary">{{ roleLabels[user.role] ?? user.role }}</td>
            <td class="px-4 py-3.5 text-nb-secondary">{{ user.department || '-' }}</td>
            <td class="px-4 py-3.5 text-nb-muted tabular-nums">
              <span class="inline-flex items-center gap-1.5">
                <NIcon size="14"><TimeOutline /></NIcon>
                {{ formatDateTime(user.createdAt) }}
              </span>
            </td>
            <td class="px-4 py-3.5">
              <div class="flex justify-end gap-2">
                <NButton
                  type="primary"
                  size="small"
                  :loading="approvingUserId === user.id"
                  @click="handleApprove(user.id)"
                >
                  <template #icon><NIcon><CheckmarkOutline /></NIcon></template>
                  通过
                </NButton>
                <NButton type="error" ghost size="small" @click="openRejectModal(user)">
                  <template #icon><NIcon><CloseOutline /></NIcon></template>
                  驳回
                </NButton>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="total > query.size" class="flex justify-center">
      <NPagination
        :page="query.page"
        :page-count="pageCount"
        @update:page="(page) => { query.page = page }"
      />
    </div>

    <NModal
      v-model:show="rejectModalVisible"
      preset="card"
      title="驳回用户审核"
      class="max-w-lg"
      :mask-closable="false"
    >
      <div v-if="rejectTarget" class="space-y-4">
        <div class="bg-surface-alt/60 border border-nb rounded-xl p-3.5">
          <p class="text-sm font-semibold text-nb">{{ rejectTarget.realName }}</p>
          <p class="text-xs text-nb-secondary mt-0.5">
            @{{ rejectTarget.username }} · {{ roleLabels[rejectTarget.role] ?? rejectTarget.role }}
          </p>
        </div>
        <NInput
          v-model:value="rejectComment"
          type="textarea"
          placeholder="请输入驳回备注"
          :autosize="{ minRows: 3, maxRows: 6 }"
        />
        <div class="flex justify-end gap-2.5">
          <NButton @click="closeRejectModal">取消</NButton>
          <NButton
            type="error"
            :loading="rejectingUserId === rejectTarget.id"
            @click="confirmReject"
          >
            确认驳回
          </NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
