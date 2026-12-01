<script setup>
import { ref, onMounted } from 'vue'
import { get } from '../../../api/request'
import { tripSt } from '../../../utils/status'
const list = ref([]); const warnings = ref([])
onMounted(async () => { const [d, w] = await Promise.all([get('/api/v1/abroad/departures'), get('/api/v1/abroad/warnings')]); list.value = d.data || []; warnings.value = (w.data || []).filter((x) => x.warning_status === '01') })
</script>
<template>
  <el-alert v-for="w in warnings" :key="w.warning_id" type="warning" :closable="false" show-icon :title="'逾期预警：出境 ' + w.departure_id + '，已逾期 ' + w.overdue_days + ' 天，请尽快提交返校报到！'" style="margin-bottom:12px" />
  <el-card shadow="never"><template #header>出境与返校</template>
    <el-table :data="list" stripe><el-table-column prop="departure_id" label="出境编号" width="150" /><el-table-column prop="host_country" label="目的地" width="110" /><el-table-column prop="partner_school" label="合作院校" /><el-table-column prop="departure_date" label="出境日期" width="110" /><el-table-column prop="planned_return_date" label="计划返校" width="110" /><el-table-column label="状态" width="100"><template #default="{ row }"><el-tag>{{ tripSt(row.return_status) }}</el-tag></template></el-table-column></el-table>
  </el-card>
</template>