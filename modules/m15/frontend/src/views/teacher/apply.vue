<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../../api/request'
import { currentUser } from '../../store/auth'
import { previewFile } from '../../utils/file'

const user = currentUser()
const cscProjects = ref([])
const projectNo = ref('D15-SQ-2026-0003')
const form = ref({ name: '', no: user?.account || '', gender: '01', birth: '', dept: '', title: '', duty: '', phone: '', email: '', project: '', country: '', host: '', leave: '', back: '', plan: '', langType: '', langScore: '', hasInvite: true, fund: '' })
const submitting = ref(false)
onMounted(async () => { const r = await get('/api/v1/visit/csc-projects'); cscProjects.value = r.data || [] })
const stayDays = computed(() => { if (!form.value.leave || !form.value.back) return ''; const d = (new Date(form.value.back) - new Date(form.value.leave)) / 86400000; return d > 0 ? d : '' })
async function submit() {
  const f = form.value
  if (!f.name || !f.no || !f.project || !f.country || !f.host || !f.leave || !f.back || !f.dept || !f.phone || !f.email || !f.plan || !f.fund) { ElMessage.warning('请填写必填项'); return }
  if (f.back <= f.leave) { ElMessage.warning('拟回国日期须晚于拟出国日期'); return }
  if (!f.hasInvite) { ElMessage.warning('未取得邀请函不能提交'); return }
  submitting.value = true
  try {
    const r = await post('/api/v1/visit/applications', { cscProjectId: f.project, empId: f.no, empName: f.name, title: f.title, gender: f.gender, birth: f.birth, org: f.dept, position: f.duty, phone: f.phone, email: f.email, country: f.country, host: f.host, leave: f.leave, back: f.back, plan: f.plan, langType: f.langType, langScore: f.langScore, hasInvite: f.hasInvite, fund: f.fund })
    ElMessage.success('申请已提交，编号 ' + (r.data?.apply_id || projectNo.value))
  } catch (e) { ElMessage.error('提交失败：' + e.message) }
  submitting.value = false
}
</script>
<template>
  <el-card shadow="never"><template #header>因公外派申请表</template>
    <el-form :model="form" label-width="140px" style="max-width: 860px">
      <el-divider content-position="left">个人信息（引用师资管理系统）</el-divider>
      <el-row :gutter="14"><el-col :span="8"><el-form-item label="姓名" required><el-input v-model="form.name" /></el-form-item></el-col><el-col :span="8"><el-form-item label="工号" required><el-input v-model="form.no" /></el-form-item></el-col><el-col :span="8"><el-form-item label="性别"><el-select v-model="form.gender" style="width:100%"><el-option label="男" value="01" /><el-option label="女" value="02" /></el-select></el-form-item></el-col></el-row>
      <el-row :gutter="14"><el-col :span="8"><el-form-item label="出生日期"><el-date-picker v-model="form.birth" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col><el-col :span="8"><el-form-item label="所在单位" required><el-input v-model="form.dept" /></el-form-item></el-col><el-col :span="8"><el-form-item label="职称"><el-input v-model="form.title" /></el-form-item></el-col></el-row>
      <el-row :gutter="14"><el-col :span="8"><el-form-item label="职务"><el-input v-model="form.duty" /></el-form-item></el-col><el-col :span="8"><el-form-item label="联系电话" required><el-input v-model="form.phone" /></el-form-item></el-col><el-col :span="8"><el-form-item label="电子邮箱" required><el-input v-model="form.email" /></el-form-item></el-col></el-row>
      <el-divider content-position="left">申请信息</el-divider>
      <el-form-item label="项目选择" required><el-select v-model="form.project" placeholder="选择 CSC 项目" style="width:100%"><el-option v-for="p in cscProjects" :key="p.csc_project_id" :label="p.project_name" :value="p.csc_project_id" /></el-select></el-form-item>
      <el-form-item label="项目编号"><el-input :model-value="projectNo" disabled /></el-form-item>
      <el-row :gutter="14"><el-col :span="12"><el-form-item label="出访国家/地区" required><el-input v-model="form.country" /></el-form-item></el-col><el-col :span="12"><el-form-item label="邀请单位" required><el-input v-model="form.host" /></el-form-item></el-col></el-row>
      <el-row :gutter="14"><el-col :span="8"><el-form-item label="拟出国日期" required><el-date-picker v-model="form.leave" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col><el-col :span="8"><el-form-item label="拟回国日期" required><el-date-picker v-model="form.back" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col><el-col :span="8"><el-form-item label="拟在外天数"><el-input :model-value="stayDays" disabled /></el-form-item></el-col></el-row>
      <el-form-item label="出访任务/研修计划" required><el-input v-model="form.plan" type="textarea" :rows="4" /></el-form-item>
      <el-row :gutter="14"><el-col :span="8"><el-form-item label="外语水平证明类型"><el-select v-model="form.langType" style="width:100%"><el-option v-for="t in ['雅思','托福','PETS5','外语专业学历','国外学位','其他']" :key="t" :label="t" :value="t" /></el-select></el-form-item></el-col><el-col :span="8"><el-form-item label="外语成绩"><el-input v-model="form.langScore" /></el-form-item></el-col><el-col :span="8"><el-form-item label="是否已取得邀请函"><el-switch v-model="form.hasInvite" active-text="是" inactive-text="否" /></el-form-item></el-col></el-row>
      <el-form-item label="经费来源" required><el-select v-model="form.fund" style="width:100%"><el-option v-for="f in ['CSC 全额资助','CSC 部分资助','学校配套','科研经费','自筹']" :key="f" :label="f" :value="f" /></el-select></el-form-item>
      <el-form-item label="附件材料"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">上传邀请函、外语成绩单等材料</div></el-upload></el-form-item>
      <el-form-item><el-button type="primary" :loading="submitting" @click="submit">提交申请</el-button></el-form-item>
    </el-form>
  </el-card>
</template>