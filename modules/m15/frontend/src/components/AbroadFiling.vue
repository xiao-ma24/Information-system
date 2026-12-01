<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api/request'
const deps = ref([]); const filings = ref([]); const warnings = ref([])
const pendingFiling = computed(() => { const filed = new Set(filings.value.map((f) => f.report_id)); return deps.value.filter((d) => d.return_status === '03' && !filed.has(d.departure_id)) })
const pendingWarnings = computed(() => warnings.value.filter((w) => w.warning_status === '01'))
const filedWarnings = computed(() => warnings.value.filter((w) => w.warning_status !== '01'))
async function load() { const [d, f, w] = await Promise.all([get('/api/v1/abroad/departures'), get('/api/v1/abroad/return-filings'), get('/api/v1/abroad/warnings')]); deps.value = d.data || []; filings.value = f.data || []; warnings.value = w.data || [] }
async function doFiling(row) { await post('/api/v1/abroad/return-filings', { departureId: row.departure_id }); ElMessage.success('已返校备案'); load() }
async function doWarningFiling(row) { await post(`/api/v1/abroad/warnings/${row.warning_id}/file`, { note: '已备案' }); ElMessage.success('预警已备案'); load() }
onMounted(load)
</script>
<template>
  <div style="font-weight:600;margin-bottom:8px">返校备案（学生已返校报到）</div>
  <el-table :data="pendingFiling" stripe><el-table-column prop="departure_id" label="出境编号" width="150" /><el-table-column prop="student_id" label="学号" width="130" /><el-table-column prop="actual_return_date" label="实际返校日期" width="120" /><el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" type="primary" @click="doFiling(row)">返校备案</el-button></template></el-table-column></el-table>
  <el-empty v-if="!pendingFiling.length" description="暂无待返校备案的学生" />
  <div style="font-weight:600;margin:14px 0 8px">预警备案（逾期未返校）</div>
  <el-table :data="pendingWarnings" stripe><el-table-column prop="warning_id" label="预警编号" width="160" /><el-table-column prop="student_id" label="学号" width="130" /><el-table-column prop="overdue_days" label="逾期天数" width="90" /><el-table-column prop="warning_date" label="预警日期" width="110" /><el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" type="primary" @click="doWarningFiling(row)">备案</el-button></template></el-table-column></el-table>
  <el-empty v-if="!pendingWarnings.length" description="暂无待备案预警" />
  <div style="font-weight:600;margin:14px 0 8px">已备案预警</div>
  <el-table :data="filedWarnings" stripe><el-table-column prop="warning_id" label="预警编号" width="160" /><el-table-column prop="student_id" label="学号" width="130" /><el-table-column prop="handle_note" label="处理说明" /><el-table-column prop="warning_date" label="预警日期" width="110" /></el-table>
</template>