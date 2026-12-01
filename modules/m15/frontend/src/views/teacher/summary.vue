<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../api/request'
import { currentUser } from '../../store/auth'
import { previewFile } from '../../utils/file'
const user = currentUser()
const list = ref([]); const trips = ref([])
const form = ref({ tripId: '', title: '', brief: '', paper: 0, patent: 0, course: 0 })
onMounted(async () => { const [a, b] = await Promise.all([get('/api/v1/visit/summaries'), get('/api/v1/visit/trips')]); list.value = a.data || []; trips.value = b.data || [] })
async function submit() { if (!form.value.tripId || !form.value.title || !form.value.brief) { ElMessage.warning('请填写必填项'); return } await post('/api/v1/visit/summaries', { tripId: form.value.tripId, empId: user?.account || '', title: form.value.title, brief: form.value.brief, paper: form.value.paper, patent: form.value.patent, course: form.value.course }); ElMessage.success('总结已提交'); const a = await get('/api/v1/visit/summaries'); list.value = a.data || [] }
</script>
<template>
  <el-row :gutter="16">
    <el-col :span="11"><el-card shadow="never"><template #header>提交总结与成果</template>
      <el-form :model="form" label-width="100px"><el-form-item label="出访编号" required><el-select v-model="form.tripId" style="width:100%"><el-option v-for="t in trips" :key="t.trip_id" :label="t.trip_id" :value="t.trip_id" /></el-select></el-form-item><el-form-item label="报告标题" required><el-input v-model="form.title" /></el-form-item><el-form-item label="成果简介" required><el-input v-model="form.brief" type="textarea" :rows="3" /></el-form-item><el-row><el-col :span="8"><el-form-item label="论文"><el-input-number v-model="form.paper" :min="0" /></el-form-item></el-col><el-col :span="8"><el-form-item label="专利"><el-input-number v-model="form.patent" :min="0" /></el-form-item></el-col><el-col :span="8"><el-form-item label="课程"><el-input-number v-model="form.course" :min="0" /></el-form-item></el-col></el-row>
        <el-divider content-position="left">成果附件</el-divider><el-form-item label="论文附件"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">论文.pdf</div></el-upload></el-form-item><el-form-item label="专利附件"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">专利证书.pdf</div></el-upload></el-form-item><el-form-item label="课程附件"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">课程建设材料.pdf</div></el-upload></el-form-item><el-form-item><el-button type="primary" @click="submit">提交总结</el-button></el-form-item></el-form></el-card></el-col>
    <el-col :span="13"><el-card shadow="never"><template #header>总结记录</template><el-table :data="list" stripe><el-table-column prop="summary_id" label="总结编号" width="150" /><el-table-column prop="trip_id" label="出访编号" width="150" /><el-table-column prop="report_title" label="标题" /><el-table-column prop="submitted_at" label="提交时间" width="160" /></el-table></el-card></el-col>
  </el-row>
</template>