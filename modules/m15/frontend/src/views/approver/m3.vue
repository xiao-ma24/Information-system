<script setup>
import ApproveList from '../../components/ApproveList.vue'
import AnnualReview from '../../components/AnnualReview.vue'
const appCfg = { listUrl: '/api/v1/intl/applications', approvePrefix: '/api/v1/intl/applications', action: 'approve', idKey: 'apply_id', applicantKey: 'name_cn', statusKey: 'apply_status', materials: ['最高学历证明.pdf', '无犯罪记录证明.pdf', '护照首页.pdf', '成绩单.pdf'], type: '来华留学生申请审核' }
const hskCfg = { listUrl: '/api/v1/intl/hsk', approvePrefix: '/api/v1/intl/hsk', action: 'approve', idKey: 'hsk_id', applicantKey: 'student_id', statusKey: 'verify_result', materials: ['HSK成绩单.pdf', 'HSK证书.pdf'], type: 'HSK 成绩审核' }
</script>
<template>
  <el-card shadow="never">
    <template #header>来华留学生</template>
    <el-tabs type="border-card">
      <el-tab-pane label="申请审核"><ApproveList v-bind="appCfg" /></el-tab-pane>
      <el-tab-pane label="年度评审"><AnnualReview /></el-tab-pane>
      <el-tab-pane label="HSK 审核"><ApproveList v-bind="hskCfg" /></el-tab-pane>
    </el-tabs>
  </el-card>
</template>