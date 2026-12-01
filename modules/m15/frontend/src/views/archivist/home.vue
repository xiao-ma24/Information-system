<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { currentUser } from '../../store/auth'
const router = useRouter()
const user = currentUser()
const stats = computed(() => [{ label: '待备案', num: 4 }, { label: '护照借出', num: 2 }, { label: '待归档', num: 5 }])
</script>
<template>
  <div>
    <el-card shadow="never" style="margin-bottom:16px"><div class="t">欢迎，{{ user?.account || '归档人员' }}</div><div class="s">备案、护照使用记录与归档（备案人员已并入）</div></el-card>
    <el-row :gutter="16"><el-col v-for="s in stats" :key="s.label" :span="8"><el-card shadow="never"><div class="n">{{ s.num }}</div><div class="l">{{ s.label }}</div></el-card></el-col></el-row>
    <el-card shadow="never" style="margin-top:16px"><template #header>快捷入口</template><div class="q"><el-button type="primary" @click="router.push('/archivist/filing')">备案管理</el-button><el-button @click="router.push('/archivist/passport')">护照使用记录</el-button><el-button @click="router.push('/archivist/archive')">归档管理</el-button></div></el-card>
  </div>
</template>
<style scoped>.t{font-size:20px;font-weight:600}.s{color:#909399;margin-top:6px}.n{font-size:28px;font-weight:700;color:#9c27b0}.l{color:#606266;margin-top:4px}.q{display:flex;gap:12px;flex-wrap:wrap}</style>