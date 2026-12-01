<template>
  <div class="sso-page">
    <div class="sso-card">
      <div class="sso-brand">
        <span class="brand-mark">财</span>
        <span>财务管理系统</span>
      </div>

      <div v-if="loading" class="sso-loading">
        <div class="sso-spinner" />
        <h2>正在从学籍系统进入财务缴费</h2>
        <p>正在验证一次性跳转票据，请稍候…</p>
      </div>

      <el-result v-else-if="error" icon="error" title="跳转失败" :sub-title="error">
        <template #extra>
          <el-button type="primary" @click="$router.replace('/login')">前往登录</el-button>
        </template>
      </el-result>

      <el-result v-else icon="success" title="已进入财务系统" sub-title="正在打开未缴费账单…" />
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { auth } from '../store/auth'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const error = ref('')

onMounted(async () => {
  const ticket = route.query.ticket
  if (!ticket) {
    loading.value = false
    error.value = '缺少学籍系统跳转票据，请返回学籍系统重新点击缴费入口。'
    return
  }
  try {
    await auth.ssoLogin(String(ticket))
    const returnUrl = route.query.returnUrl
    if (returnUrl) sessionStorage.setItem('fs_return_url', String(returnUrl))
    loading.value = false
    setTimeout(() => router.replace({ path: '/bills', query: { from: 'xj' } }), 800)
  } catch (e) {
    loading.value = false
    error.value = e?.message || '票据无效或已过期，请从学籍系统重新进入。'
  }
})
</script>

<style scoped>
.sso-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(145deg, #0f2a49, #1f5f99);
}
.sso-card {
  width: 480px;
  max-width: calc(100vw - 32px);
  background: #fff;
  border-radius: 10px;
  padding: 32px 36px 38px;
  box-shadow: 0 24px 80px rgba(4, 20, 38, 0.28);
}
.sso-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--navy);
  font-size: 16px;
  letter-spacing: 1px;
  margin-bottom: 28px;
}
.sso-loading { text-align: center; padding: 18px 0 12px; }
.sso-loading h2 { font-size: 19px; color: var(--navy); margin: 18px 0 8px; }
.sso-loading p { color: var(--muted); font-size: 13px; margin: 0; }
.sso-spinner {
  width: 42px; height: 42px; margin: 0 auto; border-radius: 50%;
  border: 3px solid #e2edf8; border-top-color: var(--blue);
  animation: spin .9s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
