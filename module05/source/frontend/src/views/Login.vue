<template>
  <div class="login-page">
    <div class="login-brand">
      <div class="login-brand-inner">
        <div class="login-logo">财务管理</div>
        <h1>高校财务管理系统</h1>
        <p>预算账号 · 工资核算 · 报销与奖助 · 收费与收入 · 记账与报表</p>
        <ul>
          <li>统一身份登录，按岗位授予查询、制单、审核、发放权限</li>
          <li>学生与教职工可查询本人缴费、报销、工资条并在线办理</li>
          <li>财务审核岗按校验清单判定，全流程留痕可追溯</li>
        </ul>
      </div>
    </div>

    <div class="login-form-wrap">
      <div class="login-form">
        <h2>账号登录</h2>
        <p class="login-sub">使用校内统一身份账号进入系统</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="submit">
          <el-form-item label="账号" prop="username">
            <el-input v-model="form.username" size="large" placeholder="学号 / 工号 / 管理员账号" autocomplete="username" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" size="large" show-password autocomplete="current-password" />
          </el-form-item>
          <div class="login-row">
            <el-checkbox v-model="form.remember">记住账号</el-checkbox>
            <el-link type="primary" :underline="false" @click="forgot">忘记密码</el-link>
          </div>
          <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="submit">
            登录
          </el-button>
        </el-form>
        <el-alert
          v-if="isMock"
          type="info"
          :closable="false"
          show-icon
          class="login-tip"
          title="当前为模拟数据环境（VITE_USE_MOCK=true），接数据库后置为 false 即可"
          description="测试账号：stu001 / t001 / d001 / f001 / admin，密码均为 123456"
        />
        <p class="login-foot">登录即表示同意校内信息系统使用规范</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { auth } from '../store/auth'

const router = useRouter()
const route = useRoute()
const formRef = ref(null)
const loading = computed(() => auth.state.loading)
const isMock = String(import.meta.env.VITE_USE_MOCK ?? 'true') === 'true'

const form = reactive({
  username: localStorage.getItem('fs_last_user') || '',
  password: '',
  remember: true
})

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  try {
    const user = await auth.login(form.username.trim(), form.password)
    if (form.remember) localStorage.setItem('fs_last_user', form.username.trim())
    else localStorage.removeItem('fs_last_user')
    ElMessage.success(`欢迎回来，${user.name}（${user.roleName}）`)
    router.replace(route.query.redirect || '/dashboard')
  } catch (e) {
    ElMessage.error(e.message || '登录失败')
  }
}

function forgot() {
  ElMessage.info('请联系信息中心重置密码，或使用统一身份平台的找回入口')
}
</script>
