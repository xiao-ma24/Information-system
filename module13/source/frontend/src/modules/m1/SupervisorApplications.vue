<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { supervisorApplications, reviewSupervisorApplication, applicationStatuses, supervisorResumeUrl } from './supervisors.js';

const items = ref([]), loading = ref(false), busy = ref(false), error = ref(''), notice = ref('');
const filter = ref('PENDING'), reviewing = ref(''), opinion = ref('');
const visible = computed(() => items.value.filter(item => !filter.value || item.status === filter.value));
let pending;
async function load() {
  pending?.abort(); const controller = new AbortController(); pending = controller;
  loading.value = true; error.value = '';
  try { const data = await supervisorApplications(controller.signal); if (!controller.signal.aborted) items.value = data; }
  catch (e) { if (!controller.signal.aborted) error.value = e.message; }
  finally { if (pending === controller) loading.value = false; }
}
function begin(item) { reviewing.value = item.applicationId; opinion.value = ''; error.value = ''; notice.value = ''; }
async function review(approved) {
  if (!approved && !opinion.value.trim()) { error.value = '请填写拒绝原因'; return; }
  busy.value = true; error.value = ''; notice.value = '';
  try {
    await reviewSupervisorApplication(reviewing.value, { approved, opinion: opinion.value.trim() });
    reviewing.value = ''; notice.value = approved ? '已同意申请，指导关系已生效' : '已拒绝申请'; await load();
  } catch (e) { error.value = e.message; }
  finally { busy.value = false; }
}
onMounted(load); onUnmounted(() => pending?.abort());
</script>
<template>
  <section class="supervisor-applications" aria-label="选择本人的学生申请">
    <header class="application-heading"><h2>导师申请</h2><div><label>状态<select v-model="filter" :disabled="busy"><option value="">全部申请</option><option v-for="(label, value) in applicationStatuses" :key="value" :value="value">{{ label }}</option></select></label><ActionButton :disabled="loading || busy" @click="load">刷新</ActionButton></div></header>
    <p v-if="error" class="application-error" role="alert">{{ error }}</p><p v-if="notice" class="application-notice" role="status">{{ notice }}</p>
    <p v-if="loading" class="application-empty" role="status">正在加载学生申请…</p>
    <template v-else-if="!error || items.length">
      <p v-if="!visible.length" class="application-empty">暂无{{ filter === 'PENDING' ? '待处理' : '符合条件的' }}申请</p>
      <article v-for="item in visible" :key="item.applicationId" class="application-row">
        <div class="application-heading"><div><h3>{{ item.studentName }}<span>{{ item.studentId }}</span></h3><p>{{ item.department }} · {{ item.major }}</p></div><span class="application-status">{{ applicationStatuses[item.status] }}</span></div>
        <p v-if="item.resume" class="application-message"><a :href="supervisorResumeUrl(item.applicationId)" download>下载学生简历：{{ item.resume.fileName }}</a> · {{ Math.ceil(item.resume.fileSize / 1024) }} KB</p>
        <p v-else class="application-time">既有申请未上传简历</p>
        <p v-if="item.message" class="application-message">{{ item.message }}</p><p class="application-time">申请时间：{{ item.createdAt.replace('T', ' ') }}</p>
        <template v-if="item.status !== 'PENDING'"><p class="application-message">处理意见：{{ item.opinion }}</p><p class="application-time">处理时间：{{ item.reviewedAt?.replace('T', ' ') }}</p></template>
        <form v-else-if="reviewing === item.applicationId" class="application-review" @submit.prevent="review(true)"><label>处理意见（拒绝时必填）<textarea v-model="opinion" rows="3" maxlength="1000" :disabled="busy"></textarea></label><div class="application-buttons"><ActionButton type="submit" variant="primary" :loading="busy">同意担任导师</ActionButton><ActionButton :disabled="busy" @click="review(false)">拒绝申请</ActionButton><ActionButton :disabled="busy" @click="reviewing = ''">取消</ActionButton></div></form>
        <ActionButton v-else :disabled="busy" @click="begin(item)">处理申请</ActionButton>
      </article>
    </template>
    <ActionButton v-if="error && !items.length" :disabled="loading || busy" @click="load">重新加载</ActionButton>
  </section>
</template>
<style scoped>
.application-heading { display:flex; align-items:center; justify-content:space-between; gap:20px; }
.application-heading h2 { margin:0; font-size:20px; color:var(--blue-deep); }
.application-heading > div:last-child { display:flex; align-items:center; gap:16px; }
.application-heading label { display:flex; align-items:center; gap:8px; font-size:14px; }
.application-heading select { font:inherit; padding:9px 12px; border:1px solid var(--line-strong); background:var(--white); color:var(--ink); border-radius:4px; }
.application-row { padding:24px 0; border-bottom:1px solid var(--line); }
.application-row .application-heading > div { display:block; }
.application-row h3 { font-size:17px; margin:0 0 8px; }
.application-row h3 span { margin-left:16px; font-size:14px; font-weight:400; color:var(--muted); }
.application-row .application-heading p { margin:0; color:var(--muted); font-size:14px; }
.application-status { font-size:13px; color:var(--blue-deep); background:var(--blue-soft); padding:6px 10px; white-space:nowrap; }
.application-message { white-space:pre-wrap; overflow-wrap:anywhere; line-height:1.8; max-width:72ch; }
.application-message a { color:var(--blue); }
.application-time { color:var(--muted); font-size:13px; }
.application-review { margin-top:20px; max-width:680px; }
.application-review label { display:flex; flex-direction:column; gap:8px; font-size:14px; }
.application-review textarea { font:inherit; color:var(--ink); padding:12px; border:1px solid var(--line-strong); border-radius:4px; resize:vertical; }
.application-review textarea:focus-visible, select:focus-visible { outline:2px solid var(--focus); outline-offset:3px; }
.application-buttons { display:flex; gap:12px; margin-top:16px; }
.application-error { color:var(--rust); }
.application-notice { background:var(--blue-soft); color:var(--blue-deep); padding:12px; }
.application-empty { padding:40px 0; color:var(--muted); text-align:center; }
</style>
