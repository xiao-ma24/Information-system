<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post, del } from '../../../api/request'
const list = ref([])
const show = ref(false)
const form = ref({ college: '', major: '', count: 0, start: '', end: '', applyEnd: '' })
onMounted(async () => { const r = await get('/api/v1/exchange/quotas'); list.value = r.data || [] })
async function submit() {
  if (!form.value.college || !form.value.major) { ElMessage.warning('请填写学院和专业'); return }
  try {
    await post('/api/v1/exchange/quotas', { college: form.value.college, major: form.value.major, count: form.value.count, start: form.value.start, end: form.value.end, applyEnd: form.value.applyEnd })
    ElMessage.success('名额已发布'); show.value = false
    const r = await get('/api/v1/exchange/quotas'); list.value = r.data || []
  } catch (err) { ElMessage.error('发布失败：' + err.message) }
}
async function withdraw(row) {
  try { await ElMessageBox.confirm('确认撤回该通知？', '撤回确认', { type: 'warning' }) } catch { return }
  await del('/api/v1/exchange/quotas/' + row.quota_id)
  ElMessage.success('已撤回')
  location.reload()
}
</script>
<template>
  <el-card shadow="never"><template #header><div style="display:flex;justify-content:space-between;align-items:center"><span>各学院交流生名额</span><el-button type="primary" size="small" @click="show=true">发布名额</el-button></div></template>
    <el-table :data="list" stripe><el-table-column prop="quota_id" label="名额编号" width="150" /><el-table-column prop="college_name" label="学院" /><el-table-column prop="major_name" label="专业" /><el-table-column prop="available_quota" label="名额" width="90" /><el-table-column prop="term" label="学年学期" width="120" /><el-table-column label="操作" width="100"><template #default="{ row }"><el-button size="small" type="danger" @click="withdraw(row)">撤回</el-button></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="show" title="发布交流生名额" width="520px"><el-form :model="form" label-width="90px"><el-form-item label="学院"><el-input v-model="form.college" /></el-form-item><el-form-item label="专业"><el-input v-model="form.major" /></el-form-item><el-form-item label="名额"><el-input-number v-model="form.count" :min="1" /></el-form-item><el-form-item label="交流开始"><el-date-picker v-model="form.start" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="交流结束"><el-date-picker v-model="form.end" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="申请截止"><el-date-picker v-model="form.applyEnd" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-form><template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" @click="submit">发布</el-button></template></el-dialog>
</template>