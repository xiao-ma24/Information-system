<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../../api/request'
const departures = ref([])
const form = ref({ departureId: '', backDate: '', note: '' })
onMounted(async () => { const r = await get('/api/v1/abroad/departures'); departures.value = r.data || [] })
async function submit() {
  if (!form.value.departureId || !form.value.backDate) { ElMessage.warning('请选择出境记录和实际返校日期'); return }
  await post('/api/v1/abroad/returns', { departureId: form.value.departureId, backDate: form.value.backDate })
  ElMessage.success('返校报到已提交')
}
</script>
<template>
  <el-card shadow="never" style="max-width:640px"><template #header>返校报到</template>
    <el-form :model="form" label-width="120px"><el-form-item label="出境编号"><el-select v-model="form.departureId" style="width:100%"><el-option v-for="t in departures" :key="t.departure_id" :label="t.departure_id + ' ' + t.host_country" :value="t.departure_id" /></el-select></el-form-item><el-form-item label="实际返校日期"><el-date-picker v-model="form.backDate" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="返校说明"><el-input v-model="form.note" type="textarea" :rows="3" /></el-form-item><el-form-item label="报到材料"><el-upload drag action="#" :auto-upload="false"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">返校报到表、成绩单等</div></el-upload></el-form-item><el-form-item><el-button type="primary" @click="submit">提交报到</el-button></el-form-item></el-form>
  </el-card>
</template>