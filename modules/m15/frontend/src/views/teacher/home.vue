<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { currentUser } from '../../store/auth'
import { teacherApplications } from '../../mock/data'

const router = useRouter()
const user = currentUser()
const stats = computed(() => [
  { label: '我的出访申请', num: teacherApplications.length },
  { label: '待审核', num: teacherApplications.filter((a) => a.status === '待审核').length },
  { label: '已立项', num: teacherApplications.filter((a) => a.status === '已立项').length },
])
</script>

<template>
  <div>
    <el-card shadow="never" style="margin-bottom: 16px">
      <div class="welcome-title">欢迎，{{ user?.account || '老师' }}</div>
      <div class="welcome-sub">因公外派出国（境）申请、总结与经费核销</div>
    </el-card>
    <el-row :gutter="16">
      <el-col v-for="s in stats" :key="s.label" :span="8">
        <el-card shadow="never">
          <div class="stat-num">{{ s.num }}</div>
          <div class="stat-label">{{ s.label }}</div>
        </el-card>
      </el-col>
    </el-row>
    <el-card shadow="never" style="margin-top: 16px">
      <template #header>快捷入口</template>
      <div class="quick-grid">
        <el-button type="primary" @click="router.push('/teacher/apply')">出访申请</el-button>
        <el-button @click="router.push('/teacher/applications')">我的申请进度</el-button>
        <el-button @click="router.push('/teacher/expense')">经费核销申请</el-button>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.welcome-title { font-size: 20px; font-weight: 600; }
.welcome-sub { color: #909399; margin-top: 6px; }
.stat-num { font-size: 28px; font-weight: 700; color: #67c23a; }
.stat-label { color: #606266; margin-top: 4px; }
.quick-grid { display: flex; gap: 12px; flex-wrap: wrap; }
</style>