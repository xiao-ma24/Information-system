<template>
  <div class="forbidden">
    <div class="forbidden-card">
      <div class="forbidden-code">403</div>
      <h1>没有访问该页面的权限</h1>
      <p class="forbidden-sub">
        {{ auth.user?.name }}（{{ auth.user?.roleName }}）当前不具备
        <b>{{ perm }}</b> 权限，无法打开 {{ from || '该页面' }}。
      </p>
      <p class="forbidden-tip">如需办理该业务，请联系本部门负责人或系统管理员申请授权，授权后重新登录生效。</p>
      <div class="forbidden-actions">
        <el-button type="primary" @click="$router.replace('/dashboard')">返回工作台</el-button>
        <el-button @click="switchAccount">切换账号</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authConfig } from '../api/http'
import { auth } from '../store/auth'

const route = useRoute()
const router = useRouter()
const perm = computed(() => route.query.perm || '相应')
const from = computed(() => route.query.from || '')

async function switchAccount() {
  try {
    await auth.logout()
    if (authConfig.campus) location.assign(authConfig.loginUrl)
    else router.replace('/login')
  } catch {
    ElMessage.error('退出失败，请重试')
  }
}
</script>
