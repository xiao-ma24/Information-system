<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { get } from '../../../api/request'
const router = useRouter()
const list = ref([])
onMounted(async () => { const r = await get('/api/v1/abroad/projects'); list.value = r.data || [] })
</script>
<template>
  <el-card shadow="never"><template #header>访学项目公告</template>
    <el-table :data="list" stripe><el-table-column prop="project_name" label="项目名称" /><el-table-column prop="host_country" label="国家" width="100" /><el-table-column prop="partner_school" label="合作院校" /><el-table-column prop="quota" label="名额" width="70" /><el-table-column prop="scholarship_amount" label="助学金(元)" width="110" /><el-table-column prop="apply_end_date" label="截止日期" width="110" /><el-table-column prop="apply_condition" label="申请条件" /><el-table-column label="操作" width="90"><template #default><el-button size="small" type="primary" @click="router.push('/student/abroad/apply')">申请</el-button></template></el-table-column></el-table>
  </el-card>
</template>