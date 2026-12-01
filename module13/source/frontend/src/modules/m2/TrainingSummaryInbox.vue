<script setup>
import { computed, onMounted, ref } from 'vue';
import { request } from '../../api/request.js';
import { progressLabels as labels } from '../m1/progress.js';
const props = defineProps({ studentId: { type: String, default: '' } });
const rows = ref([]), busy = ref(false), error = ref('');
const visible = computed(() => rows.value.filter(row => !props.studentId || row.receipt.studentId === props.studentId));
async function load() {
  if (busy.value) return;
  busy.value = true; error.value = '';
  try { rows.value = await request('/api/m2/training-summaries'); }
  catch (e) { error.value = e.message; }
  finally { busy.value = false; }
}
onMounted(load);
</script>

<template>
  <section class="training-inbox" :aria-busy="busy" aria-label="培养摘要收件">
    <header><h3>培养摘要收件</h3><button :disabled="busy" @click="load">刷新培养摘要</button></header>
    <p>查看培养管理送达的完成情况，结合其他材料审核是否满足进入毕业及答辩流程的条件。</p>
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-else-if="busy">正在读取培养摘要…</p>
    <p v-else-if="!visible.length">尚未收到{{ studentId ? '该学生的' : '' }}培养摘要。</p>
    <details v-for="row in visible" :key="row.receipt.checkId">
      <summary>{{ row.receipt.summary.snapshot.studentName }} · {{ row.receipt.studentId }} · 第 {{ row.receipt.summary.version }} 次核对 · {{ row.stale ? '需重新核对' : labels[row.receipt.summary.status] }}</summary>
      <p>送达时间：{{ row.receipt.sentAt.replace('T', ' ') }} · 核对编号：{{ row.receipt.checkId }}</p>
      <p v-if="row.stale" class="stale" role="status">来源已变化或已有新核对版本。请培养管理重新核对并发送新摘要，本份保留为历史材料。</p>
      <p>已取得总学分：{{ row.receipt.summary.snapshot.earnedCredits ?? '待核实' }}；学位课学分：{{ row.receipt.summary.snapshot.earnedDegreeCredits ?? '待核实' }}；方案版本：{{ row.receipt.summary.snapshot.schemeVersion || '待确定' }}</p>
      <table><caption>送达时培养完成情况</caption><thead><tr><th>培养项目</th><th>状态</th><th>完成情况</th></tr></thead><tbody><tr v-for="item in row.receipt.summary.snapshot.items" :key="item.code"><td>{{ item.name }}</td><td>{{ labels[item.status] }}</td><td>{{ item.detail }}</td></tr></tbody></table>
      <p>培养核对意见：{{ row.receipt.summary.review.opinion }}</p>
      <p>{{ row.receipt.summary.scope }}</p>
    </details>
  </section>
</template>

<style scoped>
.training-inbox { border:1px solid var(--line); padding:20px; margin:16px 0 28px; line-height:1.7; overflow-x:auto; }
header { display:flex; gap:16px; align-items:center; justify-content:space-between; flex-wrap:wrap; }
h3 { margin:0; }
details { border-top:1px solid var(--line); padding:16px 0; }
summary { cursor:pointer; font-weight:600; }
table { width:100%; text-align:left; border-collapse:collapse; }
th,td { padding:10px; border-bottom:1px solid var(--line); }
caption { text-align:left; font-weight:600; }
.stale { color:#963e2d; }
</style>
