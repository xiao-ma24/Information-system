<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NModal,
  NPagination,
  NResult,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import {
  BusinessOutline,
  ChevronForwardOutline,
  KeyOutline,
  MailOutline,
  PeopleOutline,
  PersonOutline,
  SchoolOutline,
  SearchOutline,
  ShieldCheckmarkOutline,
  StarOutline,
} from '@vicons/ionicons5'
import { useRouter } from 'vue-router'
import { refDebounced } from '@vueuse/core'
import { getUserList, resetUserPassword, updateUser } from '@/api/modules/user'
import type { UserInfo } from '@/api/types/user'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import type { UserRole } from '@/constants/roles'

const router = useRouter()
const message = useMessage()
const queryClient = useQueryClient()
useScrollAnimation()

const roleConfig: Record<UserRole, { label: string; avatarBg: string; tagCls: string }> = {
  admin: {
    label: '管理员',
    avatarBg: 'bg-indigo-600',
    tagCls: 'bg-indigo-50 text-indigo-700 dark:bg-indigo-500/15 dark:text-indigo-300',
  },
  teacher: {
    label: '教师',
    avatarBg: 'bg-sky-600',
    tagCls: 'bg-sky-50 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300',
  },
  student: {
    label: '学生',
    avatarBg: 'bg-[#0D9488]',
    tagCls: 'bg-teal-50 text-primary dark:bg-teal-500/15',
  },
}

const gradeLabels: Record<number, string> = {
  1: '大一',
  2: '大二',
  3: '大三',
  4: '大四',
  5: '硕士研究生',
  6: '博士研究生',
}

const roleFilters: { value: string | null; label: string; icon: typeof PeopleOutline }[] = [
  { value: null, label: '全部', icon: PeopleOutline },
  { value: 'admin', label: '管理员', icon: ShieldCheckmarkOutline },
  { value: 'teacher', label: '教师', icon: SchoolOutline },
  { value: 'student', label: '学生', icon: PersonOutline },
]

const query = reactive({
  keyword: '',
  role: null as string | null,
  page: 1,
  size: 12,
})

const keywordRef = computed(() => query.keyword)
const debouncedKeyword = refDebounced(keywordRef, 300)

const queryParams = computed(() => ({
  keyword: debouncedKeyword.value || undefined,
  role: query.role ?? undefined,
  page: query.page,
  size: query.size,
}))

const { data: pageData, isLoading: loading, isError } = useQuery({
  queryKey: ['users', 'list', queryParams],
  queryFn: () => getUserList(queryParams.value).then((r) => r.data.data),
  placeholderData: (prev: unknown) => prev,
})

const users = computed(() => (pageData.value?.records ?? []).filter((user) => user.status !== 'pending'))
const total = computed(() => pageData.value?.total ?? 0)
const visibleUserCount = computed(() => users.value.length)

const { data: allData } = useQuery({
  queryKey: ['users', 'stats', 'all'],
  queryFn: () => getUserList({ page: 1, size: 1 }).then((r) => r.data.data),
})
const { data: teacherData } = useQuery({
  queryKey: ['users', 'stats', 'teacher'],
  queryFn: () => getUserList({ page: 1, size: 1, role: 'teacher' }).then((r) => r.data.data),
})
const { data: studentData } = useQuery({
  queryKey: ['users', 'stats', 'student'],
  queryFn: () => getUserList({ page: 1, size: 1, role: 'student' }).then((r) => r.data.data),
})

const totalAll = computed(() => allData.value?.total ?? 0)
const totalTeachers = computed(() => teacherData.value?.total ?? 0)
const totalStudents = computed(() => studentData.value?.total ?? 0)

const hasActiveFilters = computed(() => query.role !== null || debouncedKeyword.value)

// Student booking permission & grade modal
const showPermModal = ref(false)
const savingPerm = ref(false)
const permModel = reactive({
  userId: null as number | null,
  realName: '',
  username: '',
  grade: 3,
  bookingPermission: true,
})

function openPermModal(user: UserInfo) {
  permModel.userId = user.id
  permModel.realName = user.realName
  permModel.username = user.username
  permModel.grade = user.grade ?? 3
  permModel.bookingPermission = Boolean(user.bookingPermission)
  showPermModal.value = true
}

async function handleSavePerm() {
  if (permModel.userId == null) return
  savingPerm.value = true
  try {
    await updateUser(permModel.userId, {
      grade: Number(permModel.grade),
      bookingPermission: permModel.bookingPermission,
    })
    message.success('学生年级与预约许可已更新')
    showPermModal.value = false
    queryClient.invalidateQueries({ queryKey: ['users'] })
  } catch (err) {
    message.error(err instanceof Error ? err.message : '更新准入权限失败')
  } finally {
    savingPerm.value = false
  }
}

// Reset Password Modal
const resetPasswordFormRef = ref<FormInst | null>(null)
const showResetPasswordModal = ref(false)
const resettingPassword = ref(false)
const generatedTemporaryPassword = ref('')
const generatedTemporaryPasswordActive = ref(false)
const resetPasswordModel = reactive({
  userId: null as number | null,
  username: '',
  realName: '',
  newPassword: '',
  confirmPassword: '',
})

const resetPasswordRules: FormRules = {
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码至少 6 个字符', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认新密码', trigger: 'blur' },
    {
      validator: (_rule, value: string) =>
        value === resetPasswordModel.newPassword ? true : new Error('两次密码不一致'),
      trigger: 'blur',
    },
  ],
}

function resetResetPasswordModel() {
  resetPasswordModel.userId = null
  resetPasswordModel.username = ''
  resetPasswordModel.realName = ''
  resetPasswordModel.newPassword = ''
  resetPasswordModel.confirmPassword = ''
  generatedTemporaryPassword.value = ''
  generatedTemporaryPasswordActive.value = false
}

function openResetPassword(user: UserInfo) {
  resetPasswordModel.userId = user.id
  resetPasswordModel.username = user.username
  resetPasswordModel.realName = user.realName
  resetPasswordModel.newPassword = ''
  resetPasswordModel.confirmPassword = ''
  generatedTemporaryPassword.value = ''
  generatedTemporaryPasswordActive.value = false
  showResetPasswordModal.value = true
}

function closeResetPasswordModal() {
  showResetPasswordModal.value = false
  resetResetPasswordModel()
}

function generateTemporaryPasswordValue(length = 12): string {
  const characters = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
  const randomValues = new Uint32Array(length)

  if (typeof crypto !== 'undefined' && typeof crypto.getRandomValues === 'function') {
    crypto.getRandomValues(randomValues)
  } else {
    for (let index = 0; index < length; index += 1) {
      randomValues[index] = Math.floor(Math.random() * Number.MAX_SAFE_INTEGER)
    }
  }

  return Array.from(randomValues, (value) => characters[value % characters.length]).join('')
}

function applyGeneratedTemporaryPassword(password: string) {
  resetPasswordModel.newPassword = password
  resetPasswordModel.confirmPassword = password
  generatedTemporaryPassword.value = password
  generatedTemporaryPasswordActive.value = true
}

function isGeneratedTemporaryPassword(): boolean {
  return (
    generatedTemporaryPasswordActive.value
    && generatedTemporaryPassword.value.length > 0
    && resetPasswordModel.newPassword === generatedTemporaryPassword.value
    && resetPasswordModel.confirmPassword === generatedTemporaryPassword.value
  )
}

function handleGenerateTemporaryPassword() {
  applyGeneratedTemporaryPassword(generateTemporaryPasswordValue())
  message.success('已生成临时密码')
}

async function copyPasswordToClipboard(password: string): Promise<boolean> {
  if (typeof navigator === 'undefined' || !navigator.clipboard?.writeText) {
    return false
  }
  try {
    await navigator.clipboard.writeText(password)
    return true
  } catch {
    return false
  }
}

function getUserInitial(name: string): string {
  return name ? name.charAt(0) : '?'
}

function getCreditColor(score: number): string {
  if (score >= 80) return 'bg-emerald-500'
  if (score >= 60) return 'bg-amber-500'
  return 'bg-rose-500'
}

function handleRoleFilter(value: string | null) {
  query.role = value
  query.page = 1
}

function handleSearch() {
  query.page = 1
}

function goCredit(id: number) {
  router.push(`/admin/users/${id}/credit`)
}

async function handleResetPassword() {
  try {
    await resetPasswordFormRef.value?.validate()
  } catch {
    return
  }

  if (resetPasswordModel.userId == null) {
    return
  }

  const passwordToCopy = resetPasswordModel.newPassword
  const temporary = isGeneratedTemporaryPassword()

  resettingPassword.value = true
  try {
    await resetUserPassword(resetPasswordModel.userId, {
      newPassword: passwordToCopy,
      temporary,
    })

    const copied = await copyPasswordToClipboard(passwordToCopy)
    if (copied) {
      message.success(temporary ? '临时密码已重置并复制到剪贴板' : '新密码已重置并复制到剪贴板')
      closeResetPasswordModal()
      return
    }

    message.error(
      temporary
        ? '临时密码已重置，但自动复制失败，请先手动复制当前密码'
        : '新密码已重置，但自动复制失败，请先手动复制当前密码',
    )
  } catch (error) {
    message.error(error instanceof Error ? error.message : '重置密码失败')
  } finally {
    resettingPassword.value = false
  }
}
</script>

<template>
  <div class="space-y-6">
    <!-- Header -->
    <div class="nb-card p-6">
      <h1 class="text-xl lg:text-2xl font-semibold tracking-tight text-nb">用户管理</h1>
    </div>

    <!-- Stat Cards -->
    <div class="grid grid-cols-1 sm:grid-cols-3 gap-4">
      <div class="nb-card p-5 flex items-start justify-between">
        <div>
          <p class="text-xs font-medium text-nb-secondary">用户总数</p>
          <p class="text-2xl font-semibold text-nb mt-1.5 tabular-nums">{{ totalAll }}</p>
        </div>
        <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center">
          <NIcon :component="PeopleOutline" :size="20" />
        </div>
      </div>

      <div class="nb-card p-5 flex items-start justify-between">
        <div>
          <p class="text-xs font-medium text-nb-secondary">教师</p>
          <p class="text-2xl font-semibold text-nb mt-1.5 tabular-nums">{{ totalTeachers }}</p>
        </div>
        <div class="w-10 h-10 rounded-xl bg-sky-50 dark:bg-sky-500/15 text-sky-600 flex items-center justify-center">
          <NIcon :component="SchoolOutline" :size="20" />
        </div>
      </div>

      <div class="nb-card p-5 flex items-start justify-between">
        <div>
          <p class="text-xs font-medium text-nb-secondary">学生</p>
          <p class="text-2xl font-semibold text-nb mt-1.5 tabular-nums">{{ totalStudents }}</p>
        </div>
        <div class="w-10 h-10 rounded-xl bg-indigo-50 dark:bg-indigo-500/15 text-indigo-600 flex items-center justify-center">
          <NIcon :component="PersonOutline" :size="20" />
        </div>
      </div>
    </div>

    <!-- Search + Role Filter -->
    <div class="nb-card p-5">
      <div class="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-4">
        <div class="flex-1 max-w-md">
          <NInput
            v-model:value="query.keyword"
            placeholder="搜索用户名、姓名..."
            clearable
            @keydown.enter="handleSearch"
          >
            <template #prefix>
              <NIcon class="text-nb-muted"><SearchOutline /></NIcon>
            </template>
          </NInput>
        </div>

        <div class="flex items-center gap-2 flex-wrap">
          <button
            v-for="filter in roleFilters"
            :key="String(filter.value)"
            class="px-3.5 py-1.5 rounded-lg text-sm font-medium transition-colors border flex items-center gap-1.5 cursor-pointer"
            :class="
              query.role === filter.value
                ? 'bg-[#0D9488] text-white border-[#0D9488]'
                : 'bg-surface text-nb-secondary border-nb hover:text-nb hover:border-teal-500/40'
            "
            @click="handleRoleFilter(filter.value)"
          >
            <NIcon :size="15"><component :is="filter.icon" /></NIcon>
            {{ filter.label }}
          </button>
        </div>
      </div>
    </div>

    <div class="text-xs text-nb-muted">
      找到 <strong class="text-nb tabular-nums">{{ visibleUserCount }}</strong> 名用户
    </div>

    <NResult v-if="isError" status="error" title="加载失败" description="无法获取用户列表，请稍后重试" />

    <!-- User Card Grid -->
    <div v-else-if="users.length" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-5">
      <div
        v-for="user in users"
        :key="user.id"
        data-e2e="hover-card"
        class="nb-card p-5 cursor-pointer flex flex-col justify-between"
        @click="goCredit(user.id)"
      >
        <div>
          <div class="flex flex-col items-center mb-4">
            <div class="relative mb-2.5">
              <div
                class="w-14 h-14 rounded-full flex items-center justify-center overflow-hidden shadow-xs"
                :class="user.avatar ? '' : (roleConfig[user.role]?.avatarBg ?? 'bg-slate-400')"
              >
                <img v-if="user.avatar" :src="user.avatar" class="w-full h-full object-cover" />
                <span v-else class="text-lg font-semibold text-white">{{ getUserInitial(user.realName) }}</span>
              </div>
              <span
                class="absolute bottom-0 right-0 w-3.5 h-3.5 rounded-full border-2 border-white dark:border-zinc-900"
                :class="user.status === 'active' ? 'bg-emerald-500' : 'bg-slate-400'"
              />
            </div>

            <p class="text-base font-semibold text-nb truncate max-w-full">{{ user.realName }}</p>
            <p class="text-xs text-nb-muted truncate max-w-full">@{{ user.username }}</p>

            <div class="mt-2 flex items-center gap-1.5 flex-wrap justify-center">
              <span
                class="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium"
                :class="roleConfig[user.role]?.tagCls ?? 'bg-surface-alt text-nb'"
              >
                <NIcon :size="12">
                  <component :is="user.role === 'admin' ? ShieldCheckmarkOutline : user.role === 'teacher' ? SchoolOutline : PersonOutline" />
                </NIcon>
                {{ roleConfig[user.role]?.label ?? user.role }}
              </span>
              <span
                v-if="user.role === 'student' && user.grade"
                class="px-2 py-0.5 rounded-full text-[11px] font-medium bg-surface-alt text-nb-secondary"
              >
                {{ gradeLabels[user.grade] ?? `${user.grade}年级` }}
              </span>
              <span
                v-if="user.role === 'student' && user.bookingPermission !== undefined"
                class="px-2 py-0.5 rounded-full text-[11px] font-medium"
                :class="user.bookingPermission ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300' : 'bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300'"
              >
                {{ user.bookingPermission ? '已授权预约' : '未授权' }}
              </span>
            </div>
          </div>

          <div class="border-t border-nb my-3.5" />

          <div class="space-y-2 text-xs">
            <div class="flex items-center gap-2">
              <span class="w-12 text-nb-muted flex-shrink-0">账号</span>
              <span class="text-nb truncate flex-1 min-w-0 tabular-nums">{{ user.username || '-' }}</span>
            </div>
            <div class="flex items-center gap-2">
              <span class="w-12 text-nb-muted flex-shrink-0 flex items-center gap-1">
                <NIcon :size="13"><BusinessOutline /></NIcon>院系
              </span>
              <span class="text-nb truncate flex-1 min-w-0">{{ user.department || '-' }}</span>
            </div>
            <div class="flex items-center gap-2">
              <span class="w-12 text-nb-muted flex-shrink-0 flex items-center gap-1">
                <NIcon :size="13"><MailOutline /></NIcon>邮箱
              </span>
              <span class="text-nb truncate flex-1 min-w-0">{{ user.email || '-' }}</span>
            </div>
            <div class="flex items-center gap-2">
              <span class="w-12 text-nb-muted flex-shrink-0 flex items-center gap-1">
                <NIcon :size="13"><StarOutline /></NIcon>信用
              </span>
              <span class="font-semibold text-nb ml-auto text-sm tabular-nums">{{ user.creditScore }}</span>
            </div>
          </div>

          <div class="mt-2.5 w-full">
            <div class="h-1.5 rounded-full w-full bg-surface-alt overflow-hidden">
              <div
                class="h-full rounded-full transition-all duration-500"
                :class="getCreditColor(user.creditScore)"
                :style="{ width: `${Math.min(user.creditScore, 100)}%` }"
              />
            </div>
          </div>
        </div>

        <div class="mt-4 space-y-2">
          <button
            class="w-full flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg text-xs font-medium bg-teal-50 hover:bg-teal-100 text-primary dark:bg-teal-500/15 dark:text-[#2DD4BF] transition-colors cursor-pointer"
            @click.stop="goCredit(user.id)"
          >
            <NIcon :size="14"><StarOutline /></NIcon>
            信用管理
            <NIcon :size="13" class="ml-auto"><ChevronForwardOutline /></NIcon>
          </button>

          <button
            v-if="user.role === 'student'"
            class="w-full flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg text-xs font-medium bg-surface-alt hover:bg-zinc-200/70 dark:hover:bg-zinc-700/70 text-nb transition-colors cursor-pointer"
            @click.stop="openPermModal(user)"
          >
            <NIcon :size="14"><ShieldCheckmarkOutline /></NIcon>
            准入授权
            <NIcon :size="13" class="ml-auto"><ChevronForwardOutline /></NIcon>
          </button>

          <button
            class="w-full flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg text-xs font-medium bg-surface-alt hover:bg-zinc-200/70 dark:hover:bg-zinc-700/70 text-nb-secondary hover:text-nb transition-colors cursor-pointer"
            @click.stop="openResetPassword(user)"
          >
            <NIcon :size="14"><KeyOutline /></NIcon>
            重置密码
            <NIcon :size="13" class="ml-auto"><ChevronForwardOutline /></NIcon>
          </button>
        </div>
      </div>
    </div>

    <!-- Empty State -->
    <div v-else-if="!loading" class="nb-card py-16 flex flex-col items-center">
      <div class="w-14 h-14 rounded-2xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
        <NIcon :size="28"><PeopleOutline /></NIcon>
      </div>
      <p class="text-sm font-medium text-nb mb-1">暂无用户</p>
      <p class="text-xs text-nb-muted">
        {{ hasActiveFilters ? '没有找到符合条件的用户，试试其他筛选条件' : '系统中还没有注册用户' }}
      </p>
    </div>

    <div v-if="total > query.size" class="flex justify-center">
      <NPagination
        :page="query.page"
        :page-count="Math.ceil(total / query.size)"
        @update:page="(p) => { query.page = p }"
      />
    </div>

    <!-- Student Booking Permission Modal -->
    <NModal v-model:show="showPermModal" :auto-focus="false" transform-origin="center" class="max-w-md">
      <div class="bg-surface border border-nb rounded-xl nb-shadow-lg overflow-hidden">
        <div class="px-6 py-4 border-b border-nb bg-surface-alt/50">
          <h3 class="font-semibold text-base text-nb">学生实验室预约准入设置</h3>
        </div>
        <div class="p-6 space-y-4">
          <div class="rounded-lg bg-surface-alt/60 p-3 text-xs text-nb-secondary">
            <p>学生：<strong class="text-nb">{{ permModel.realName }}</strong>（@{{ permModel.username }}）</p>
            <p class="mt-1">规则提示：系统要求大三、大四及硕士/博士研究生且授予预约许可后，学生方可提交实验室预约。</p>
          </div>

          <div class="space-y-3 text-sm">
            <div>
              <label class="block text-xs font-medium text-nb-secondary mb-1">所在年级 / 学历</label>
              <select v-model.number="permModel.grade" class="nb-input w-full bg-surface px-3 py-2 text-sm text-nb">
                <option :value="1">大一（暂不可预约）</option>
                <option :value="2">大二（暂不可预约）</option>
                <option :value="3">大三（允许预约）</option>
                <option :value="4">大四（允许预约）</option>
                <option :value="5">硕士研究生（允许预约）</option>
                <option :value="6">博士研究生（允许预约）</option>
              </select>
            </div>

            <div class="flex items-center justify-between rounded-lg border border-nb p-3">
              <div>
                <p class="text-sm font-medium text-nb">实验室预约许可</p>
                <p class="text-xs text-nb-muted">通过实验室安全培训考核后开启</p>
              </div>
              <button
                type="button"
                class="px-3 py-1 rounded-full text-xs font-medium cursor-pointer transition-colors"
                :class="permModel.bookingPermission ? 'bg-[#0D9488] text-white' : 'bg-surface-alt text-nb-secondary'"
                @click="permModel.bookingPermission = !permModel.bookingPermission"
              >
                {{ permModel.bookingPermission ? '已开启许可' : '未开启许可' }}
              </button>
            </div>
          </div>

          <div class="flex justify-end gap-2.5 pt-2">
            <button
              type="button"
              class="px-4 py-2 rounded-lg text-sm font-medium border border-nb bg-surface text-nb hover:bg-surface-alt cursor-pointer"
              @click="showPermModal = false"
            >
              取消
            </button>
            <button
              type="button"
              class="px-4 py-2 rounded-lg text-sm font-medium bg-[#0D9488] hover:bg-[#0F766E] text-white cursor-pointer disabled:opacity-50"
              :disabled="savingPerm"
              @click="handleSavePerm"
            >
              {{ savingPerm ? '保存中...' : '保存设置' }}
            </button>
          </div>
        </div>
      </div>
    </NModal>

    <!-- Reset Password Modal -->
    <NModal v-model:show="showResetPasswordModal" :auto-focus="false" transform-origin="center" class="max-w-md">
      <div class="bg-surface border border-nb rounded-xl nb-shadow-lg overflow-hidden">
        <div class="px-6 py-4 border-b border-nb bg-surface-alt/50">
          <h3 class="font-semibold text-base text-nb">重置用户密码</h3>
        </div>
        <div class="p-6 space-y-4">
          <div class="rounded-lg border border-nb bg-surface-alt/60 p-3 text-sm">
            <p><span class="text-nb-secondary">用户：</span><span class="font-medium text-nb">{{ resetPasswordModel.realName || '-' }}</span></p>
            <p class="mt-0.5"><span class="text-nb-secondary">账号：</span><span class="font-medium text-nb tabular-nums">{{ resetPasswordModel.username || '-' }}</span></p>
          </div>
          <NForm ref="resetPasswordFormRef" :model="resetPasswordModel" :rules="resetPasswordRules" label-placement="top">
            <div class="flex items-center justify-between gap-3 mb-3">
              <p class="text-xs text-nb-secondary">可手动设置密码，或一键生成临时密码。</p>
              <button
                type="button"
                class="bg-teal-50 hover:bg-teal-100 text-primary dark:bg-teal-500/15 rounded-lg px-3 py-1.5 font-medium text-xs transition-colors cursor-pointer"
                @click="handleGenerateTemporaryPassword"
              >
                生成临时密码
              </button>
            </div>
            <p
              v-if="isGeneratedTemporaryPassword()"
              class="mb-3 rounded-lg border border-teal-200 dark:border-teal-500/30 bg-teal-50/70 dark:bg-teal-500/10 px-3 py-2 text-xs text-nb"
            >
              当前输入为系统生成的临时密码，重置成功后会自动复制到剪贴板。
            </p>
            <NFormItem path="newPassword" label="新密码">
              <NInput v-model:value="resetPasswordModel.newPassword" type="password" show-password-on="click" placeholder="请输入至少 6 位的新密码" />
            </NFormItem>
            <NFormItem path="confirmPassword" label="确认新密码">
              <NInput v-model:value="resetPasswordModel.confirmPassword" type="password" show-password-on="click" placeholder="请再次输入新密码" />
            </NFormItem>
            <div class="flex gap-2.5 justify-end">
              <button
                type="button"
                class="bg-surface text-nb border border-nb rounded-lg px-4 py-2 font-medium text-sm hover:bg-surface-alt transition-colors cursor-pointer"
                @click="closeResetPasswordModal"
              >
                取消
              </button>
              <button
                type="button"
                class="bg-[#0D9488] hover:bg-[#0F766E] text-white rounded-lg px-4 py-2 font-medium text-sm transition-colors disabled:opacity-50 cursor-pointer"
                :disabled="resettingPassword"
                @click="handleResetPassword"
              >
                {{ resettingPassword ? '重置中...' : '确认重置' }}
              </button>
            </div>
          </NForm>
        </div>
      </div>
    </NModal>
  </div>
</template>
