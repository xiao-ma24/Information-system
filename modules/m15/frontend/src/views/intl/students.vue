<script setup>
import { ref, onMounted } from 'vue'
import { get } from '../../api/request'
const list = ref([])
onMounted(async () => { const r = await get('/api/v1/intl/students'); list.value = r.data || [] })
</script>
<template>
  <el-card shadow="never"><template #header>来华留学生学籍信息</template>
    <el-alert title="学籍信息由学籍管理提供（外部接口未接），学号暂未生成，此处留白展示；接通学籍管理后自动带出真实学籍信息。" type="info" :closable="false" style="margin-bottom:12px" />
    <el-table :data="list" stripe><el-table-column prop="student_id" label="学号" width="150" /><el-table-column prop="person_name" label="姓名" width="120" /><el-table-column prop="nationality" label="国籍" width="100" /><el-table-column prop="college_name" label="学院" /><el-table-column prop="major_name" label="专业" /><el-table-column prop="degree_level" label="层次" width="90" /></el-table>
    <el-empty v-if="!list.length" description="暂无学籍信息（待学籍管理提供）" />
  </el-card>
</template>