<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { currentUser } from '../../store/auth'
const router = useRouter()
const user = currentUser()
const stats = computed(() => [{ label: '交流生名额', num: 12 }, { label: '录取名单', num: 45 }, { label: '发布项目', num: 5 }])
</script>
<template>
  <div>
    <el-card shadow="never" style="margin-bottom:16px"><div class="t">欢迎，{{ user?.account || '教务处' }}</div><div class="s">名额、项目与录取名单发布</div></el-card>
    <el-row :gutter="16"><el-col v-for="s in stats" :key="s.label" :span="8"><el-card shadow="never"><div class="n">{{ s.num }}</div><div class="l">{{ s.label }}</div></el-card></el-col></el-row>
    <el-card shadow="never" style="margin-top:16px"><template #header>快捷入口</template><div class="q">
      <el-button type="primary" @click="router.push('/jiaowu/exchange/quota')">交流生名额</el-button>
      <el-button @click="router.push('/jiaowu/intl/admission')">留学生录取/JW</el-button>
      <el-button @click="router.push('/jiaowu/csc')">CSC 项目</el-button>
      <el-button @click="router.push('/jiaowu/abroad/projects')">访学项目公告</el-button>
    </div></el-card>
  </div>
</template>
<style scoped>.t{font-size:20px;font-weight:600}.s{color:#909399;margin-top:6px}.n{font-size:28px;font-weight:700;color:#e6a23c}.l{color:#606266;margin-top:4px}.q{display:flex;gap:12px;flex-wrap:wrap}</style>