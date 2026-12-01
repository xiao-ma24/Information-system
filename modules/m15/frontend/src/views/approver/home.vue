<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { currentUser } from '../../store/auth'
import { approvals } from '../../mock/data'
const router = useRouter()
const user = currentUser()
const bizs = [
  { key: 'm1', name: '国内交流生（来校）', icon: 'School' },
  { key: 'm3', name: '来华留学生', icon: 'School' },
  { key: 'm4', name: '学生国际访学', icon: 'Promotion' },
]
const count = (k) => approvals.filter((a) => a.biz === k).length
const total = computed(() => approvals.length)
</script>
<template>
  <div>
    <el-card shadow="never" style="margin-bottom:16px"><div class="t">欢迎，{{ user?.account || '审批人员' }}</div><div class="s">按业务审核：共 {{ total }} 项待办</div></el-card>
    <el-row :gutter="16">
      <el-col v-for="b in bizs" :key="b.key" :span="8" style="margin-bottom:16px">
        <el-card shadow="hover" class="biz-card" @click="router.push('/approver/' + b.key)">
          <div class="biz-row"><el-icon :size="22"><component :is="b.icon" /></el-icon><span class="biz-name">{{ b.name }}</span></div>
          <div class="biz-count">待办 {{ count(b.key) }} 项</div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>
<style scoped>.t{font-size:20px;font-weight:600}.s{color:#909399;margin-top:6px}.biz-card{cursor:pointer}.biz-row{display:flex;align-items:center;gap:10px}.biz-name{font-size:16px;font-weight:600}.biz-count{color:#f56c6c;margin-top:8px;font-size:13px}</style>