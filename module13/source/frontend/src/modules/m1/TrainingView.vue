<script setup>
import ModuleWorkspace from "../../components/ModuleWorkspace.vue";
import services from "./services.js";
import AcademicActivities from "./AcademicActivities.vue";
import ProfessionalPractice from "./ProfessionalPractice.vue";
import ResearchAssessments from "./ResearchAssessments.vue";
import SupervisorDirectory from "./SupervisorDirectory.vue";
import PersonalTrainingPlans from "./PersonalTrainingPlans.vue";
import TrainingProgress from "./TrainingProgress.vue";
import AppIcon from "../../components/AppIcon.vue";
import ActionButton from "../../components/ActionButton.vue";
import { computed } from "vue";
import { session } from "../../auth/session.js";
import { visibleNavigation } from "../../auth/access.js";
const workspaceServices = computed(() => visibleNavigation([{ name: 'training', services }], session.user)[0]?.services || []);
</script>
<template>
  <ModuleWorkspace
    title="培养管理"
    icon="book"
    :services="workspaceServices"
  >
    <template #workspace="{ service }">
      <AcademicActivities v-if="service.id === 'activities'" />
      <ProfessionalPractice v-else-if="service.id === 'practice'" />
      <ResearchAssessments v-else-if="['proposal', 'midterm'].includes(service.id)" :key="service.id" :stage="service.id" />
      <SupervisorDirectory v-else-if="service.id === 'supervisor'" />
      <PersonalTrainingPlans v-else-if="service.id === 'plan'" />
      <TrainingProgress v-else-if="service.id === 'progress'" />
      <div v-else class="empty-workspace">
        <span class="empty-symbol"><AppIcon :name="service.icon || 'book'" :size="35" /></span>
        <h3>当前事项暂未开放</h3>
        <p>{{ service.description }}</p>
        <ActionButton variant="primary" disabled>开始办理</ActionButton>
      </div>
    </template>
  </ModuleWorkspace>
</template>
