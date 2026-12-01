<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import AssessmentSubmissionForm from './AssessmentSubmissionForm.vue';
import AssessmentRecordDetails from './AssessmentRecordDetails.vue';
import { stages, statuses, reviewResults, editable, assessmentApi, todayInShanghai } from './assessments.js';
import './academic.css';

const props = defineProps({ stage: { type: String, required: true } });
const config = stages[props.stage], api = assessmentApi(props.stage), today = todayInShanghai();
const isStudent = computed(() => session.user?.role === 'STUDENT');
const isAdmin = computed(() => session.user?.role === 'ADMIN');
const canWrite = computed(() => isStudent.value && session.user?.permissions?.includes('ASSESSMENT_WRITE'));
const canReview = computed(() => session.user?.permissions?.includes(isAdmin.value ? 'ASSESSMENT_CONFIRM' : 'ASSESSMENT_REVIEW'));
const view = ref('records'), items = ref([]), students = ref([]), proposals = ref([]), studentId = ref('');
const selected = ref(null), linked = ref(null), editing = ref(null), opinion = ref(''), outcome = ref('PASSED'), assessedOn = ref(today), deleting = ref('');
const loading = ref(false), busy = ref(false), error = ref(''), notice = ref('');
const criteria = ref([]), checks = ref([]), committeeMembers = ref('');
const filter = ref(isStudent.value ? '' : isAdmin.value ? 'WAIT_ADMIN' : 'WAIT_TEACHER');
const visible = computed(() => items.value.filter(item => !filter.value || item.record.status === filter.value));
const reviewable = computed(() => canReview.value && selected.value?.record.status === (isAdmin.value ? 'WAIT_ADMIN' : 'WAIT_TEACHER'));
let active = true, revision = 0;
const controller = new AbortController();
onBeforeUnmount(() => { active = false; controller.abort(); });
async function load() {
  const rev = ++revision; loading.value = true; error.value = '';
  try {
    const [records, people, previous, checklist] = await Promise.all([api.list(studentId.value, controller.signal), api.students(controller.signal),
      props.stage === 'midterm' && isStudent.value ? assessmentApi('proposal').list('', controller.signal) : Promise.resolve([]),
      !isStudent.value && canReview.value ? api.criteria(controller.signal) : Promise.resolve([])]);
    if (active && revision === rev) { items.value = records; students.value = people; proposals.value = previous.filter(item => item.record.status === 'PASSED'); criteria.value = checklist; }
  } catch (e) { if (active && revision === rev) error.value = e.message; }
  finally { if (active && revision === rev) loading.value = false; }
}
onMounted(load);
function navigate(next) { view.value = next; error.value = ''; notice.value = ''; deleting.value = ''; }
function newForm(item = null) { editing.value = item; navigate('form'); }
async function saved(message) { navigate('records'); notice.value = message; await load(); }
async function detail(item) {
  busy.value = true; error.value = '';
  try {
    selected.value = await api.get(item.record.submissionId); linked.value = null; opinion.value = ''; outcome.value = 'PASSED'; assessedOn.value = today;
    checks.value = criteria.value.map(item => ({ code: item.code, result: '', comment: '' })); committeeMembers.value = ''; navigate('detail');
  }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function previousDetail() {
  if (linked.value) { linked.value = null; return; }
  busy.value = true; error.value = '';
  try { linked.value = await assessmentApi('proposal').get(selected.value.proposal.submissionId); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function remove(item) {
  busy.value = true; error.value = '';
  try { await api.remove(item.record.submissionId); deleting.value = ''; notice.value = '草稿已删除。'; await load(); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function review(decision) {
  if (!criteria.value.length || checks.value.some(item => !item.result || !item.comment.trim())) { error.value = '请逐项选择评价并填写具体意见。'; return; }
  if (['APPROVE', 'PASSED'].includes(decision) && checks.value.some(item => item.result === 'NEEDS_WORK')) { error.value = '仍有待完善项目，请退回补充或登记未通过。'; return; }
  if (!opinion.value.trim()) { error.value = '请填写综合意见。'; return; }
  if (isAdmin.value && decision !== 'RETURN' && !assessedOn.value) { error.value = '请填写考核日期。'; return; }
  if (isAdmin.value && decision !== 'RETURN' && !committeeMembers.value.trim()) { error.value = '请填写实际考核小组成员。'; return; }
  busy.value = true; error.value = ''; notice.value = '';
  try {
    selected.value = await api.review(selected.value.record.submissionId, {
      decision, opinion: opinion.value.trim(), assessedOn: isAdmin.value && decision !== 'RETURN' ? assessedOn.value : null,
      committeeMembers: isAdmin.value ? committeeMembers.value.trim() : null,
      checks: checks.value.map(item => ({ ...item, comment: item.comment.trim() })),
    }, isAdmin.value);
    notice.value = decision === 'RETURN' ? '已退回学生补充材料。' : isAdmin.value ? '考核结果已登记。' : '已送管理端登记考核结果。';
    opinion.value = ''; await load();
  } catch (e) { error.value = e.message; } finally { busy.value = false; }
}
</script>

<template>
  <div class="academic research-assessment">
    <div class="academic-heading"><h3>{{ isStudent ? '我的' + config.name : config.name + (isAdmin ? '登记' : '审阅') }}</h3><ActionButton :disabled="busy" @click="navigate(view === 'help' ? 'records' : 'help')">{{ view === 'help' ? '返回记录' : '查看说明' }}</ActionButton></div>
    <nav v-if="view !== 'help'" class="academic-tabs" :aria-label="config.name + '导航'">
      <button type="button" :class="{ active: view === 'records' || view === 'detail' }" :aria-current="['records','detail'].includes(view) ? 'page' : undefined" :disabled="busy" @click="navigate('records'); load()">{{ isStudent ? '我的记录' : '考核记录' }}</button>
      <button v-if="canWrite" type="button" :class="{ active: view === 'form' }" :aria-current="view === 'form' ? 'page' : undefined" :disabled="busy || loading" @click="newForm()">新增申报</button>
    </nav>
    <p v-if="notice && view !== 'form'" class="academic-success" role="status">{{ notice }}</p><p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <section v-if="view === 'help'" class="academic-help">
      <h3>{{ config.name }}办理说明</h3>
      <ol><li>{{ stage === 'proposal' ? '填写论文题目、报告日期、研究内容和计划，分别上传开题报告与文献总结。' : '选择本人已通过的开题记录，填写中期进展、成果和后续计划，上传中期报告。' }}</li><li>导师查阅材料并填写指导意见，通过后送管理端登记培养单位的实际考核结论。</li><li>管理端登记通过或未通过及考核日期。需要补充材料时退回，学生修改重提后再次经过导师审阅。</li></ol>
      <p>报告日期不能晚于今天；中期报告日期不能早于关联开题的考核日期。材料最多5份，每份不超过5MB，支持PDF、JPG、PNG。提交后锁定内容和材料，办理记录保留。</p>
      <h4>具体审查内容</h4>
      <p>{{ stage === 'proposal' ? '开题重点检查选题价值与目标、文献调研、研究内容与方法、可行性和进度计划。' : '中期对照已通过的开题，检查计划执行与实际进展、阶段成果、存在问题和改进方案、后续完成计划。' }} 两个阶段均检查学术规范与真实性，以及涉及的伦理、保密和实验安全事项。</p>
      <p>导师逐项填写审阅意见；管理端结合考核小组评价和答辩问答逐项登记，并核对材料与考核过程，填写小组成员、日期和综合结论。待完善项目须退回修改或登记未通过。</p>

    </section>
    <AssessmentSubmissionForm v-else-if="view === 'form'" :key="editing?.record.submissionId || 'new'" :stage="stage" :initial="editing" :proposals="proposals" @busy="busy = $event" @saved="saved" @cancel="navigate('records'); load()" />
    <section v-else-if="view === 'detail' && selected" class="academic-detail">
      <div class="academic-heading"><div><p class="academic-meta">{{ selected.studentName }} · {{ selected.record.studentId }}</p><h3>{{ selected.record.content.topicTitle }}</h3></div><span class="academic-status" :data-status="selected.record.status">{{ statuses[selected.record.status] }}</span></div>
      <section v-if="selected.proposal" class="assessment-previous">
        <h4>关联开题</h4><p>{{ selected.proposal.content.topicTitle }}</p><p class="academic-meta">{{ selected.proposal.submissionId }} · 考核通过 · {{ selected.proposal.assessedOn }}</p>
        <ActionButton :disabled="busy" @click="previousDetail">{{ linked ? '收起开题材料' : '查看开题材料' }}</ActionButton>
        <AssessmentRecordDetails v-if="linked" stage="proposal" :item="linked" />
      </section>
      <AssessmentRecordDetails :stage="stage" :item="selected" />
      <form v-if="reviewable" class="academic-review" @submit.prevent="review(isAdmin ? outcome : 'APPROVE')">
        <h4>{{ isAdmin ? '登记培养单位考核结论' : '导师审阅' }}</h4>
        <fieldset v-for="(criterion, index) in criteria" :key="criterion.code" class="assessment-check">
          <legend>{{ index + 1 }}. {{ criterion.label }}</legend>
          <p class="academic-meta">{{ criterion.hint }}</p>
          <label :for="'result-' + criterion.code">评价 *<select :id="'result-' + criterion.code" v-model="checks[index].result" required :disabled="busy"><option value="" disabled>请选择评价</option><template v-for="(label, value) in reviewResults" :key="value"><option v-if="value !== 'NOT_APPLICABLE' || criterion.allowNotApplicable" :value="value">{{ label }}</option></template></select></label>
          <label :for="'comment-' + criterion.code">{{ criterion.label }}具体意见 *<textarea :id="'comment-' + criterion.code" v-model="checks[index].comment" required maxlength="600" rows="2" :disabled="busy"></textarea></label>
        </fieldset>
        <template v-if="isAdmin"><div class="academic-grid"><label>考核结论 *<select v-model="outcome" :disabled="busy"><option value="PASSED">通过</option><option value="FAILED">未通过</option></select></label><label>考核日期 *<input v-model="assessedOn" type="date" required :min="selected.record.content.reportDate" :max="today" :disabled="busy" /></label><label class="wide">考核小组成员 *<input v-model="committeeMembers" required maxlength="500" :disabled="busy" placeholder="填写实际参加考核的成员姓名及分工" /></label></div></template>
        <label>{{ isAdmin ? '考核小组综合意见' : '导师综合意见' }} *<textarea v-model="opinion" required maxlength="2000" rows="3" :disabled="busy"></textarea></label>
        <div class="academic-actions"><ActionButton type="submit" variant="primary" :loading="busy">{{ isAdmin ? '登记考核结果' : '通过并送管理端' }}</ActionButton><ActionButton :disabled="busy" @click="review('RETURN')">退回补充</ActionButton></div>
      </form>
      <div class="academic-actions"><ActionButton v-if="canWrite && editable(selected.record)" :disabled="busy" variant="primary" @click="newForm(selected)">编辑申报</ActionButton><ActionButton :disabled="busy" @click="navigate('records')">返回记录</ActionButton></div>
    </section>
    <section v-else>
      <div class="academic-filters"><label>状态<select v-model="filter"><option value="">全部状态</option><option v-for="(label, value) in statuses" :key="value" :value="value">{{ label }}</option></select></label><label v-if="!isStudent">学生<select v-model="studentId" :disabled="loading || busy" @change="load()"><option value="">全部学生</option><option v-for="student in students" :key="student.studentId" :value="student.studentId">{{ student.studentName }} · {{ student.studentId }}</option></select></label><ActionButton :disabled="loading || busy" @click="load">刷新</ActionButton></div>
      <p v-if="loading" class="academic-empty" role="status">正在加载考核记录…</p>
      <div v-else-if="!visible.length" class="academic-empty"><h4>{{ error ? '暂时无法加载' : '暂无符合条件的考核申报' }}</h4><ActionButton v-if="canWrite" @click="newForm()">新增申报</ActionButton></div>
      <template v-else><p class="academic-meta">共 {{ visible.length }} 项</p><article v-for="item in visible" :key="item.record.submissionId" class="academic-record"><div class="academic-record-main"><div><p class="academic-meta">报告日期 {{ item.record.content.reportDate }}<template v-if="!isStudent"> · {{ item.studentName }}</template></p><h4>{{ item.record.content.topicTitle }}</h4><span class="academic-status" :data-status="item.record.status">{{ statuses[item.record.status] }}</span></div><div class="academic-actions"><ActionButton :disabled="busy" @click="detail(item)">{{ !isStudent && item.record.status === (isAdmin ? 'WAIT_ADMIN' : 'WAIT_TEACHER') ? '办理' : '详情' }}</ActionButton><ActionButton v-if="canWrite && editable(item.record)" :disabled="busy" @click="newForm(item)">编辑</ActionButton><ActionButton v-if="canWrite && item.record.status === 'DRAFT'" :disabled="busy" @click="deleting = deleting === item.record.submissionId ? '' : item.record.submissionId">删除</ActionButton></div></div><div v-if="deleting === item.record.submissionId" class="academic-delete"><p>确认删除这份草稿及材料？</p><div class="academic-actions"><ActionButton :loading="busy" @click="remove(item)">确认删除</ActionButton><ActionButton :disabled="busy" @click="deleting = ''">取消</ActionButton></div></div></article></template>
    </section>
  </div>
</template>

<style scoped>
.assessment-previous { margin:24px 0; padding:20px 0; border-block:1px solid var(--line); }
.assessment-previous > p { margin:10px 0; }
.research-assessment .academic-status[data-status=PASSED] { color:var(--blue-deep); background:var(--blue-soft); }
.research-assessment .academic-status[data-status=FAILED] { color:var(--rust); }
.academic .assessment-check { padding:16px 0 4px; margin:0 0 16px; border-bottom:1px solid var(--line); }
.assessment-check legend { font-weight:600; font-size:15px; }
.assessment-check select { max-width:240px; }
.assessment-check .academic-meta { line-height:1.8; margin-bottom:12px; }
</style>
