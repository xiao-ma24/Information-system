<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post, del } from '../../../api/request'
const list = ref([]); const show = ref(false)
const form = ref({ name: '', country: '', partner: '', visitStart: '', visitEnd: '', applyEnd: '', condition: '', quota: 0 })
onMounted(async () => { const r = await get('/api/v1/abroad/projects'); list.value = r.data || [] })
async function submit() {
  if (!form.value.name || !form.value.visitStart || !form.value.visitEnd || !form.value.quota) { ElMessage.warning('请填写项目名称、访学日期和名额'); return }
  try {
    const r = await post('/api/v1/abroad/projects', { name: form.value.name, country: form.value.country, partner: form.value.partner, visitStart: form.value.visitStart, visitEnd: form.value.visitEnd, applyEnd: form.value.applyEnd, condition: form.value.condition, quota: form.value.quota })
    ElMessage.success('项目已发布，助学金 ' + (r.data?.scholarship_amount || '') + ' 元')
    show.value = false
    const a = await get('/api/v1/abroad/projects'); list.value = a.data || []
  } catch (err) { ElMessage.error('发布失败：' + err.message) }
}
async function withdraw(row) { try { await ElMessageBox.confirm('确认撤回该通知？', '撤回确认', { type: 'warning' }) } catch { return } await del('/api/v1/abroad/projects/' + row.project_id); ElMessage.success('已撤回'); location.reload() }
</script>
<template>
  <el-card shadow="never"><template #header><div style="display:flex;justify-content:space-between;align-items:center"><span>国际访学项目公告管理</span><el-button type="primary" size="small" @click="show=true">发布公告</el-button></div></template>
    <el-table :data="list" stripe><el-table-column prop="project_name" label="项目名称" /><el-table-column prop="host_country" label="国家" width="90" /><el-table-column prop="partner_school" label="合作院校" /><el-table-column prop="quota" label="名额" width="70" /><el-table-column prop="scholarship_amount" label="助学金(元)" width="110" /><el-table-column prop="apply_end_date" label="截止" width="110" /><el-table-column label="操作" width="100"><template #default="{ row }"><el-button size="small" type="danger" @click="withdraw(row)">撤回</el-button></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="show" title="发布访学项目公告" width="520px"><el-form :model="form" label-width="110px"><el-form-item label="项目名称" required><el-input v-model="form.name" /></el-form-item><el-form-item label="国家"><el-input v-model="form.country" /></el-form-item><el-form-item label="合作院校"><el-input v-model="form.partner" /></el-form-item><el-form-item label="访学开始日期" required><el-date-picker v-model="form.visitStart" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="访学结束日期" required><el-date-picker v-model="form.visitEnd" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="名额" required><el-input-number v-model="form.quota" :min="1" style="width:100%" /></el-form-item><el-form-item label="申请截止"><el-date-picker v-model="form.applyEnd" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="申请条件"><el-input v-model="form.condition" type="textarea" :rows="2" /></el-form-item></el-form><template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" @click="submit">发布</el-button></template></el-dialog>
</template>