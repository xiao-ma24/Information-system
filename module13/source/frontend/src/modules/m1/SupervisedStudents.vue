<script setup>
import { onMounted, onUnmounted, ref } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { mySupervisedStudents } from './supervisors.js';

const students = ref([]), loading = ref(true), error = ref('');
let pending;
async function load() {
  pending?.abort();
  const controller = new AbortController(); pending = controller;
  loading.value = true; error.value = '';
  try {
    const data = await mySupervisedStudents(controller.signal);
    if (!controller.signal.aborted) students.value = data;
  } catch (e) {
    if (!controller.signal.aborted) error.value = e.message;
  } finally { if (pending === controller) loading.value = false; }
}
onMounted(load);
onUnmounted(() => pending?.abort());
</script>

<template>
  <section aria-labelledby="supervised-students-heading">
    <header class="students-heading">
      <h2 id="supervised-students-heading">指导学生 <span v-if="!loading && !error">共 {{ students.length }} 人</span></h2>
      <ActionButton :disabled="loading" @click="load">刷新</ActionButton>
    </header>
    <p v-if="loading" class="students-empty" role="status">正在加载指导学生…</p>
    <div v-else-if="error" class="students-error" role="alert"><p>{{ error }}</p><ActionButton @click="load">重新加载</ActionButton></div>
    <p v-else-if="!students.length" class="students-empty">暂无已确认的指导学生</p>
    <table v-else class="students-table" aria-label="我的指导学生">
      <thead><tr><th scope="col">姓名</th><th scope="col">学号</th><th scope="col">学院</th><th scope="col">专业</th><th scope="col">入学批次</th></tr></thead>
      <tbody><tr v-for="student in students" :key="student.studentId"><th scope="row">{{ student.name }}</th><td>{{ student.studentId }}</td><td>{{ student.department }}</td><td>{{ student.major }}</td><td>{{ student.batchId }}</td></tr></tbody>
    </table>
  </section>
</template>

<style scoped>
.students-heading { display:flex; align-items:center; justify-content:space-between; gap:20px; margin-bottom:24px; }
.students-heading h2 { margin:0; font-size:20px; color:var(--blue-deep); }
.students-heading h2 span { margin-left:12px; font-size:14px; font-weight:400; color:var(--muted); }
.students-table { width:100%; border-collapse:collapse; text-align:left; font-size:14px; }
.students-table thead { background:var(--blue-wash); }
.students-table th, .students-table td { padding:16px 14px; border-bottom:1px solid var(--line); vertical-align:top; }
.students-table tbody th { font-weight:600; }
.students-table thead th { color:var(--muted); font-weight:500; }
.students-table tbody tr:hover { background:var(--blue-wash); }
.students-empty { padding:40px 0; text-align:center; color:var(--muted); }
.students-error { color:var(--rust); }
</style>
