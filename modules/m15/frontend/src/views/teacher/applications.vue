<script setup>
import { ref, onMounted } from 'vue'
import { get } from '../../api/request'
import { st } from '../../utils/status'
const list = ref([])
onMounted(async () => { const r = await get('/api/v1/visit/applications'); list.value = r.data || [] })
</script>
<template>
  <el-card shadow="never"><template #header>我的申请进度</template>
    <el-table :data="list" stripe><el-table-column prop="apply_id" label="申请编号" width="160" /><el-table-column prop="emp_name" label="姓名" width="100" /><el-table-column prop="host_country" label="国家" width="100" /><el-table-column prop="host_institution" label="邀请单位" /><el-table-column prop="planned_departure_date" label="出境" width="110" /><el-table-column prop="planned_return_date" label="回国" width="110" /><el-table-column label="状态" width="100"><template #default="{ row }"><el-tag>{{ st(row.current_status) }}</el-tag></template></el-table-column></el-table>
  </el-card>
</template>