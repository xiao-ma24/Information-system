<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { post } from '../../api/request'
import { applyTypes } from '../../mock/data'
import { previewFile } from '../../utils/file'

const type = ref('domestic')
const submitting = ref(false)
const d = ref({ name: '', school: '', senderNo: '', idNo: '', college: '', major: '', term: '', email: '', rank: '', rankTotal: '', failed: '无' })
const i = ref({ nameZh: '', nameEn: '', gender: '', birth: '', nation: '', passportNo: '', passportExp: '', contact: '', collegeMajor: '', level: '本科', duration: '', scholarship: '' })

async function submit() {
  if (type.value === 'domestic' && (!d.value.name || !d.value.school || !d.value.senderNo || !d.value.college || !d.value.major || !d.value.term || !d.value.email)) { ElMessage.warning('请填写必填项'); return }
  if (type.value === 'intl' && (!i.value.nameZh || !i.value.nameEn || !i.value.birth || !i.value.nation || !i.value.passportNo || !i.value.collegeMajor)) { ElMessage.warning('请填写必填项'); return }
  submitting.value = true
  try {
    if (type.value === 'domestic') await post('/api/v1/exchange/applications', { name: d.value.name, school: d.value.school, senderNo: d.value.senderNo, idNo: d.value.idNo, college: d.value.college, major: d.value.major, term: d.value.term, email: d.value.email, rank: d.value.rank, rankTotal: d.value.rankTotal, failed: d.value.failed })
    else await post('/api/v1/intl/applications', { nameZh: i.value.nameZh, nameEn: i.value.nameEn, gender: i.value.gender, birth: i.value.birth, nation: i.value.nation, passportNo: i.value.passportNo, passportExp: i.value.passportExp, contact: i.value.contact, collegeMajor: i.value.collegeMajor, level: i.value.level, duration: i.value.duration, scholarship: i.value.scholarship })
    ElMessage.success('申请材料已提交，等待审核')
  } catch (err) { ElMessage.error('提交失败：' + err.message) }
  submitting.value = false
}
</script>
<template>
  <el-row :gutter="16">
    <el-col :span="7"><el-card shadow="never"><template #header>申请类型</template><div v-for="t in applyTypes" :key="t.key" class="type-item" :class="{ active: type === t.key }" @click="type = t.key"><div style="font-weight:600">{{ t.name }}</div><div style="font-size:12px;color:#909399">{{ t.desc }}</div></div></el-card></el-col>
    <el-col :span="17"><el-card shadow="never"><template #header>填写申请材料</template>
      <el-form v-if="type === 'domestic'" :model="d" label-width="110px">
        <el-form-item label="学生姓名" required><el-input v-model="d.name" /></el-form-item>
        <el-row :gutter="12"><el-col :span="12"><el-form-item label="派出学校" required><el-input v-model="d.school" /></el-form-item></el-col><el-col :span="12"><el-form-item label="派出校学号" required><el-input v-model="d.senderNo" /></el-form-item></el-col></el-row>
        <el-form-item label="身份证号"><el-input v-model="d.idNo" /></el-form-item>
        <el-row :gutter="12"><el-col :span="12"><el-form-item label="申请学院" required><el-input v-model="d.college" /></el-form-item></el-col><el-col :span="12"><el-form-item label="申请专业" required><el-input v-model="d.major" /></el-form-item></el-col></el-row>
        <el-row :gutter="12"><el-col :span="12"><el-form-item label="申请学期" required><el-select v-model="d.term" style="width:100%"><el-option label="一学期" value="一学期" /><el-option label="一学年" value="一学年" /></el-select></el-form-item></el-col><el-col :span="12"><el-form-item label="联系邮箱" required><el-input v-model="d.email" /></el-form-item></el-col></el-row>
        <el-row :gutter="12"><el-col :span="8"><el-form-item label="专业排名名次"><el-input v-model="d.rank" placeholder="如 3" /></el-form-item></el-col><el-col :span="8"><el-form-item label="专业总人数"><el-input v-model="d.rankTotal" placeholder="如 120" /></el-form-item></el-col><el-col :span="8"><el-form-item label="是否有挂科"><el-select v-model="d.failed" style="width:100%"><el-option label="无" value="无" /><el-option label="有" value="有" /></el-select></el-form-item></el-col></el-row>
        <el-divider content-position="left">材料上传（PDF）</el-divider>
        <el-form-item label="原学校老师推荐信"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">推荐信.pdf</div></el-upload></el-form-item>
        <el-form-item label="报名专业老师接收信"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">接收信.pdf</div></el-upload></el-form-item>
      </el-form>
      <el-form v-else :model="i" label-width="120px">
        <el-row :gutter="12"><el-col :span="12"><el-form-item label="中文姓名" required><el-input v-model="i.nameZh" /></el-form-item></el-col><el-col :span="12"><el-form-item label="英文姓名" required><el-input v-model="i.nameEn" /></el-form-item></el-col></el-row>
        <el-row :gutter="12"><el-col :span="12"><el-form-item label="性别"><el-select v-model="i.gender" style="width:100%"><el-option label="男" value="男" /><el-option label="女" value="女" /></el-select></el-form-item></el-col><el-col :span="12"><el-form-item label="出生日期" required><el-date-picker v-model="i.birth" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col></el-row>
        <el-row :gutter="12"><el-col :span="12"><el-form-item label="国籍" required><el-input v-model="i.nation" /></el-form-item></el-col><el-col :span="12"><el-form-item label="护照号" required><el-input v-model="i.passportNo" /></el-form-item></el-col></el-row>
        <el-row :gutter="12"><el-col :span="12"><el-form-item label="护照有效期"><el-date-picker v-model="i.passportExp" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col><el-col :span="12"><el-form-item label="联系方式"><el-input v-model="i.contact" /></el-form-item></el-col></el-row>
        <el-form-item label="申请学院及专业" required><el-input v-model="i.collegeMajor" /></el-form-item>
        <el-row :gutter="12"><el-col :span="12"><el-form-item label="培养层次"><el-select v-model="i.level" style="width:100%"><el-option label="本科" value="本科" /><el-option label="硕士" value="硕士" /><el-option label="博士" value="博士" /></el-select></el-form-item></el-col><el-col :span="12"><el-form-item label="学习期限"><el-input v-model="i.duration" placeholder="如 2026-09 至 2030-07" /></el-form-item></el-col></el-row>
        <el-form-item label="奖学金项目"><el-input v-model="i.scholarship" placeholder="如 中国政府奖学金" /></el-form-item>
        <el-divider content-position="left">材料上传（PDF）</el-divider>
        <el-form-item label="最高学历证明"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">学历证明.pdf</div></el-upload></el-form-item>
        <el-form-item label="无犯罪证明"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">无犯罪证明.pdf</div></el-upload></el-form-item>
        <el-form-item label="护照"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">护照.pdf</div></el-upload></el-form-item>
        <el-form-item label="身份证"><el-upload drag action="#" :auto-upload="false" :on-preview="previewFile"><el-icon class="el-icon--upload"><UploadFilled /></el-icon><div class="el-upload__text">身份证.pdf</div></el-upload></el-form-item>
      </el-form>
      <el-button type="primary" :loading="submitting" @click="submit">提交申请</el-button>
    </el-card></el-col>
  </el-row>
</template>
<style scoped>.type-item { padding: 14px; border: 1px solid #e4e7ed; border-radius: 8px; margin-bottom: 12px; cursor: pointer; transition: all 0.2s; }.type-item.active { border-color: #1a5ba8; background: #eef4fc; }</style>