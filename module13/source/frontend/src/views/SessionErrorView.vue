<script setup>
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import ActionButton from '../components/ActionButton.vue';

const route = useRoute();
const router = useRouter();
const denied = computed(() => route.query.denied === '1');

function retry() {
  const from = route.query.from;
  router.replace(typeof from === 'string' && from.startsWith('/') && !from.startsWith('//') ? from : '/');
}
</script>

<template>
  <main class="session-error">
    <h1>{{ denied ? '当前账号未关联研究生管理权限' : '暂时无法连接研究生管理系统' }}</h1>
    <div class="session-actions">
      <ActionButton v-if="!denied" @click="retry">重试</ActionButton>
      <a href="/portal.html">返回校园门户</a>
    </div>
  </main>
</template>

<style scoped>
.session-error { max-width: 44rem; margin: 12vh auto; padding: 0 1.5rem; }
.session-actions { display: flex; align-items: center; gap: 1rem; }
</style>
