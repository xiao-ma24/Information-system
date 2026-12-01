<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
const list = ref([{ no: 'HZ20260001', teacher: 'E20190512 李老师', passportNo: 'E12345678', action: '借出', date: '2026-11-20', status: '借出中' }])
const show = ref(false)
const form = ref({ teacher: '', passportNo: '', action: '借出', date: '' })
function submit() { if (!form.value.teacher || !form.value.passportNo) { ElMessage.warning('请填写教师和护照号'); return } list.value.unshift({ no: 'HZ' + Date.now(), ...form.value, status: form.value.action === '借出' ? '借出中' : '已归还' }); show.value = false; ElMessage.success('护照使用记录已登记（模拟）') }
</script>
<template>
  <el-card shadow="never"><template #header><div style="display:flex;justify-content:space-between;align-items:center"><span>护照使用记录（教师因公外派）</span><el-button type="primary" size="small" @click="show=true">登记</el-button></div></template>
    <el-table :data="list" stripe><el-table-column prop="no" label="记录编号" width="150" /><el-table-column prop="teacher" label="教师" /><el-table-column prop="passportNo" label="护照号" width="140" /><el-table-column prop="action" label="动作" width="90" /><el-table-column prop="date" label="日期" width="110" /><el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="row.status === '借出中' ? 'warning' : 'success'">{{ row.status }}</el-tag></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="show" title="登记护照使用记录" width="500px"><el-form :model="form" label-width="90px"><el-form-item label="教师"><el-input v-model="form.teacher" placeholder="工号 + 姓名" /></el-form-item><el-form-item label="护照号"><el-input v-model="form.passportNo" /></el-form-item><el-form-item label="动作"><el-radio-group v-model="form.action"><el-radio value="借出">借出</el-radio><el-radio value="归还">归还</el-radio></el-radio-group></el-form-item><el-form-item label="日期"><el-date-picker v-model="form.date" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="护照扫描件"><el-upload list-type="picture-card" action="#" :auto-upload="false"><el-icon><Plus /></el-icon></el-upload></el-form-item></el-form><template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" @click="submit">保存</el-button></template></el-dialog>
</template>