<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post, del } from '../../api/request'
const list = ref([])
const show = ref(false)
const form = ref({ name: '', category: '', quota: 0, deadline: '' })
onMounted(async () => { const r = await get('/api/v1/visit/csc-projects'); list.value = r.data || [] })
async function submit() { if (!form.value.name || !form.value.quota || !form.value.deadline) { ElMessage.warning('请填写项目名称、名额和申报截止'); return } try { await post('/api/v1/visit/csc-projects', { name: form.value.name, category: form.value.category, quota: form.value.quota, deadline: form.value.deadline }); ElMessage.success('CSC 项目已发布'); show.value = false; const r = await get('/api/v1/visit/csc-projects'); list.value = r.data || [] } catch (err) { ElMessage.error('发布失败：' + err.message) } }
async function withdraw(row) {
  try { await ElMessageBox.confirm('确认撤回该通知？', '撤回确认', { type: 'warning' }) } catch { return }
  await del('/api/v1/visit/csc-projects/' + row.csc_project_id)
  ElMessage.success('已撤回')
  location.reload()
}
</script>
<template>
  <el-card shadow="never"><template #header><div style="display:flex;justify-content:space-between;align-items:center"><span>CSC 项目管理</span><el-button type="primary" size="small" @click="show=true">录入/发布</el-button></div></template>
    <el-table :data="list" stripe><el-table-column prop="csc_project_id" label="项目编号" width="170" /><el-table-column prop="project_name" label="项目名称" /><el-table-column prop="dispatch_months" label="期限(月)" width="100" /><el-table-column prop="annual_quota" label="名额" width="80" /><el-table-column prop="apply_end_date" label="申报截止" width="120" /><el-table-column label="操作" width="100"><template #default="{ row }"><el-button size="small" type="danger" @click="withdraw(row)">撤回</el-button></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="show" title="录入 CSC 项目" width="480px"><el-form :model="form" label-width="90px"><el-form-item label="项目名称"><el-input v-model="form.name" /></el-form-item><el-form-item label="类别"><el-select v-model="form.category" style="width:100%"><el-option label="青年骨干教师" value="01" /><el-option label="访问学者" value="02" /><el-option label="高级研究学者" value="03" /></el-select></el-form-item><el-form-item label="名额"><el-input-number v-model="form.quota" :min="1" /></el-form-item><el-form-item label="申报截止"><el-date-picker v-model="form.deadline" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-form><template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" @click="submit">发布</el-button></template></el-dialog>
</template>