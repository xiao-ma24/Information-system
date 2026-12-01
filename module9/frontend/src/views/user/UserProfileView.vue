<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  NForm,
  NFormItem,
  NInput,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import { changePassword, getUserStats, updateProfile, uploadAvatar, type UserStats } from '@/api/modules/user'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()
const message = useMessage()
const profileRef = ref<FormInst | null>(null)
const passwordRef = ref<FormInst | null>(null)
const savingProfile = ref(false)
const savingPassword = ref(false)
const avatarUploading = ref(false)
const avatarInputRef = ref<HTMLInputElement | null>(null)

const stats = ref<UserStats | null>(null)
const statsLoading = ref(true)

onMounted(async () => {
  try {
    const { data } = await getUserStats()
    stats.value = data.data
  } catch {
    // fallback dashes
  } finally {
    statsLoading.value = false
  }
})

const successRate = computed(() => {
  if (!stats.value || stats.value.totalReservations === 0) return 0
  return Math.round(
    ((stats.value.completedReservations + stats.value.approvedReservations) /
      stats.value.totalReservations) *
      100,
  )
})

const gradeLabel = computed(() => {
  const map: Record<number, string> = {
    1: '大一',
    2: '大二',
    3: '大三',
    4: '大四',
    5: '硕士研究生',
    6: '博士研究生',
  }
  const g = authStore.user?.grade
  return g && map[g] ? map[g] : '未设置'
})

const studentBookingEligible = computed(() => {
  if (authStore.user?.role !== 'student') return true
  return (authStore.user?.grade ?? 0) >= 3 && authStore.user?.bookingPermission !== false
})

const creditLevel = computed(() => {
  const score = authStore.user?.creditScore ?? 0
  if (score >= 90) return { label: '优秀', color: '#10B981' }
  if (score >= 70) return { label: '良好', color: '#0D9488' }
  if (score >= 50) return { label: '一般', color: '#F59E0B' }
  return { label: '较低', color: '#F43F5E' }
})

const profileModel = reactive({
  realName: authStore.user?.realName ?? '',
  email: authStore.user?.email ?? '',
  phone: authStore.user?.phone ?? '',
})

const passwordModel = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const profileRules: FormRules = {
  realName: { required: true, message: '请输入姓名', trigger: 'blur' },
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入有效邮箱', trigger: 'blur' },
  ],
  phone: { required: true, message: '请输入手机号', trigger: 'blur' },
}

const passwordRules: FormRules = {
  oldPassword: { required: true, message: '请输入当前密码', trigger: 'blur' },
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码至少 6 个字符', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    {
      validator: (_rule, value: string) =>
        value === passwordModel.newPassword ? true : new Error('两次密码不一致'),
      trigger: 'blur',
    },
  ],
}

async function handleSaveProfile() {
  try {
    await profileRef.value?.validate()
  } catch {
    return
  }
  savingProfile.value = true
  try {
    const { data } = await updateProfile(profileModel)
    authStore.setUser(data.data)
    message.success('个人信息已更新')
  } catch (error) {
    message.error(error instanceof Error ? error.message : '更新失败')
  } finally {
    savingProfile.value = false
  }
}

async function handleChangePassword() {
  try {
    await passwordRef.value?.validate()
  } catch {
    return
  }
  savingPassword.value = true
  try {
    await changePassword({ oldPassword: passwordModel.oldPassword, newPassword: passwordModel.newPassword })
    message.success('密码已修改')
    passwordModel.oldPassword = ''
    passwordModel.newPassword = ''
    passwordModel.confirmPassword = ''
  } catch (error) {
    message.error(error instanceof Error ? error.message : '修改失败')
  } finally {
    savingPassword.value = false
  }
}

async function handleAvatarSelect(e: Event) {
  const file = (e.target as HTMLInputElement).files?.[0]
  if (!file) return
  avatarUploading.value = true
  try {
    const { data } = await uploadAvatar(file)
    if (authStore.user) {
      authStore.setUser({ ...authStore.user, avatar: data.data.url })
    }
    message.success('头像已更新')
  } catch (error) {
    message.error(error instanceof Error ? error.message : '上传失败')
  } finally {
    avatarUploading.value = false
    if (avatarInputRef.value) avatarInputRef.value.value = ''
  }
}
</script>

<template>
  <div class="space-y-6">
    <h1 class="text-2xl font-semibold tracking-tight text-nb">个人中心</h1>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <div class="flex flex-col gap-6">
        <div class="nb-card p-6">
          <div class="flex items-center gap-4 mb-6">
            <div
              class="relative w-16 h-16 rounded-full cursor-pointer group overflow-hidden ring-2 ring-teal-500/20 focus:outline-none focus:ring-2 focus:ring-teal-500"
              :class="avatarUploading ? 'opacity-50 pointer-events-none' : ''"
              tabindex="0"
              role="button"
              aria-label="上传或更换头像"
              @click="avatarInputRef?.click()"
              @keydown.enter="avatarInputRef?.click()"
              @keydown.space.prevent="avatarInputRef?.click()"
            >
              <img v-if="authStore.user?.avatar" :src="authStore.user.avatar" class="w-full h-full object-cover" />
              <div v-else class="w-full h-full bg-[#0D9488] flex items-center justify-center">
                <span class="text-2xl font-semibold text-white">{{ authStore.user?.realName?.charAt(0) ?? 'U' }}</span>
              </div>
              <div class="absolute inset-0 bg-black/50 flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity">
                <span class="text-xs font-medium text-white">更换</span>
              </div>
            </div>
            <input
              ref="avatarInputRef"
              type="file"
              accept="image/jpeg,image/png,image/gif,image/webp"
              class="hidden"
              @change="handleAvatarSelect"
            />
            <div>
              <h2 class="text-lg font-semibold text-nb">{{ authStore.user?.realName }}</h2>
              <div class="flex items-center gap-2 mt-1">
                <span class="px-2.5 py-0.5 bg-teal-50 text-primary dark:bg-teal-500/15 rounded-full text-xs font-medium capitalize">
                  {{ authStore.user?.role }}
                </span>
                <span class="text-sm text-nb-secondary">{{ authStore.user?.department }}</span>
              </div>
            </div>
          </div>

          <div class="rounded-xl border border-nb divide-y divide-nb text-sm overflow-hidden">
            <div class="flex">
              <div class="w-28 bg-surface-alt/60 px-4 py-3 text-nb-secondary font-medium">用户名</div>
              <div class="flex-1 px-4 py-3 text-nb tabular-nums">{{ authStore.user?.username }}</div>
            </div>
            <div class="flex">
              <div class="w-28 bg-surface-alt/60 px-4 py-3 text-nb-secondary font-medium">邮箱</div>
              <div class="flex-1 px-4 py-3 text-nb">{{ authStore.user?.email }}</div>
            </div>
            <div class="flex">
              <div class="w-28 bg-surface-alt/60 px-4 py-3 text-nb-secondary font-medium">手机号</div>
              <div class="flex-1 px-4 py-3 text-nb tabular-nums">{{ authStore.user?.phone }}</div>
            </div>
            <div v-if="authStore.user?.role === 'student'" class="flex">
              <div class="w-28 bg-surface-alt/60 px-4 py-3 text-nb-secondary font-medium">年级与资格</div>
              <div class="flex-1 px-4 py-3 text-nb flex items-center gap-2 flex-wrap">
                <span>{{ gradeLabel }}</span>
                <span
                  class="px-2 py-0.5 rounded-full text-xs font-medium"
                  :class="studentBookingEligible
                    ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300'
                    : 'bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300'"
                >
                  {{ studentBookingEligible ? '可预约实验室' : '大一/大二暂不可预约' }}
                </span>
              </div>
            </div>
            <div class="flex">
              <div class="w-28 bg-surface-alt/60 px-4 py-3 text-nb-secondary font-medium">信用积分</div>
              <div class="flex-1 px-4 py-3 font-semibold text-xl text-primary tabular-nums">{{ authStore.user?.creditScore }}</div>
            </div>
          </div>
        </div>

        <!-- Stats Card -->
        <div class="nb-card flex-1 flex flex-col overflow-hidden">
          <div class="px-6 py-4 border-b border-nb bg-surface-alt/50">
            <h3 class="font-semibold text-sm text-nb">我的预约统计</h3>
          </div>
          <div v-if="statsLoading" class="p-6 flex-1 flex items-center justify-center text-sm text-nb-muted">
            加载中...
          </div>
          <div v-else class="p-5 flex-1 flex flex-col justify-between space-y-4">
            <div class="grid grid-cols-2 gap-3">
              <div class="rounded-xl bg-surface-alt/60 p-3 text-center">
                <div class="text-xl font-semibold text-nb tabular-nums">{{ stats?.totalReservations ?? '-' }}</div>
                <div class="text-xs text-nb-muted mt-0.5">总预约</div>
              </div>
              <div class="rounded-xl bg-surface-alt/60 p-3 text-center">
                <div class="text-xl font-semibold text-emerald-600 tabular-nums">{{ stats?.completedReservations ?? '-' }}</div>
                <div class="text-xs text-nb-muted mt-0.5">已完成</div>
              </div>
              <div class="rounded-xl bg-surface-alt/60 p-3 text-center">
                <div class="text-xl font-semibold text-amber-600 tabular-nums">{{ stats?.pendingReservations ?? '-' }}</div>
                <div class="text-xs text-nb-muted mt-0.5">待审核</div>
              </div>
              <div class="rounded-xl bg-surface-alt/60 p-3 text-center">
                <div class="text-xl font-semibold text-rose-600 tabular-nums">{{ stats?.rejectedReservations ?? '-' }}</div>
                <div class="text-xs text-nb-muted mt-0.5">已拒绝</div>
              </div>
            </div>

            <div class="rounded-xl border border-nb p-3.5">
              <div class="flex items-center justify-between mb-2">
                <span class="text-xs font-medium text-nb-secondary">信用评级</span>
                <span
                  class="px-2 py-0.5 rounded-full text-xs font-medium text-white"
                  :style="{ backgroundColor: creditLevel.color }"
                >
                  {{ creditLevel.label }}
                </span>
              </div>
              <div class="w-full h-2 rounded-full bg-surface-alt overflow-hidden">
                <div
                  class="h-full rounded-full transition-all duration-500"
                  :style="{
                    width: Math.min(authStore.user?.creditScore ?? 0, 100) + '%',
                    backgroundColor: creditLevel.color,
                  }"
                />
              </div>
              <div class="flex justify-between mt-1 text-xs text-nb-muted tabular-nums">
                <span>0</span>
                <span class="font-semibold text-nb">{{ authStore.user?.creditScore ?? 0 }}</span>
                <span>100</span>
              </div>
            </div>

            <div class="rounded-xl border border-nb divide-y divide-nb text-xs overflow-hidden">
              <div class="flex">
                <div class="w-24 bg-surface-alt/60 px-3 py-2.5 text-nb-secondary font-medium">通过率</div>
                <div class="flex-1 px-3 py-2.5 font-semibold text-nb tabular-nums">{{ successRate }}%</div>
              </div>
              <div class="flex">
                <div class="w-24 bg-surface-alt/60 px-3 py-2.5 text-nb-secondary font-medium">已通过</div>
                <div class="flex-1 px-3 py-2.5 font-semibold text-nb tabular-nums">{{ stats?.approvedReservations ?? '-' }}</div>
              </div>
              <div class="flex">
                <div class="w-24 bg-surface-alt/60 px-3 py-2.5 text-nb-secondary font-medium">注册天数</div>
                <div class="flex-1 px-3 py-2.5 font-semibold text-nb tabular-nums">{{ stats?.registeredDays ?? '-' }} 天</div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="space-y-6">
        <div class="nb-card overflow-hidden">
          <div class="px-6 py-4 border-b border-nb bg-surface-alt/50">
            <h3 class="font-semibold text-sm text-nb">编辑基本信息</h3>
          </div>
          <div class="p-6">
            <NForm ref="profileRef" :model="profileModel" :rules="profileRules" label-placement="top">
              <NFormItem path="realName" label="姓名">
                <NInput v-model:value="profileModel.realName" />
              </NFormItem>
              <NFormItem path="email" label="邮箱">
                <NInput v-model:value="profileModel.email" />
              </NFormItem>
              <NFormItem path="phone" label="手机号">
                <NInput v-model:value="profileModel.phone" />
              </NFormItem>
              <button
                type="button"
                class="w-full bg-[#0D9488] hover:bg-[#0F766E] text-white rounded-lg px-5 py-2.5 text-sm font-medium transition-colors disabled:opacity-50 cursor-pointer"
                :disabled="savingProfile"
                @click="handleSaveProfile"
              >
                {{ savingProfile ? '保存中...' : '保存' }}
              </button>
            </NForm>
          </div>
        </div>

        <div class="nb-card overflow-hidden">
          <div class="px-6 py-4 border-b border-nb bg-surface-alt/50">
            <h3 class="font-semibold text-sm text-nb">修改密码</h3>
          </div>
          <div class="p-6">
            <NForm ref="passwordRef" :model="passwordModel" :rules="passwordRules" label-placement="top">
              <NFormItem path="oldPassword" label="当前密码">
                <NInput v-model:value="passwordModel.oldPassword" type="password" show-password-on="click" />
              </NFormItem>
              <NFormItem path="newPassword" label="新密码">
                <NInput v-model:value="passwordModel.newPassword" type="password" show-password-on="click" />
              </NFormItem>
              <NFormItem path="confirmPassword" label="确认新密码">
                <NInput v-model:value="passwordModel.confirmPassword" type="password" show-password-on="click" />
              </NFormItem>
              <button
                type="button"
                class="w-full bg-surface-alt hover:bg-zinc-200/70 dark:hover:bg-zinc-700/70 text-nb border border-nb rounded-lg px-5 py-2.5 text-sm font-medium transition-colors disabled:opacity-50 cursor-pointer"
                :disabled="savingPassword"
                @click="handleChangePassword"
              >
                {{ savingPassword ? '修改中...' : '修改密码' }}
              </button>
            </NForm>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
