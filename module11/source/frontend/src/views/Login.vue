<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { store } from '../store'

const router = useRouter()
const account = ref('')
const password = ref('')
const loading = ref(false)

async function submit() {
  if (!account.value || !password.value) return ElMessage.warning('请输入账号和密码')
  loading.value = true
  try {
    await store.login(account.value, password.value)
    ElMessage.success('登录成功')
    router.push(store.user?.role === 'reader' ? '/catalog' : '/workbench')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <header class="login-header"><img src="/library-wordmark.png" alt="北京科技大学图书馆" /><span>图书馆管理信息系统</span></header>
    <div class="login-nav"></div>
    <div class="wrap"><div class="box">
      <h2>用户登录</h2>
      <p class="tip">请使用分配的账号登录</p>
      <el-input v-model="account" placeholder="账号" size="large" class="item" />
      <el-input v-model="password" type="password" placeholder="密码" size="large" class="item" show-password @keyup.enter="submit" />
      <el-button type="primary" size="large" class="item btn" :loading="loading" @click="submit">登 录</el-button>
    </div></div>
  </div>
</template>

<style scoped>
.login-page { min-height: 100vh; background: #f1f5f8; }
.login-header { height: 90px; max-width: 1232px; margin: auto; display: flex; align-items: center; gap: 22px; padding: 0 24px; background: #fff; }
.login-header img { width: 345px; max-width: 65%; }
.login-header span { border-left: 1px solid #ccd9e4; padding-left: 20px; color: #486072; font-size: 14px; }
.login-nav { height: 48px; background: #07569a; }
.wrap { min-height: calc(100vh - 138px); display: flex; align-items: center; justify-content: center; padding: 35px 16px; background: #366b96 url('/library-banner.jpg') center / cover no-repeat; }
.box { box-sizing: border-box; width: min(420px, 100%); background: #fff; padding: 32px; border-top: 4px solid #075da3; }
h2 { margin: 0 0 8px; padding-bottom: 14px; border-bottom: 1px solid #e2e8ed; font-size: 20px; color: #174f7c; }
.tip { margin: 0 0 20px; color: #909399; font-size: 13px; }
.item { margin-bottom: 14px; }
.btn { width: 100%; }
@media (max-width: 600px) { .login-header { height: 70px; padding: 0 16px; } .login-header img { max-width: 90%; } .login-header span { display: none; } .login-nav { height: 36px; } .wrap { min-height: calc(100vh - 106px); } }
</style>
