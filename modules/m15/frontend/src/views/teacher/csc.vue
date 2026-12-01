<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { get } from '../../api/request'
const router = useRouter()
const list = ref([])
onMounted(async () => { const r = await get('/api/v1/visit/csc-projects'); list.value = r.data || [] })
</script>
<template>
  <el-card shadow="never"><template #header>CSC 项目</template>
    <el-table :data="list" stripe><el-table-column prop="project_name" label="项目名称" /><el-table-column prop="dispatch_months" label="期限(月)" width="100" /><el-table-column prop="annual_quota" label="名额" width="80" /><el-table-column prop="apply_end_date" label="申报截止" width="120" /><el-table-column prop="funding_standard" label="资助(元/月)" width="120" /><el-table-column prop="language_requirement" label="外语要求" /><el-table-column label="操作" width="90"><template #default><el-button size="small" type="primary" @click="router.push('/teacher/apply')">申报</el-button></template></el-table-column></el-table>
  </el-card>
</template>