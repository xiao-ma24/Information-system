<script setup>
import { ref } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import SupervisedStudents from './SupervisedStudents.vue';
import SupervisorApplications from './SupervisorApplications.vue';

const section = ref('students');
</script>

<template>
  <div>
    <nav class="teaching-sections" aria-label="学生指导功能">
      <ActionButton :variant="section === 'students' ? 'primary' : 'secondary'" :aria-pressed="section === 'students'" @click="section = 'students'">指导学生</ActionButton>
      <ActionButton :variant="section === 'applications' ? 'primary' : 'secondary'" :aria-pressed="section === 'applications'" @click="section = 'applications'">导师申请</ActionButton>
    </nav>
    <SupervisedStudents v-if="section === 'students'" />
    <SupervisorApplications v-else />
  </div>
</template>

<style scoped>
.teaching-sections { display:flex; gap:12px; padding-bottom:24px; margin-bottom:24px; border-bottom:1px solid var(--line); }
</style>
