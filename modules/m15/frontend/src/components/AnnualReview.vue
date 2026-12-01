<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api/request'
const list = ref([])
async function load() { const r = await get('/api/v1/intl/annual-reviews'); list.value = (r.data || []).filter((x) => x.review_conclusion === '待评审') }
async function decide(row, result) { await post(`/api/v1/intl/annual-reviews/${row.review_id}/approve`, { result }); ElMessage.success('已判定为' + result); load() }
onMounted(load)
</script>
<template>
  <el-table :data="list" stripe><el-table-column prop="review_id" label="年审编号" width="160" /><el-table-column prop="student_id" label="学号" width="130" /><el-table-column prop="academic_year" label="学年" width="110" /><el-table-column prop="scholarship_program" label="奖学金项目" /><el-table-column label="操作" width="170"><template #default="{ row }"><el-button size="small" type="success" @click="decide(row, '合格')">合格</el-button><el-button size="small" type="danger" @click="decide(row, '不合格')">不合格</el-button></template></el-table-column></el-table>
  <el-empty v-if="!list.length" description="暂无待评审的年度评审" />
</template>