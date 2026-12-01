<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../api/request'
const list = ref([])
const show = ref(false)
const form = ref({ no: '', passportNo: '', expiry: '', visaType: '' })
onMounted(async () => { const r = await get('/api/v1/intl/visas'); list.value = r.data || [] })
async function submit() {
  if (!form.value.no || !form.value.passportNo) { ElMessage.warning('请填写学号和护照号'); return }
  await post('/api/v1/intl/visas', { no: form.value.no, passportNo: form.value.passportNo, expiry: form.value.expiry, visaType: form.value.visaType })
  ElMessage.success('护照信息已登记'); show.value = false
  const r = await get('/api/v1/intl/visas'); list.value = r.data || []
}
</script>
<template>
  <el-card shadow="never"><template #header><div style="display:flex;justify-content:space-between;align-items:center"><span>留学生护照管理</span><el-button type="primary" size="small" @click="show=true">登记护照</el-button></div></template>
    <el-table :data="list" stripe><el-table-column prop="visa_id" label="记录编号" width="140" /><el-table-column prop="student_or_apply_no" label="学号/申请号" width="130" /><el-table-column prop="passport_no" label="护照号" width="150" /><el-table-column prop="passport_expiry" label="有效期至" width="120" /><el-table-column prop="visa_type" label="签证类型" width="120" /></el-table>
  </el-card>
  <el-dialog v-model="show" title="登记留学生护照" width="480px"><el-form :model="form" label-width="90px"><el-form-item label="学号"><el-input v-model="form.no" /></el-form-item><el-form-item label="护照号"><el-input v-model="form.passportNo" /></el-form-item><el-form-item label="有效期至"><el-date-picker v-model="form.expiry" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="签证类型"><el-input v-model="form.visaType" /></el-form-item></el-form><template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" @click="submit">保存</el-button></template></el-dialog>
</template>