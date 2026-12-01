<script setup>
import ApproveList from '../../components/ApproveList.vue'
const cfg = { listUrl: '/api/v1/abroad/applications', approvePrefix: '/api/v1/abroad/applications', action: 'review', idKey: 'apply_id', applicantKey: 'student_id', statusKey: 'apply_status', materials: ['境外交流申请表.pdf', '语言证书.pdf', '意向选课清单.pdf', '承诺书.pdf', '成绩单.pdf'], type: '国际访学备案审核' }
</script>
<template>
  <el-card shadow="never">
    <template #header>学生国际访学 · 全部申请</template>
    <ApproveList v-bind="cfg" />
  </el-card>
</template>