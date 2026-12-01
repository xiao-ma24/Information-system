<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
  NButton,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NSelect,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import { FlashOutline, PersonOutline, StarOutline } from '@vicons/ionicons5'
import { RouterLink, useRouter } from 'vue-router'
import { register } from '@/api/modules/auth'
import { ROLE_STUDENT, ROLE_TEACHER } from '@/constants/roles'

const formRef = ref<FormInst | null>(null)
const loading = ref(false)
const router = useRouter()
const message = useMessage()

const model = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  realName: '',
  email: '',
  phone: '',
  role: null as typeof ROLE_TEACHER | typeof ROLE_STUDENT | null,
  department: '',
  studentId: '',
  grade: 3 as number | null,
})

const showStudentId = computed(() => model.role === ROLE_STUDENT)

const gradeOptions = [
  { label: '大一（本科一年级）', value: 1 },
  { label: '大二（本科二年级）', value: 2 },
  { label: '大三（本科三年级）', value: 3 },
  { label: '大四（本科四年级）', value: 4 },
  { label: '硕士研究生', value: 5 },
  { label: '博士研究生', value: 6 },
]

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名长度 3-20 个字符', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少 6 个字符', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    {
      validator: (_rule, value: string) =>
        value === model.password ? true : new Error('两次密码输入不一致'),
      trigger: 'blur',
    },
  ],
  realName: { required: true, message: '请输入真实姓名', trigger: 'blur' },
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' },
  ],
  phone: { required: true, message: '请输入手机号', trigger: 'blur' },
  role: { required: true, message: '请选择身份', trigger: 'change' },
  department: { required: true, message: '请输入所属院系', trigger: 'blur' },
}

const roleOptions = [
  { label: '学生', value: ROLE_STUDENT },
  { label: '教师', value: ROLE_TEACHER },
]

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await register({
      username: model.username,
      password: model.password,
      realName: model.realName,
      email: model.email,
      phone: model.phone,
      role: model.role!,
      department: model.department,
      studentId: showStudentId.value ? model.studentId : undefined,
      grade: showStudentId.value ? (model.grade ?? 1) : undefined,
    })
    message.success('注册成功，待管理员审核后可登录')
    router.push('/login')
  } catch (error) {
    message.error(error instanceof Error ? error.message : '注册失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="w-full max-w-5xl">
    <div class="bg-surface border border-nb rounded-2xl nb-shadow-lg overflow-hidden grid grid-cols-1 md:grid-cols-5">
      <div class="hidden md:flex md:col-span-2 flex-col justify-between bg-gradient-to-br from-[#0D9488] via-[#0F766E] to-[#115E59] p-10 text-white">
        <div>
          <div class="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-white/15 border border-white/20 mb-5">
            <span class="text-white text-lg font-bold">C</span>
          </div>
          <h2 class="text-2xl font-semibold tracking-tight">Join CampusLab</h2>
          <p class="text-teal-50/85 mt-2 text-sm leading-relaxed">提交师生账号申请，管理员审核激活后即可在线预约与报修</p>
        </div>

        <div class="space-y-4 mt-8">
          <div class="flex items-start gap-3">
            <div class="w-8 h-8 rounded-lg bg-white/15 flex items-center justify-center shrink-0 mt-0.5">
              <NIcon size="16" color="#fff"><PersonOutline /></NIcon>
            </div>
            <div>
              <p class="font-medium text-sm">多角色身份适配</p>
              <p class="text-teal-50/75 text-xs mt-0.5">支持学生与教师角色权限自动匹配</p>
            </div>
          </div>
          <div class="flex items-start gap-3">
            <div class="w-8 h-8 rounded-lg bg-white/15 flex items-center justify-center shrink-0 mt-0.5">
              <NIcon size="16" color="#fff"><FlashOutline /></NIcon>
            </div>
            <div>
              <p class="font-medium text-sm">快速审核开通</p>
              <p class="text-teal-50/75 text-xs mt-0.5">审核通过后自动同步所属院系档案</p>
            </div>
          </div>
          <div class="flex items-start gap-3">
            <div class="w-8 h-8 rounded-lg bg-white/15 flex items-center justify-center shrink-0 mt-0.5">
              <NIcon size="16" color="#fff"><StarOutline /></NIcon>
            </div>
            <div>
              <p class="font-medium text-sm">初始信用积分</p>
              <p class="text-teal-50/75 text-xs mt-0.5">激活即享 100 初始信用分</p>
            </div>
          </div>
        </div>
      </div>

      <div class="md:col-span-3 p-6 md:p-8">
        <div class="mb-5">
          <span class="inline-block text-xs font-semibold tracking-wider uppercase text-primary bg-teal-50 dark:bg-teal-500/15 px-2.5 py-0.5 rounded-full mb-2">
            Sign Up
          </span>
          <h1 class="text-2xl font-semibold text-nb tracking-tight">注册新账号</h1>
          <p class="text-sm text-nb-secondary mt-1">校园实验室设备预约与管理系统</p>
        </div>

        <NForm ref="formRef" :model="model" :rules="rules" label-placement="top">
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-4">
            <NFormItem path="username" label="用户名">
              <NInput v-model:value="model.username" placeholder="请输入用户名" />
            </NFormItem>
            <NFormItem path="realName" label="真实姓名">
              <NInput v-model:value="model.realName" placeholder="请输入真实姓名" />
            </NFormItem>
          </div>
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-4">
            <NFormItem path="password" label="密码">
              <NInput v-model:value="model.password" type="password" show-password-on="click" placeholder="请输入密码" />
            </NFormItem>
            <NFormItem path="confirmPassword" label="确认密码">
              <NInput v-model:value="model.confirmPassword" type="password" show-password-on="click" placeholder="请再次输入密码" />
            </NFormItem>
          </div>
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-4">
            <NFormItem path="email" label="邮箱">
              <NInput v-model:value="model.email" placeholder="请输入邮箱" />
            </NFormItem>
            <NFormItem path="phone" label="手机号">
              <NInput v-model:value="model.phone" placeholder="请输入手机号" />
            </NFormItem>
          </div>
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-4">
            <NFormItem path="role" label="身份">
              <NSelect v-model:value="model.role" :options="roleOptions" placeholder="请选择身份" />
            </NFormItem>
            <NFormItem path="department" label="所属院系">
              <NInput v-model:value="model.department" placeholder="请输入所属院系" />
            </NFormItem>
          </div>
          <div v-if="showStudentId" class="grid grid-cols-1 md:grid-cols-2 gap-x-4">
            <NFormItem path="studentId" label="学号">
              <NInput v-model:value="model.studentId" placeholder="请输入学号" />
            </NFormItem>
            <NFormItem path="grade" label="年级 / 学历">
              <NSelect v-model:value="model.grade" :options="gradeOptions" placeholder="请选择年级" />
            </NFormItem>
          </div>
          <NButton type="primary" block size="large" :loading="loading" @click="handleSubmit">
            注册
          </NButton>
        </NForm>

        <p class="text-center text-sm text-nb-secondary mt-5">
          已有账号？
          <RouterLink to="/login" class="font-medium text-primary hover:underline">去登录</RouterLink>
        </p>
      </div>
    </div>
  </div>
</template>
