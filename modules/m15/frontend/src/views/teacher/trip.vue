<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../api/request'
import { tripSt } from '../../utils/status'
const list = ref([]); const warnings = ref([]); const filings = ref([])
const showReg = ref(false)
const reg = ref({ filingId: '', country: '', departureDate: '', port: '', flightNo: '' })
async function load() {
  try {
    const [t, w, f] = await Promise.all([get('/api/v1/visit/trips'), get('/api/v1/visit/warnings'), get('/api/v1/visit/filings')])
    list.value = t.data || []; warnings.value = w.data || []; filings.value = f.data || []
  } catch (e) { console.error(e) }
}
async function submit() {
  if (!reg.value.filingId || !reg.value.departureDate) { ElMessage.warning('请选择备案编号并填写日期'); return }
  try {
    await post('/api/v1/visit/trips', { filingId: reg.value.filingId, country: reg.value.country, departureDate: reg.value.departureDate, port: reg.value.port, flightNo: reg.value.flightNo })
    ElMessage.success('登记已保存')
    showReg.value = false
    await load()
  } catch (err) { ElMessage.error('保存失败：' + err.message) }
}
onMounted(load)
</script>
<template>
  <el-alert v-for="w in warnings" :key="w.warning_id" type="warning" :closable="false" show-icon :title="'逾期预警：出访 ' + w.trip_id + ' 逾期未登记回国入境，请尽快登记！'" style="margin-bottom:12px" />
  <el-card shadow="never"><template #header><div style="display:flex;justify-content:space-between;align-items:center"><span>出访与回国登记</span><el-button type="primary" size="small" @click="showReg = true">出入境登记</el-button></div></template>
    <el-table :data="list" stripe><el-table-column prop="trip_id" label="出访编号" width="170" /><el-table-column prop="host_country" label="国家" width="100" /><el-table-column prop="actual_departure_date" label="出境日期" width="110" /><el-table-column prop="actual_return_date" label="回国日期" width="110" /><el-table-column label="状态" width="100"><template #default="{ row }"><el-tag>{{ tripSt(row.trip_status) }}</el-tag></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="showReg" title="出入境登记" width="480px" append-to-body :close-on-click-modal="false">
    <el-form :model="reg" label-width="90px"><el-form-item label="备案编号"><el-select v-model="reg.filingId" style="width:100%" placeholder="选择备案"><el-option v-for="f in filings" :key="f.filing_id" :label="f.filing_id" :value="f.filing_id" /></el-select></el-form-item><el-form-item label="国家"><el-input v-model="reg.country" /></el-form-item><el-form-item label="日期"><el-date-picker v-model="reg.departureDate" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="口岸"><el-input v-model="reg.port" /></el-form-item><el-form-item label="航班号"><el-input v-model="reg.flightNo" /></el-form-item></el-form>
    <template #footer><el-button @click="showReg = false">取消</el-button><el-button type="primary" @click="submit">保存</el-button></template>
  </el-dialog>
</template>