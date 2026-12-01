<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../api/request'
import { currentUser } from '../../store/auth'
import { st } from '../../utils/status'
const user = currentUser()
const list = ref([]); const trips = ref([])
const form = ref({ tripId: '', fundNo: '', transport: 0, lodging: 0, living: 0, selfPaid: 0 })
onMounted(async () => { const [a, b] = await Promise.all([get('/api/v1/visit/expenses'), get('/api/v1/visit/trips')]); list.value = a.data || []; trips.value = b.data || [] })
async function submit() { if (!form.value.tripId || !form.value.fundNo) { ElMessage.warning('请选择出访和经费项目'); return } await post('/api/v1/visit/expenses', { tripId: form.value.tripId, empId: user?.account || '', fundNo: form.value.fundNo, transport: form.value.transport, lodging: form.value.lodging, living: form.value.living, selfPaid: form.value.selfPaid }); ElMessage.success('核销申请已提交'); const a = await get('/api/v1/visit/expenses'); list.value = a.data || [] }
</script>
<template>
  <el-row :gutter="16">
    <el-col :span="11"><el-card shadow="never"><template #header>经费核销申请</template>
      <el-form :model="form" label-width="100px"><el-form-item label="出访编号"><el-select v-model="form.tripId" style="width:100%"><el-option v-for="t in trips" :key="t.trip_id" :label="t.trip_id" :value="t.trip_id" /></el-select></el-form-item><el-form-item label="经费项目号"><el-select v-model="form.fundNo" style="width:100%"><el-option v-for="f in ['CW-2026-001','CW-2026-002']" :key="f" :label="f" :value="f" /></el-select></el-form-item><el-form-item label="交通费"><el-input-number v-model="form.transport" :min="0" style="width:100%" /></el-form-item><el-form-item label="住宿费"><el-input-number v-model="form.lodging" :min="0" style="width:100%" /></el-form-item><el-form-item label="生活费"><el-input-number v-model="form.living" :min="0" style="width:100%" /></el-form-item><el-form-item label="自付金额"><el-input-number v-model="form.selfPaid" :min="0" style="width:100%" /></el-form-item><el-form-item><el-button type="primary" @click="submit">提交核销申请</el-button></el-form-item></el-form></el-card></el-col>
    <el-col :span="13"><el-card shadow="never"><template #header>核销记录</template><el-table :data="list" stripe><el-table-column prop="claim_id" label="核销编号" width="150" /><el-table-column prop="trip_id" label="出访编号" width="150" /><el-table-column prop="total_fee" label="合计(元)" width="110" /><el-table-column label="状态"><template #default="{ row }"><el-tag>{{ st(row.audit_status) }}</el-tag></template></el-table-column></el-table></el-card></el-col>
  </el-row>
</template>