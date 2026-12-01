<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { currentUser } from '../../store/auth'
import { studentApplications } from '../../mock/data'

const router = useRouter()
const user = currentUser()
const isIntl = computed(() => user?.type === 'intl')

const stats = computed(() => [
  { label: '我的访学申请', num: studentApplications.length },
  { label: '待审核', num: studentApplications.filter((a) => a.status === '待审核').length },
  { label: '已通过', num: studentApplications.filter((a) => a.status === '已通过').length },
])
</script>

<template>
  <div>
    <el-alert
      v-if="isIntl"
      type="info"
      :closable="false"
      title="留学生身份"
      description="您为来华留学生（学号 I 开头），本系统仅开放「HSK 成绩提交」功能，其余访学功能不可用。"
      show-icon
      style="margin-bottom: 16px"
    />
    <el-card shadow="never" style="margin-bottom: 16px">
      <div class="welcome">
        <div class="welcome-title">欢迎，{{ user?.account || '同学' }}</div>
        <div class="welcome-sub">{{ isIntl ? '来华留学生 · 请提交 HSK 成绩' : '国际访学 / 国内访学 申请与进度查询' }}</div>
      </div>
    </el-card>

    <template v-if="!isIntl">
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
          <el-button @click="router.push('/student/abroad/projects')">访学项目公告</el-button>
          <el-button type="primary" @click="router.push('/student/abroad/apply')">我的访学申请</el-button>
          <el-button @click="router.push('/student/domestic/filing')">国内访学登记</el-button>
        </div>
      </el-card>
    </template>
    <el-card v-else shadow="never">
      <template #header>快捷入口</template>
      <el-button type="primary" @click="router.push('/student/hsk')">HSK 成绩提交</el-button>
    </el-card>
  </div>
</template>

<style scoped>
.welcome-title { font-size: 20px; font-weight: 600; }
.welcome-sub { color: #909399; margin-top: 6px; }
.stat-num { font-size: 28px; font-weight: 700; color: #409eff; }
.stat-label { color: #606266; margin-top: 4px; }
.quick-grid { display: flex; gap: 12px; flex-wrap: wrap; }
</style>