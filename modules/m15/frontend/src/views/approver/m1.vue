<script setup>
import ApproveList from '../../components/ApproveList.vue'
const cfg = { listUrl: '/api/v1/exchange/applications', approvePrefix: '/api/v1/exchange/applications', action: 'approve', idKey: 'apply_id', applicantKey: 'student_name', statusKey: 'apply_status', materials: ['原学校老师推荐信.pdf', '导师接收信.pdf'], type: '国内交流生申请审核' }
</script>
<template>
  <el-card shadow="never">
    <template #header>国内交流生（来校） · 全部申请</template>
    <ApproveList v-bind="cfg" />
  </el-card>
</template>