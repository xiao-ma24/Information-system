<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post, del } from '../../../api/request'
const apps = ref([]); const admissions = ref([])
const show = ref(false); const cur = ref(null)
const jwType = ref('JW201'); const jwNo = ref(''); const deadline = ref('')
const pending = computed(() => { const adm = new Set(admissions.value.map((a) => a.apply_id)); return apps.value.filter((a) => a.apply_status === '03' && !adm.has(a.apply_id)) })
async function load() { const [a, d] = await Promise.all([get('/api/v1/intl/applications'), get('/api/v1/intl/admissions')]); apps.value = a.data || []; admissions.value = d.data || [] }
function open(row) { cur.value = row; jwType.value = 'JW201'; jwNo.value = ''; deadline.value = ''; show.value = true }
async function publish() { const r = await post('/api/v1/intl/admissions', { applyId: cur.value.apply_id, jwType: jwType.value, jwNo: jwNo.value, deadline: deadline.value }); ElMessage.success('录取/JW 已发布，学号 ' + (r.data?.student_id || '')); show.value = false; load() }
onMounted(load)
async function withdraw(row) {
  try { await ElMessageBox.confirm('确认撤回该通知？', '撤回确认', { type: 'warning' }) } catch { return }
  await del('/api/v1/intl/admissions/' + row.admission_id)
  ElMessage.success('已撤回')
  location.reload()
}
</script>
<template>
  <el-card shadow="never"><template #header>待录取申请（审批已通过）</template>
    <el-table :data="pending" stripe><el-table-column prop="apply_id" label="申请编号" width="150" /><el-table-column prop="name_cn" label="姓名" width="110" /><el-table-column prop="nationality" label="国籍" width="100" /><el-table-column prop="apply_college_major" label="申请学院及专业" /><el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" type="primary" @click="open(row)">发布录取</el-button></template></el-table-column></el-table>
    <el-empty v-if="!pending.length" description="暂无待录取的申请" />
  </el-card>
  <el-card shadow="never" style="margin-top:16px"><template #header>已发布录取/JW 表</template>
    <el-table :data="admissions" stripe><el-table-column prop="student_id" label="学号" width="120" /><el-table-column prop="admission_id" label="录取编号" width="140" /><el-table-column prop="admitted_college_major" label="录取学院及专业" /><el-table-column prop="jw_type" label="JW类型" width="90" /><el-table-column prop="jw_no" label="JW编号" width="130" /><el-table-column prop="admission_date" label="日期" width="110" /><el-table-column label="操作" width="100"><template #default="{ row }"><el-button size="small" type="danger" @click="withdraw(row)">撤回</el-button></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="show" title="发布录取通知书/JW 表" width="520px">
    <el-descriptions :column="1" border size="small"><el-descriptions-item label="姓名">{{ cur?.name_cn }}</el-descriptions-item><el-descriptions-item label="国籍">{{ cur?.nationality }}</el-descriptions-item><el-descriptions-item label="申请学院及专业">{{ cur?.apply_college_major }}</el-descriptions-item><el-descriptions-item label="培养层次">{{ cur?.degree_level }}</el-descriptions-item></el-descriptions>
    <el-form label-width="90px" style="margin-top:14px"><el-form-item label="JW类型"><el-select v-model="jwType" style="width:100%"><el-option label="JW201" value="JW201" /><el-option label="JW202" value="JW202" /></el-select></el-form-item><el-form-item label="JW编号"><el-input v-model="jwNo" /></el-form-item><el-form-item label="报到期限"><el-date-picker v-model="deadline" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-form>
    <template #footer><el-button @click="show = false">取消</el-button><el-button type="primary" @click="publish">发布</el-button></template>
  </el-dialog>
</template>