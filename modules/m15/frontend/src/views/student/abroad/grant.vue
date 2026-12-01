<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../../api/request'
import { currentUser } from '../../../store/auth'
const user = currentUser()
const list = ref([]); const apps = ref([])
const form = ref({ applyId: '', reason: '' })
async function load() { const [a, g] = await Promise.all([get('/api/v1/abroad/applications'), get('/api/v1/abroad/grants')]); apps.value = (a.data || []).filter((x) => x.student_id === user?.account); list.value = (g.data || []).filter((x) => x.student_id === user?.account) }
async function submit() { if (!form.value.applyId) { ElMessage.warning('请选择访学编号'); return } try { await post('/api/v1/abroad/grants', { applyId: form.value.applyId, reason: form.value.reason }); ElMessage.success('助学金申请已提交'); form.value = { applyId: '', reason: '' }; load() } catch (err) { ElMessage.error('提交失败：' + err.message) } }
onMounted(load)
</script>
<template>
  <el-row :gutter="16">
    <el-col :span="10"><el-card shadow="never"><template #header>助学金申请</template>
      <el-form :model="form" label-width="110px"><el-form-item label="访学编号"><el-select v-model="form.applyId" style="width:100%" placeholder="选择访学编号"><el-option v-for="a in apps" :key="a.apply_id" :label="a.apply_id + ' ' + a.host_country" :value="a.apply_id" /></el-select></el-form-item><el-form-item label="申请理由"><el-input v-model="form.reason" type="textarea" :rows="3" /></el-form-item><el-form-item><el-button type="primary" @click="submit">提交申请</el-button></el-form-item></el-form>
    </el-card></el-col>
    <el-col :span="14"><el-card shadow="never"><template #header>申请记录</template>
      <el-table :data="list" stripe><el-table-column prop="grant_id" label="编号" width="150" /><el-table-column prop="apply_amount" label="金额(元)" width="110" /><el-table-column label="审核状态" width="100"><template #default="{ row }"><el-tag :type="row.material_audit_result === '通过' ? 'success' : row.material_audit_result === '不通过' ? 'danger' : 'warning'">{{ row.material_audit_result }}</el-tag></template></el-table-column><el-table-column prop="apply_date" label="日期" width="110" /></el-table>
      <el-empty v-if="!list.length" description="暂无申请记录" />
    </el-card></el-col>
  </el-row>
</template>