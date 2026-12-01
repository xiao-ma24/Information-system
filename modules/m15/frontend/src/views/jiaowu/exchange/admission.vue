<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post, del } from '../../../api/request'

const apps = ref([])
const admissions = ref([])
const show = ref(false)
const cur = ref(null)
const score = ref(0)

const pending = computed(() => {
  const admitted = new Set(admissions.value.map((a) => a.apply_id))
  return apps.value.filter((a) => a.apply_status === '03' && !admitted.has(a.apply_id))
})

async function load() {
  const [a, ad] = await Promise.all([get('/api/v1/exchange/applications'), get('/api/v1/exchange/admissions')])
  apps.value = a.data || []
  admissions.value = ad.data || []
}

function open(row) { cur.value = row; score.value = 0; show.value = true }

async function publish() {
  if (!score.value) { ElMessage.warning('请填写面试成绩'); return }
  await post('/api/v1/exchange/admissions', { applyId: cur.value.apply_id, score: score.value })
  ElMessage.success('录取结果已发布')
  show.value = false
  load()
}

onMounted(load)
async function withdraw(row) {
  try { await ElMessageBox.confirm('确认撤回该通知？', '撤回确认', { type: 'warning' }) } catch { return }
  await del('/api/v1/exchange/admissions/' + row.admission_id)
  ElMessage.success('已撤回')
  location.reload()
}
</script>
<template>
  <el-card shadow="never"><template #header>待录取申请（审批已通过）</template>
    <el-table :data="pending" stripe><el-table-column prop="apply_id" label="申请编号" width="170" /><el-table-column prop="student_name" label="姓名" width="100" /><el-table-column prop="home_school" label="派出学校" width="130" /><el-table-column prop="apply_major_name" label="申请专业" /><el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" type="primary" @click="open(row)">发布录取</el-button></template></el-table-column></el-table>
    <el-empty v-if="!pending.length" description="暂无待录取的申请" />
  </el-card>
  <el-card shadow="never" style="margin-top:16px"><template #header>已发布录取名单</template>
    <el-table :data="admissions" stripe><el-table-column prop="admission_id" label="录取编号" width="150" /><el-table-column prop="student_name" label="姓名" width="100" /><el-table-column prop="major_name" label="录取专业" /><el-table-column prop="interview_score" label="面试成绩" width="100" /><el-table-column prop="admission_time" label="日期" width="110" /><el-table-column label="操作" width="100"><template #default="{ row }"><el-button size="small" type="danger" @click="withdraw(row)">撤回</el-button></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="show" title="发布录取结果" width="520px">
    <el-descriptions :column="1" border size="small"><el-descriptions-item label="姓名">{{ cur?.student_name }}</el-descriptions-item><el-descriptions-item label="派出学校">{{ cur?.home_school }}</el-descriptions-item><el-descriptions-item label="申请专业">{{ cur?.apply_major_name }}</el-descriptions-item><el-descriptions-item label="申请学期">{{ cur?.apply_term }}</el-descriptions-item></el-descriptions>
    <el-form label-width="90px" style="margin-top:14px"><el-form-item label="面试成绩" required><el-input-number v-model="score" :min="0" :max="100" /></el-form-item></el-form>
    <template #footer><el-button @click="show = false">取消</el-button><el-button type="primary" @click="publish">发布录取</el-button></template>
  </el-dialog>
</template>