<script setup>
import { computed, onMounted, onBeforeUnmount, ref } from 'vue';
import { useRoute } from 'vue-router';
import ModuleWorkspace from '../../components/ModuleWorkspace.vue';
import ActionButton from '../../components/ActionButton.vue';
import services from './services.js';
import AwardCaseWorkspace from './AwardCaseWorkspace.vue';
import Assistantships from './Assistantships.vue';
import OtherAwards from './OtherAwards.vue';
import TeacherInbox from './TeacherInbox.vue';
import { session } from '../../auth/session.js';
import { get } from './api.js';
import './m3.css';
const context = ref(null),
  error = ref('');
const route = useRoute();
const workspaceServices = computed(() =>
  services.map((service) =>
    ['scholarship', 'stipend', 'honors'].includes(service.id) &&
    route.query.view === 'all' &&
    !route.query.request &&
    route.query.action !== 'new'
      ? { ...service, label: '奖助与评优综合办理' }
      : service,
  ),
);
const inboxRevision = ref(0);
const abort = new AbortController();
let alive = true;
onBeforeUnmount(() => {
  alive = false;
  abort.abort();
});
async function load() {
  error.value = '';
  try {
    const data = await get('/context', abort.signal);
    if (alive) context.value = data;
  } catch (e) {
    if (alive) error.value = e.message;
  }
}
onMounted(load);
</script>
<template>
  <TeacherInbox
    v-if="session.user?.role === 'TEACHER' && context"
    :students="context.students"
    @refreshed="inboxRevision++"
  />
  <ModuleWorkspace title="奖助管理" icon="award" :services="workspaceServices">
    <template #workspace="{ service }">
      <div v-if="!context" class="m3-module">
        <p v-if="error" class="m3-error" role="alert">{{ error }}</p>
        <p v-else role="status">正在读取本人身份与办理范围…</p>
        <ActionButton v-if="error" @click="load">重试</ActionButton>
      </div>
      <AwardCaseWorkspace
        v-else-if="['scholarship', 'honors', 'stipend'].includes(service.id)"
        :service="service.id"
        :context="context"
        :inbox-revision="inboxRevision"
      />
      <Assistantships
        v-else-if="service.id === 'assistantships'"
        :context="context"
        :inbox-revision="inboxRevision"
      />
      <OtherAwards v-else-if="service.id === 'other'" :context="context" />
    </template>
  </ModuleWorkspace>
</template>
