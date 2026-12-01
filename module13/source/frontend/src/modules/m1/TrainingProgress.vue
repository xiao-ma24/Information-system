<script setup>
import { computed, onMounted, onBeforeUnmount, reactive, ref } from 'vue';
import { session } from '../../auth/session.js';
import { moduleApiPath } from '../../api/deployment.js';
import ActionButton from '../../components/ActionButton.vue';
import { progressBase, progressEvents, progressLabels as labels, progressStudents, progressOverview, progressDetail, progressSummary, progressPost, courseLines, completion } from './progress.js';
import './academic.css';
import './training-plans.css';

const progressDownloadBase = moduleApiPath(progressBase);
const people = ref([]), studentId = ref(''), overview = ref(null), detail = ref(null), summary = ref(null);
const busy = ref(false), error = ref(''), notice = ref(''), tab = ref('overview');
const reason = ref(''), opinion = ref(''), reviews = reactive({}), actions = reactive({});
const evidence = reactive({ source: '', asOf: new Date().toLocaleDateString('en-CA', { timeZone: 'Asia/Shanghai' }), coverage: 'PARTIAL', demonstration: false, lines: '' });
const rule = reactive({ source: '', minimumActivities: 1, minimumForeignActivities: 0, demonstration: false });
const role = computed(() => session.user?.role);
const allowed = permission => session.user?.permissions?.includes(permission);
const admin = computed(() => role.value === 'ADMIN' && allowed('PROGRESS_CHECK'));
const teacher = computed(() => role.value === 'TEACHER' && allowed('PROGRESS_GUIDE'));
const student = computed(() => role.value === 'STUDENT');
const record = computed(() => detail.value?.record);
const canCorrect = computed(() => detail.value?.latest && ['INCOMPLETE', 'UNKNOWN'].includes(record.value?.status));
const currentCompletion = computed(() => completion(overview.value?.aggregate.items || []));
let alive = true;
onBeforeUnmount(() => { alive = false; });
async function run(work) {
  if (busy.value) return;
  busy.value = true; error.value = ''; notice.value = '';
  try { await work(); } catch (e) { if (alive) error.value = e.message; }
  finally { if (alive) busy.value = false; }
}
async function refresh() {
  if (!studentId.value) return;
  const result = await progressOverview(studentId.value); if (!alive) return;
  overview.value = result;
  const previous = result.evidence?.content;
  if (previous) Object.assign(evidence, { ...previous, lines: previous.courses.map(c => `${c.code} ${c.result}`).join('\n') });
  else Object.assign(evidence, { source: '', coverage: 'PARTIAL', demonstration: false, lines: '' });
  const requirement = result.rules[0]?.definition;
  if (requirement) Object.assign(rule, requirement);
  else Object.assign(rule, { source: '', minimumActivities: 1, minimumForeignActivities: 0, demonstration: false });
}
async function switchStudent() { detail.value = null; summary.value = null; tab.value = 'overview'; await run(refresh); }
onMounted(() => run(async () => { people.value = await progressStudents(); if (people.value.length) { studentId.value = people.value[0].studentId; await refresh(); } }));
async function open(id) {
  const value = await progressDetail(id); if (!alive) return;
  detail.value = value; summary.value = null; opinion.value = '';
  Object.keys(reviews).forEach(key => delete reviews[key]);
  value.record.snapshot.items.forEach(i => { reviews[i.code] = { checked: false, opinion: '' }; });
  Object.keys(actions).forEach(key => delete actions[key]);
  tab.value = 'detail';
}
async function create() { await run(async () => {
  const value = await progressPost(`/students/${studentId.value}/checks`, { expectedVersion: overview.value.checks[0]?.version || 0, reason: reason.value });
  await refresh(); await open(value.record.checkId); reason.value = ''; notice.value = '已汇集来源记录，请逐项核对。';
}); }
async function publish() { await run(async () => {
  if (record.value.snapshot.items.some(i => !reviews[i.code].checked || !reviews[i.code].opinion.trim())) throw new Error('请逐项勾选并填写核对意见。');
  detail.value = await progressPost(`/checks/${record.value.checkId}/publish`, { revision: record.value.revision, opinion: opinion.value, items: record.value.snapshot.items.map(i => ({ code: i.code, opinion: reviews[i.code].opinion })) });
  await refresh(); notice.value = '核对结果已发布，可发送摘要至学位管理。';
}); }
async function saveEvidence() { await run(async () => {
  await progressPost(`/students/${studentId.value}/course-evidence`, { source: evidence.source, asOf: evidence.asOf, coverage: evidence.coverage, demonstration: evidence.demonstration, courses: courseLines(evidence.lines) });
  await refresh(); notice.value = '成绩来源已登记；请建立新的核对版本。';
}); }
async function saveRule() { await run(async () => {
  await progressPost(`/students/${studentId.value}/rules`, { schemeId: overview.value.aggregate.schemeId, source: rule.source, minimumActivities: rule.minimumActivities, minimumForeignActivities: rule.minimumForeignActivities, demonstration: rule.demonstration });
  await refresh(); notice.value = '活动要求新版本已登记；请重新核对。';
}); }
async function act(c, action) { await run(async () => {
  detail.value = await progressPost(`/checks/${record.value.checkId}/corrections/${c.correctionId}/${action}`, { revision: c.revision, opinion: actions[c.correctionId] || '' });
  notice.value = action === 'accept' ? '材料已接收。请核实或更新原业务记录，再建立复核版本；接收材料不直接消除缺项。' : '办理意见已保存。';
}); }
async function sendDegree() { await run(async () => {
  const receipt = await progressPost(`/checks/${record.value.checkId}/send-degree`, { revision: record.value.revision });
  detail.value = await progressDetail(record.value.checkId);
  notice.value = `培养摘要已送达学位管理，送达时间：${receipt.sentAt.replace('T', ' ')}。`;
}); }
async function exportSummary() { await run(async () => { summary.value = await progressSummary(record.value.checkId); }); }
function downloadSummary() {
  const blob = new Blob([JSON.stringify(summary.value, null, 2)], { type: 'application/json;charset=utf-8' });
  const url = URL.createObjectURL(blob), a = document.createElement('a'); a.href = url; a.download = `${record.value.checkId}-培养摘要.json`; a.click(); URL.revokeObjectURL(url);
}
</script>

<template>
  <div class="academic training-plans training-progress">
    <div class="academic-heading"><div><h3>{{ admin ? '培养进程核对' : teacher ? '指导学生培养进程' : '我的培养进程' }}</h3><p class="progress-muted">查看课程与培养环节的当前完成情况。</p></div></div>
    <p v-if="error" class="academic-error" role="alert">{{ error }}</p><p v-if="notice" class="academic-success" role="status">{{ notice }}</p>
    <div class="progress-student"><label>{{ student ? '学生' : '选择学生' }} <select v-model="studentId" :disabled="busy" @change="switchStudent"><option v-for="s in people" :key="s.studentId" :value="s.studentId">{{ s.studentName }} · {{ s.studentId }}</option></select></label><ActionButton v-if="student" :disabled="busy || !studentId" @click="run(refresh)">刷新培养情况</ActionButton></div>
    <p v-if="!people.length && !busy" class="academic-empty">暂无授权范围内的学生。</p>
    <template v-if="overview">
      <nav v-if="!student" class="academic-tabs" aria-label="培养核对导航"><button :disabled="busy" :class="{ active: tab === 'overview' }" @click="tab = 'overview'; run(refresh)">当前培养情况</button><button :disabled="busy" :class="{ active: tab === 'history' }" @click="tab = 'history'; run(refresh)">历次核对</button><button v-if="admin" :disabled="busy" :class="{ active: tab === 'sources' }" @click="tab = 'sources'">成绩与要求登记</button><button :disabled="busy" :class="{ active: tab === 'help' }" @click="tab = 'help'">办理说明</button></nav>
      <section v-if="!student && tab === 'help'" class="academic-help"><h3>培养进程核对</h3><ol><li>汇集已备案计划、实际课程结果及培养环节结论。</li><li>管理端逐项核对并发布当前培养完成情况。</li><li>发送培养摘要至学位管理，由学位管理审核是否满足进入毕业及答辩流程的条件。</li></ol><p>来源变化后需重新核对并发送新摘要。培养核对完成情况不直接代替学位管理的资格审核结论。</p></section>
      <section v-else-if="tab === 'sources' && admin">

        <form class="academic-form" @submit.prevent="saveEvidence"><h3>课程结果登记</h3><label>成绩证明编号 *<textarea v-model="evidence.source" required maxlength="1000" :disabled="busy" /></label><div class="academic-form-grid"><label>数据截至日期 *<input v-model="evidence.asOf" type="date" required :disabled="busy" /></label><label>覆盖情况<select v-model="evidence.coverage" :disabled="busy"><option value="COMPLETE">清单已完整覆盖（遗漏课程视为尚无通过记录）</option><option value="PARTIAL">部分数据，学分总数待核实</option><option value="UNAVAILABLE">来源不可用</option></select></label></div><label>课程代码及结果（每行一门）<textarea v-model="evidence.lines" rows="7" :disabled="busy" placeholder="填写课程代码及 PASSED、FAILED 或 PENDING，每行一门" /></label><ActionButton type="submit" variant="primary" :disabled="busy || !overview.aggregate.planId">登记来源新版本</ActionButton></form>
        <form class="academic-form progress-section" @submit.prevent="saveRule"><h3>本方案学术活动核对要求</h3><p>方案：{{ overview.aggregate.schemeVersion || '尚无已备案方案' }}。每次登记形成新版本并影响本方案学生的后续核对。</p><label>要求文件编号 *<textarea v-model="rule.source" required maxlength="1000" :disabled="busy" /></label><div class="academic-form-grid"><label>最低已认定活动次数 *<input v-model.number="rule.minimumActivities" type="number" min="1" max="100" required :disabled="busy" /></label><label>其中最低外语活动次数 *<input v-model.number="rule.minimumForeignActivities" type="number" min="0" :max="rule.minimumActivities" required :disabled="busy" /></label></div><ActionButton type="submit" variant="primary" :disabled="busy || !overview.aggregate.schemeId">登记要求新版本</ActionButton></form>
      </section>
      <section v-else-if="!student && tab === 'history'">
        <p v-if="!overview.checks.length" class="academic-empty">暂无核对记录，由管理端汇集后开始办理。</p><div v-for="c in overview.checks" :key="c.checkId" class="progress-history"><div><strong>第 {{ c.version }} 次核对 · {{ labels[c.status] }}</strong><p>{{ c.checkId }} · {{ c.createdAt.replace('T', ' ') }}</p></div><ActionButton :disabled="busy" @click="run(() => open(c.checkId))">查看核对</ActionButton></div>
      </section>
      <section v-else-if="!student && tab === 'detail' && record">
        <div class="academic-heading"><div><h3>第 {{ record.version }} 次核对 · {{ labels[record.status] }}</h3><p>{{ record.checkId }}</p></div><ActionButton :disabled="busy" @click="exportSummary">生成培养摘要</ActionButton></div>
        <p v-if="detail.stale || !detail.latest" class="progress-callout">{{ !detail.latest ? '这是历史核对版本。' : '' }}{{ detail.stale ? '来源或要求已变化，需管理端重新汇集核对。' : '' }} 摘要将标记为需复核。</p>
        <p>方案版本：{{ record.snapshot.schemeVersion || '待确定' }}</p>
        <form @submit.prevent="publish"><div class="plan-table-wrap"><table class="plan-table"><caption>核对项目</caption><thead><tr><th>项目</th><th>完成情况与记录</th><th v-if="admin && record.status === 'DRAFT' && detail.latest">人工核对</th><th v-else>核对意见</th></tr></thead><tbody><tr v-for="i in record.snapshot.items" :key="i.code"><td>{{ i.name }}<small>{{ i.code }}</small></td><td><span :class="['progress-status', i.status.toLowerCase()]">{{ labels[i.status] }}</span><p>{{ i.detail }}</p><small v-for="e in i.evidence" :key="e">{{ e }}</small></td><td v-if="admin && record.status === 'DRAFT' && detail.latest"><label class="plan-check"><input v-model="reviews[i.code].checked" type="checkbox" :disabled="busy || detail.stale" />已核对</label><input v-model="reviews[i.code].opinion" :aria-label="`${i.name}核对意见`" placeholder="填写本项核对意见" maxlength="1000" required :disabled="busy || detail.stale" /></td><td v-else>{{ record.review?.items.find(r => r.code === i.code)?.opinion || '尚未核对' }}</td></tr></tbody></table></div><div v-if="admin && record.status === 'DRAFT' && detail.latest" class="academic-form"><label>总体核对意见 *<textarea v-model="opinion" required maxlength="2000" :disabled="busy || detail.stale" /></label><ActionButton type="submit" variant="primary" :disabled="busy || detail.stale">发布核对结果</ActionButton></div></form>
        <section v-if="admin && record.status !== 'DRAFT'" class="progress-summary"><h3>发送培养摘要</h3><p v-if="detail.handoff">已送达学位管理 · {{ detail.handoff.sentAt.replace('T', ' ') }} · {{ detail.handoff.checkId }}</p><p v-else>将本次核对的完成情况、缺项及核对意见送至学位管理，供后续资格审核参考。</p><ActionButton variant="primary" :disabled="busy || detail.stale || !detail.latest || !!detail.handoff" @click="sendDegree">{{ detail.handoff ? '本次摘要已送达' : '发送摘要至学位管理' }}</ActionButton></section>
        <section v-if="summary" class="progress-summary"><h3>培养情况摘要 · {{ labels[summary.status] }}</h3><p>已取得学分：{{ summary.earnedCredits ?? '未知' }}；学位课学分：{{ summary.earnedDegreeCredits ?? '未知' }}；问题 {{ summary.issues.length }} 项。</p><p>{{ summary.scope }}</p><ActionButton @click="downloadSummary">下载摘要 JSON</ActionButton></section>
        <section v-if="detail.corrections.length" class="progress-section"><h3>已有补正记录</h3><p>接收材料后需核实原记录并重新核对，补正说明本身不能代替成绩或考核结论。</p>
        <article v-for="entry in detail.corrections" :key="entry.record.correctionId" class="progress-correction"><h4>{{ record.snapshot.items.find(i => i.code === entry.record.itemCode)?.name || entry.record.itemCode }} · {{ entry.record.status === 'DRAFT' ? '补正草稿' : labels[entry.record.status] }}</h4><p>{{ entry.record.explanation }}</p><ul v-if="entry.materials.length"><li v-for="m in entry.materials" :key="m.materialId"><a :href="`${progressDownloadBase}/checks/${record.checkId}/corrections/${entry.record.correctionId}/materials/${m.materialId}`" download>{{ m.fileName }}</a> · {{ Math.ceil(m.fileSize / 1024) }} KB</li></ul><div v-if="canCorrect && (teacher || admin) && entry.record.status === 'SUBMITTED'" class="academic-form"><label>办理意见 *<textarea v-model="actions[entry.record.correctionId]" maxlength="4000" :disabled="busy" /></label><div class="academic-actions"><ActionButton v-if="teacher" :disabled="busy || !actions[entry.record.correctionId]?.trim()" @click="act(entry.record, 'guide')">保存导师指导意见</ActionButton><template v-if="admin"><ActionButton :disabled="busy || !actions[entry.record.correctionId]?.trim()" @click="act(entry.record, 'accept')">接收补正材料</ActionButton><ActionButton :disabled="busy || !actions[entry.record.correctionId]?.trim()" @click="act(entry.record, 'return')">退回重新补正</ActionButton></template></div></div></article>
        </section>
        <details class="progress-section"><summary>办理历史（{{ detail.events.length }}）</summary><div v-for="(e, index) in detail.events" :key="index" class="progress-event"><strong>{{ progressEvents[e.action] || e.action }} · {{ e.actor }} · {{ { ADMIN: '管理端', TEACHER: '导师', STUDENT: '学生' }[e.role] || e.role }}</strong><p>{{ e.opinion }}</p><small>{{ e.createdAt.replace('T', ' ') }}</small></div></details>
      </section>
      <section v-else-if="tab === 'overview'">
        <div class="progress-callout" role="status"><strong>当前培养情况：{{ labels[currentCompletion.status] }}</strong><p>已完成 {{ currentCompletion.completed }} 项 · 未完成 {{ currentCompletion.missing }} 项 · 待核实 {{ currentCompletion.unknown }} 项</p></div>
        <div class="plan-credits"><span>已取得总学分：{{ overview.aggregate.earnedCredits ?? '待核实' }}</span><span>学位课学分：{{ overview.aggregate.earnedDegreeCredits ?? '待核实' }}</span><span>有效计划：{{ overview.aggregate.planId || '尚未备案' }}</span></div>
        <div class="plan-table-wrap"><table class="plan-table"><caption>当前培养完成情况</caption><thead><tr><th>培养项目</th><th>来源状态</th><th>说明</th></tr></thead><tbody><tr v-for="i in overview.aggregate.items" :key="i.code"><td>{{ i.name }}<small>{{ i.code.startsWith('COURSE:') ? `课程代码：${i.code.slice(7)}` : '' }}</small></td><td><span :class="['progress-status', i.status.toLowerCase()]">{{ labels[i.status] }}</span></td><td>{{ i.detail }}</td></tr></tbody></table></div>
        <form v-if="admin" class="academic-form" @submit.prevent="create"><label>本次核对说明 *<textarea v-model="reason" required maxlength="2000" :disabled="busy" /></label><ActionButton type="submit" variant="primary" :disabled="busy">{{ overview.checks.length ? '重新核对培养进程' : '核对培养进程' }}</ActionButton></form>
        <div v-if="!student && overview.checks.length" class="progress-section"><ActionButton :disabled="busy" @click="run(() => open(overview.checks[0].checkId))">查看最新核对并发送摘要</ActionButton></div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.progress-muted { color:var(--muted); margin-top:8px; line-height:1.7; }
.progress-student { display:flex; align-items:center; gap:16px; margin:24px 0; flex-wrap:wrap; }
.progress-student select { min-width:240px; padding:10px; border:1px solid var(--line); background:var(--surface,#fff); }
.progress-section { margin-top:32px; border-top:1px solid var(--line); padding-top:24px; }
.progress-callout,.progress-summary { padding:18px 20px; background:var(--blue-soft); line-height:1.8; margin:20px 0; }
.progress-status { white-space:nowrap; font-size:13px; padding:4px 8px; background:#f3eee4; color:#76551e; }
.progress-status.satisfied { background:#e9f3ed; color:#2a6142; }
.progress-status.failed { background:#fae9e5; color:#963e2d; }
.progress-history { display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:16px; padding:24px 0; border-bottom:1px solid var(--line); }
.progress-correction { padding:22px; border:1px solid var(--line); margin:20px 0; line-height:1.8; }
.progress-correction p,.progress-event p { white-space:pre-wrap; overflow-wrap:anywhere; }
.progress-event { padding:18px 0; border-bottom:1px solid var(--line); }
.plan-table td { min-width:130px; } .plan-table td:nth-child(2) { min-width:230px; }
.plan-table input:not([type=checkbox]) { width:100%; min-width:180px; padding:10px; border:1px solid var(--line); margin-top:8px; }
@media(max-width:640px) { .progress-correction { padding:14px; } .progress-student select { width:100%; min-width:0; } }
</style>
