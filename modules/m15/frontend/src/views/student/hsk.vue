<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../api/request'
import { currentUser } from '../../store/auth'
import { previewFile } from '../../utils/file'
const user = currentUser()
const form = ref({ level: '', listening: '', reading: '', writing: '', total: '', examDate: '', certNo: '' })
const records = ref([])
onMounted(async () => { const r = await get('/api/v1/intl/hsk'); records.value = r.data || [] })
async function submit() {
  if (!form.value.level || !form.value.listening || !form.value.reading || !form.value.writing || !form.value.total || !form.value.examDate) { ElMessage.warning('请填写必填项'); return }
  await post('/api/v1/intl/hsk', { studentId: user?.account || 'I20260001', level: form.value.level, listening: form.value.listening, reading: form.value.reading, writing: form.value.writing, total: form.value.total, examDate: form.value.examDate, certNo: form.value.certNo })
  ElMessage.success('HSK 成绩已提交，等待审核')
  const r = await get('/api/v1/intl/hsk'); records.value = r.data || []
}
</script>
<template>
  <el-row :gutter="16">
    <el-col :span="10"><el-card shadow="never"><template #header>提交 HSK 成绩</template>
      <el-form :model="form" label-width="90px"><el-form-item label="HSK 等级" required><el-select v-model="form.level" style="width:100%"><el-option v-for="i in 6" :key="i" :label="i + ' 级'" :value="i + ' 级'" /></el-select></el-form-item><el-form-item label="听力成绩" required><el-input v-model="form.listening" /></el-form-item><el-form-item label="阅读成绩" required><el-input v-model="form.reading" /></el-form-item><el-form-item label="写作成绩" required><el-input v-model="form.writing" /></el-form-item><el-form-item label="总成绩" required><el-input v-model="form.total" /></el-form-item><el-form-item label="考试日期" required><el-date-picker v-model="form.examDate" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item><el-form-item label="证书编号"><el-input v-model="form.certNo" /></el-form-item><el-form-item label="证书附件"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">HSK 证书.pdf</div></el-upload></el-form-item><el-form-item><el-button type="primary" @click="submit">提交成绩</el-button></el-form-item></el-form></el-card></el-col>
    <el-col :span="14"><el-card shadow="never"><template #header>我的 HSK 成绩</template><el-table :data="records" stripe><el-table-column prop="hsk_id" label="编号" width="150" /><el-table-column prop="hsk_level" label="等级" width="90" /><el-table-column prop="total_score" label="总分" width="80" /><el-table-column prop="exam_date" label="考试日期" width="110" /></el-table></el-card></el-col>
  </el-row>
</template>