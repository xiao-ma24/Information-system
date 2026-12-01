<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../../api/request'
const filings = ref([]); const warnings = ref([])
const form = ref({ filingId: '', backDate: '', note: '' })
onMounted(async () => { const [f, w] = await Promise.all([get('/api/v1/domestic/filings'), get('/api/v1/domestic/warnings')]); filings.value = f.data || []; warnings.value = (w.data || []).filter((x) => x.warning_status === '01') })
async function submit() { if (!form.value.filingId || !form.value.backDate) { ElMessage.warning('请填写备案编号和返校日期'); return } await post('/api/v1/domestic/returns', { filingId: form.value.filingId, backDate: form.value.backDate, note: form.value.note }); ElMessage.success('返校报到已提交（系统已记录返校状态）') }
</script>
<template>
  <el-alert v-for="w in warnings" :key="w.warning_id" type="warning" :closable="false" show-icon :title="'逾期预警：备案 ' + w.filing_id + ' 已逾期 ' + w.overdue_days + ' 天，请尽快提交返校报到！'" style="margin-bottom:12px" />
  <el-card shadow="never" style="max-width:640px"><template #header>国内访学返校报到（确认返校）</template>
    <el-form :model="form" label-width="120px"><el-form-item label="备案编号"><el-select v-model="form.filingId" style="width:100%"><el-option v-for="f in filings" :key="f.filing_id" :label="f.filing_id + ' ' + f.host_school" :value="f.filing_id" /></el-select></el-form-item><el-form-item label="实际返校日期"><el-date-picker v-model="form.backDate" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="报到说明"><el-input v-model="form.note" type="textarea" :rows="3" /></el-form-item><el-form-item><el-button type="primary" @click="submit">确认返校</el-button></el-form-item></el-form>
  </el-card>
</template>