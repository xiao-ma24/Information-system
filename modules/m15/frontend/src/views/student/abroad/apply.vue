<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../../api/request'
import { currentUser } from '../../../store/auth'
import { st } from '../../../utils/status'
import { previewFile } from '../../../utils/file'

const user = currentUser()
const list = ref([])
const projects = ref([])
const showForm = ref(false)
const form = ref({ no: user?.account || '', name: '', college: '', major: '', project: '' })

onMounted(async () => { const [a, p] = await Promise.all([get('/api/v1/abroad/applications'), get('/api/v1/abroad/projects')]); list.value = (a.data || []).filter((x) => x.student_id === user?.account); projects.value = p.data || [] })
async function submit() {
  if (!form.value.name || !form.value.project) { ElMessage.warning('请填写姓名并选择项目'); return }
  const r = await post('/api/v1/abroad/applications', { projectId: form.value.project, studentId: form.value.no, name: form.value.name, college: form.value.college, major: form.value.major })
  ElMessage.success('申请已提交，编号 ' + (r.data?.apply_id || ''))
  showForm.value = false
  const a = await get('/api/v1/abroad/applications'); list.value = (a.data || []).filter((x) => x.student_id === user?.account)
}
</script>
<template>
  <el-card shadow="never"><template #header><div style="display:flex;justify-content:space-between;align-items:center"><span>我的访学申请</span><el-button type="primary" size="small" @click="showForm = true">新增申请</el-button></div></template>
    <el-table :data="list" stripe><el-table-column prop="apply_id" label="申请编号" width="150" /><el-table-column prop="student_id" label="学号" width="130" /><el-table-column prop="apply_date" label="申请日期" width="120" /><el-table-column label="状态" width="100"><template #default="{ row }"><el-tag>{{ st(row.apply_status) }}</el-tag></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="showForm" title="国际访学申请" width="620px"><el-form :model="form" label-width="110px">
    <el-divider content-position="left">个人信息（引用学籍管理系统）</el-divider>
    <el-row :gutter="12"><el-col :span="12"><el-form-item label="学号"><el-input :model-value="form.no" disabled /></el-form-item></el-col><el-col :span="12"><el-form-item label="姓名" required><el-input v-model="form.name" /></el-form-item></el-col></el-row>
    <el-row :gutter="12"><el-col :span="12"><el-form-item label="学院"><el-input v-model="form.college" /></el-form-item></el-col><el-col :span="12"><el-form-item label="专业"><el-input v-model="form.major" /></el-form-item></el-col></el-row>
    <el-divider content-position="left">申请信息</el-divider>
    <el-form-item label="项目" required><el-select v-model="form.project" style="width:100%"><el-option v-for="p in projects" :key="p.project_id" :label="p.project_name" :value="p.project_id" /></el-select></el-form-item>
    <el-divider content-position="left">申请材料（PDF）</el-divider>
    <el-form-item label="境外交流申请表"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">application.pdf</div></el-upload></el-form-item>
    <el-form-item label="语言证书"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">language_certificate.pdf</div></el-upload></el-form-item>
    <el-form-item label="意向选课清单"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">course_plan.pdf</div></el-upload></el-form-item>
    <el-form-item label="承诺书"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">commitment.pdf</div></el-upload></el-form-item>
  </el-form><template #footer><el-button @click="showForm = false">取消</el-button><el-button type="primary" @click="submit">提交</el-button></template></el-dialog>
</template>