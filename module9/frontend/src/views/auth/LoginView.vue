<script setup lang="ts">
import { reactive, ref } from 'vue'
import {
  NButton,
  NCheckbox,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import { CalendarOutline, PulseOutline, ShieldCheckmarkOutline } from '@vicons/ionicons5'
import { RouterLink, useRouter } from 'vue-router'
import { useAuth } from '@/composables/useAuth'
import { BusinessError } from '@/utils/error-codes'

const formRef = ref<FormInst | null>(null)
const loading = ref(false)
const { login } = useAuth()
const router = useRouter()
const message = useMessage()

const model = reactive({
  username: '',
  password: '',
  remember: false,
})

const demoAccounts = [
  { label: '实验室管理员 · 莫静霁', username: 'E202100137' },
  { label: '教师 · 岳嘉澄', username: 'E202600168' },
  { label: '大一 · 许安然', username: 'U202641903' },
  { label: '大三 · 罗嘉宁', username: 'U202441925' },
]

function fillDemo(username: string) {
  model.username = username
  model.password = '123456'
}

const rules: FormRules = {
  username: { required: true, message: '请输入用户名', trigger: 'blur' },
  password: { required: true, message: '请输入密码', trigger: 'blur' },
}

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await login({ username: model.username, password: model.password })
  } catch (error) {
    if (error instanceof BusinessError && error.code === 1005) {
      router.push('/pending-approval')
      return
    }
    message.error(error instanceof Error ? error.message : '登录失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="w-full max-w-4xl">
    <div class="bg-surface border border-nb rounded-2xl nb-shadow-lg overflow-hidden grid grid-cols-1 md:grid-cols-2">
      <!-- Left panel: brand/features -->
      <div class="hidden md:flex flex-col justify-between bg-gradient-to-br from-[#0D9488] via-[#0F766E] to-[#115E59] p-10 text-white">
        <div>
          <div class="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-white/15 backdrop-blur-xs border border-white/20 mb-5">
            <span class="text-white text-lg font-bold">C</span>
          </div>
          <h2 class="text-2xl font-semibold tracking-tight">校园实验室管理平台</h2>
          <p class="text-teal-50/85 mt-2 text-sm leading-relaxed">
            集场地开放预约、实验教学排课、校外合作租借与日常设备运维于一体的综合信息系统
          </p>
        </div>

        <div class="space-y-4 mt-8">
          <div class="flex items-start gap-3">
            <div class="w-8 h-8 rounded-lg bg-white/15 flex items-center justify-center shrink-0 mt-0.5">
              <NIcon size="16" color="#fff"><CalendarOutline /></NIcon>
            </div>
            <div>
              <p class="font-medium text-sm">多源预约与排课协同</p>
              <p class="text-teal-50/75 text-xs mt-0.5">自动冲突校验，支持 1-16 周批量排课与改期</p>
            </div>
          </div>
          <div class="flex items-start gap-3">
            <div class="w-8 h-8 rounded-lg bg-white/15 flex items-center justify-center shrink-0 mt-0.5">
              <NIcon size="16" color="#fff"><ShieldCheckmarkOutline /></NIcon>
            </div>
            <div>
              <p class="font-medium text-sm">分级准入与信用治理</p>
              <p class="text-teal-50/75 text-xs mt-0.5">按角色、年级、预约许可与信用积分精细管控</p>
            </div>
          </div>
          <div class="flex items-start gap-3">
            <div class="w-8 h-8 rounded-lg bg-white/15 flex items-center justify-center shrink-0 mt-0.5">
              <NIcon size="16" color="#fff"><PulseOutline /></NIcon>
            </div>
            <div>
              <p class="font-medium text-sm">全生命周期设备运维</p>
              <p class="text-teal-50/75 text-xs mt-0.5">故障报修闭环、耗材预警与校外租借交接核销</p>
            </div>
          </div>
        </div>
      </div>

      <!-- Right panel: login form -->
      <div class="p-7 md:p-9 flex flex-col justify-center">
        <div class="mb-6">
          <span class="inline-block text-xs font-semibold tracking-wider uppercase text-primary bg-teal-50 dark:bg-teal-500/15 px-2.5 py-0.5 rounded-full mb-2">
            Login
          </span>
          <h1 class="text-2xl font-semibold text-nb tracking-tight">账号登录</h1>
          <p class="text-sm text-nb-secondary mt-1">欢迎使用校园实验室设备预约与管理系统</p>
        </div>

        <NForm ref="formRef" :model="model" :rules="rules" label-placement="top" size="large">
          <NFormItem path="username" label="用户名">
            <NInput v-model:value="model.username" placeholder="请输入用户名" @keydown.enter="handleSubmit" />
          </NFormItem>
          <NFormItem path="password" label="密码">
            <NInput
              v-model:value="model.password"
              type="password"
              show-password-on="click"
              placeholder="请输入密码"
              @keydown.enter="handleSubmit"
            />
          </NFormItem>
          <div class="flex items-center justify-between mb-5 -mt-1">
            <NCheckbox v-model:checked="model.remember">记住我</NCheckbox>
          </div>
          <NButton type="primary" block :loading="loading" @click="handleSubmit">
            登录
          </NButton>
        </NForm>

        <!-- Quick Demo Account Selector -->
        <div class="mt-5 pt-4 border-t border-nb">
          <p class="text-xs text-nb-muted mb-2">演示账号快捷填充（统一密码 <code class="text-nb-secondary">admin123</code>）：</p>
          <div class="flex flex-wrap gap-1.5">
            <button
              v-for="acc in demoAccounts"
              :key="acc.username"
              type="button"
              class="px-2.5 py-1 text-xs rounded-md border border-nb bg-surface-alt/70 hover:border-teal-500 hover:text-primary transition-colors cursor-pointer"
              @click="fillDemo(acc.username)"
            >
              {{ acc.label }} ({{ acc.username }})
            </button>
          </div>
        </div>

        <p class="text-center text-sm text-nb-secondary mt-5">
          还没有账号？
          <RouterLink to="/register" class="font-medium text-primary hover:underline">立即注册</RouterLink>
        </p>
      </div>
    </div>
  </div>
</template>
