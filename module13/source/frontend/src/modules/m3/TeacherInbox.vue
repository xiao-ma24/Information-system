<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { get } from './api.js';
import { teacherRequests } from './inbox.js';
import { businessText } from './businessCopy.js';

const props = defineProps({ students: { type: Array, default: () => [] } });
const emit = defineEmits(['refreshed']);
const requests = ref([]),
  loading = ref(false),
  ready = ref(false),
  error = ref('');
const abort = new AbortController();
let alive = true,
  timer;
async function refresh() {
  if (loading.value || !alive || document.hidden) return;
  loading.value = true;
  try {
    const [applications, appointments] = await Promise.all([
      get('/applications?category=SCHOLARSHIP', abort.signal),
      get('/appointments', abort.signal),
    ]);
    if (!alive) return;
    requests.value = teacherRequests(
      applications,
      appointments,
      props.students,
    );
    ready.value = true;
    error.value = '';
    emit('refreshed');
  } catch (e) {
    if (alive) error.value = `待办更新失败：${e.message}`;
  } finally {
    if (alive) loading.value = false;
  }
}
onMounted(() => {
  refresh();
  timer = window.setInterval(refresh, 15000);
  window.addEventListener('focus', refresh);
  document.addEventListener('visibilitychange', refresh);
  window.addEventListener('m3:inbox-changed', refresh);
});
onBeforeUnmount(() => {
  alive = false;
  abort.abort();
  window.clearInterval(timer);
  window.removeEventListener('focus', refresh);
  document.removeEventListener('visibilitychange', refresh);
  window.removeEventListener('m3:inbox-changed', refresh);
});
</script>
<template>
  <section class="workspace-panel m3-inbox" aria-labelledby="m3-inbox-heading">
    <div class="m3-toolbar">
      <div>
        <h2 id="m3-inbox-heading">
          待我办理<span v-if="ready" class="m3-status">{{
            requests.length
          }}</span>
        </h2>
      </div>
      <ActionButton :disabled="loading" @click="refresh">刷新待办</ActionButton>
    </div>
    <p v-if="error" class="m3-error" role="alert">
      {{ error }}{{ ready ? '，当前保留上次读取的待办。' : '' }}
    </p>
    <p v-if="!ready && !error" role="status">正在读取待办…</p>
    <p v-else-if="ready && !requests.length && !error" class="m3-muted">
      暂无待办理的申请。
    </p>
    <ul v-if="requests.length" class="m3-inbox-list" aria-live="polite">
      <li v-for="item in requests" :key="item.key">
        <div>
          <strong>{{ item.title }}</strong>
          <p>
            {{ item.studentName }} · {{ item.studentId }} ·
            {{ businessText(item.description) }}
          </p>
        </div>
        <RouterLink
          class="text-link"
          :to="{
            name: 'awards',
            params: { service: item.service },
            query: { request: item.id },
          }"
          >立即办理</RouterLink
        >
      </li>
    </ul>
  </section>
</template>
