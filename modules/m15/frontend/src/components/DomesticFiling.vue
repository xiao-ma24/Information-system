<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api/request'
const filings = ref([]); const warnings = ref([])
const pendingWarnings = computed(() => warnings.value.filter((w) => w.warning_status === '01'))
const filedWarnings = computed(() => warnings.value.filter((w) => w.warning_status !== '01'))
async function load() { const [f, w] = await Promise.all([get('/api/v1/domestic/filings'), get('/api/v1/domestic/warnings')]); filings.value = f.data || []; warnings.value = w.data || [] }
async function fileWarning(row) { await post(`/api/v1/domestic/warnings/${row.warning_id}/file`, { note: '已备案' }); ElMessage.success('预警已备案'); load() }
onMounted(load)
</script>
<template>
  <el-alert title="国内访学登记备案由学生提交（基于学籍管理提供的临时学籍信息），此处展示备案记录与预警备案" type="info" :closable="false" style="margin-bottom:10px" />
  <div style="font-weight:600;margin-bottom:8px">备案记录</div>
  <el-table :data="filings" stripe><el-table-column prop="filing_id" label="备案编号" width="150" /><el-table-column prop="student_id" label="学号" width="130" /><el-table-column prop="host_school" label="访学院校" /><el-table-column prop="planned_return_date" label="计划返校" width="110" /></el-table>
  <div style="font-weight:600;margin:14px 0 8px">预警备案（逾期未返校）</div>
  <el-table :data="pendingWarnings" stripe><el-table-column prop="warning_id" label="预警编号" width="160" /><el-table-column prop="student_id" label="学号" width="130" /><el-table-column prop="overdue_days" label="逾期天数" width="90" /><el-table-column prop="warning_date" label="预警日期" width="110" /><el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" type="primary" @click="fileWarning(row)">备案</el-button></template></el-table-column></el-table>
  <el-empty v-if="!pendingWarnings.length" description="暂无待备案预警" />
  <div style="font-weight:600;margin:14px 0 8px">已备案预警</div>
  <el-table :data="filedWarnings" stripe><el-table-column prop="warning_id" label="预警编号" width="160" /><el-table-column prop="student_id" label="学号" width="130" /><el-table-column prop="handle_note" label="处理说明" /></el-table>
</template>