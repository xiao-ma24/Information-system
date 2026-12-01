<script setup>
import { ref, onMounted } from 'vue'
import { get } from '../../api/request'
import { fl } from '../../utils/fields'
import ProcessSection from '../../components/ProcessSection.vue'
import AbroadFiling from '../../components/AbroadFiling.vue'
import DomesticFiling from '../../components/DomesticFiling.vue'
const m5 = ref([]); const m6 = ref([])
const cur = ref(null)
onMounted(async () => { const [a, b] = await Promise.all([get('/api/v1/domestic/filings'), get('/api/v1/expert/filings')]); m5.value = a.data || []; m6.value = b.data || [] })
function view(row) { cur.value = row }
</script>
<template>
  <el-tabs type="border-card">
    <el-tab-pane label="国内交流生">
      <ProcessSection title="国内交流生" action-label="备案" pending-url="/api/v1/exchange/admissions" pending-id-key="admission_id" pending-name-key="student_name" link-key="student_name" post-url="/api/v1/exchange/dv-students" post-key="admissionId" post-value-key="admission_id" list-url="/api/v1/exchange/dv-students" list-id-key="temp_student_id" list-name-key="student_name" list-detail-key="major_name" note="临时学籍学号/学号待学籍管理提供" />
    </el-tab-pane>
    <el-tab-pane label="因公外派">
      <ProcessSection title="因公外派" action-label="立项备案" pending-url="/api/v1/visit/applications" pending-id-key="apply_id" pending-name-key="emp_name" link-key="apply_id" post-url="/api/v1/visit/filings" post-key="applyId" post-value-key="apply_id" list-url="/api/v1/visit/filings" list-id-key="filing_id" list-name-key="apply_id" list-detail-key="filing_status" note="科研院审核为外部接口，审核结果传回后由备案人员立项备案" />
    </el-tab-pane>
    <el-tab-pane label="国内访学"><DomesticFiling /></el-tab-pane>
    <el-tab-pane label="国际访学"><AbroadFiling /></el-tab-pane>
    <el-tab-pane label="外教">
      <el-alert title="外教备案材料由师资管理提交（外部接口），此处展示备案记录" type="info" :closable="false" style="margin-bottom:10px" />
      <el-table :data="m6" stripe><el-table-column prop="filing_id" label="备案编号" width="170" /><el-table-column prop="emp_id" label="工号" width="140" /><el-table-column prop="post_name" label="应聘岗位" /><el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" @click="view(row)">查看信息</el-button></template></el-table-column></el-table>
    </el-tab-pane>
  </el-tabs>
  <el-dialog v-model="cur" title="备案详情" width="680px" top="5vh"><el-descriptions v-if="cur" :column="2" border size="small"><el-descriptions-item v-for="(v, k) in cur" :key="k" :label="fl(k)">{{ v }}</el-descriptions-item></el-descriptions><template #footer><el-button @click="cur = null">关闭</el-button></template></el-dialog>
</template>