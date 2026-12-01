<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../../api/request'
import { currentUser } from '../../../store/auth'
import { st } from '../../../utils/status'
const user = currentUser()
const list = ref([])
const form = ref({ no: user?.account || '', school: '', place: '', start: '', back: '', purpose: '' })
onMounted(async () => { const r = await get('/api/v1/domestic/filings'); list.value = r.data || [] })
async function submit() {
  if (!form.value.school || !form.value.place || !form.value.start || !form.value.back) { ElMessage.warning('请填写必填项'); return }
  await post('/api/v1/domestic/filings', { studentId: form.value.no, school: form.value.school, place: form.value.place, start: form.value.start, back: form.value.back, purpose: form.value.purpose })
  ElMessage.success('访学登记已提交');
  const r = await get('/api/v1/domestic/filings'); list.value = r.data || []
}
</script>
<template>
  <el-row :gutter="16">
    <el-col :span="10"><el-card shadow="never"><template #header>国内访学登记</template>
      <el-form :model="form" label-width="100px"><el-form-item label="学号"><el-input :model-value="form.no" disabled /></el-form-item><el-form-item label="访学院校" required><el-input v-model="form.school" /></el-form-item><el-form-item label="访学地点" required><el-input v-model="form.place" /></el-form-item><el-form-item label="开始日期" required><el-date-picker v-model="form.start" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="计划返校" required><el-date-picker v-model="form.back" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="访学事由"><el-input v-model="form.purpose" type="textarea" :rows="2" /></el-form-item><el-form-item><el-button type="primary" @click="submit">提交登记</el-button></el-form-item></el-form></el-card></el-col>
    <el-col :span="14"><el-card shadow="never"><template #header>登记记录</template><el-table :data="list" stripe><el-table-column prop="filing_id" label="备案编号" width="150" /><el-table-column prop="host_school" label="院校" /><el-table-column prop="start_date" label="开始" width="110" /><el-table-column prop="planned_return_date" label="计划返校" width="110" /><el-table-column label="状态" width="100"><template #default="{ row }"><el-tag>{{ st(row.filing_status) }}</el-tag></template></el-table-column></el-table></el-card></el-col>
  </el-row>
</template>