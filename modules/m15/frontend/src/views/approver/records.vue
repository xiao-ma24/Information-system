<script setup>
import { ref, onMounted } from 'vue'
import { get } from '../../api/request'
const list = ref([])
function resultText(r) { return r === '03' ? '通过' : r === '04' ? '打回' : r }
function tagType(r) { return r === '03' ? 'success' : r === '04' ? 'danger' : 'warning' }
onMounted(async () => {
  const [m2, m4] = await Promise.all([get('/api/v1/visit/approvals'), get('/api/v1/abroad/reviews')])
  list.value = [
    ...(m2.data || []).map(x => ({ no: x.approval_id, biz: '因公外派', bizNo: x.apply_id, result: x.approval_result, opinion: x.approval_opinion, date: String(x.approved_at).slice(0, 10) })),
    ...(m4.data || []).map(x => ({ no: x.review_id, biz: '国际访学', bizNo: x.apply_id, result: x.review_result, opinion: x.review_opinion, date: String(x.review_date).slice(0, 10) })),
  ]
})
</script>
<template>
  <el-card shadow="never"><template #header>审批记录</template>
    <el-table :data="list" stripe><el-table-column prop="no" label="审批编号" width="180" /><el-table-column prop="biz" label="业务" width="110" /><el-table-column prop="bizNo" label="业务编号" width="170" /><el-table-column label="结果" width="90"><template #default="{ row }"><el-tag :type="tagType(row.result)">{{ resultText(row.result) }}</el-tag></template></el-table-column><el-table-column prop="opinion" label="意见" /><el-table-column prop="date" label="日期" width="110" /></el-table>
  </el-card>
</template>