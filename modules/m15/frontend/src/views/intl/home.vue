<script setup>
import { useRouter } from 'vue-router'
import { currentUser } from '../../store/auth'
const router = useRouter()
const user = currentUser()
</script>
<template>
  <div>
    <el-card shadow="never" style="margin-bottom:16px"><div class="t">欢迎，{{ user?.account || '留学生管理人员' }}</div><div class="s">留学生护照管理</div></el-card>
    <el-card shadow="never"><template #header>快捷入口</template><el-button type="primary" @click="router.push('/intl/passport')">留学生护照管理</el-button></el-card>
  </div>
</template>
<style scoped>.t{font-size:20px;font-weight:600}.s{color:#909399;margin-top:6px}</style>