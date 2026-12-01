<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import PracticeSubmissionForm from './PracticeSubmissionForm.vue';
import { statuses, materialKinds, actions, editable, practiceStudents, listPractices, getPractice, deletePractice, reviewPractice, downloadPracticeMaterial } from './practice.js';
import './academic.css';

const isStudent = computed(() => session.user?.role === 'STUDENT');
const isAdmin = computed(() => session.user?.role === 'ADMIN');
const canWrite = computed(() => isStudent.value && session.user?.permissions?.includes('PRACTICE_WRITE'));
const canReview = computed(() => session.user?.permissions?.includes(isAdmin.value ? 'PRACTICE_CONFIRM' : 'PRACTICE_REVIEW'));
const view = ref('records'), items = ref([]), students = ref([]), studentId = ref('');
const selected = ref(null), editing = ref(null), opinion = ref(''), outcome = ref('PASSED'), deleting = ref('');
const loading = ref(false), busy = ref(false), error = ref(''), notice = ref('');
const filter = ref(isStudent.value ? '' : isAdmin.value ? 'WAIT_ADMIN' : 'WAIT_TEACHER');
const visible = computed(() => items.value.filter(item => !filter.value || item.record.status === filter.value));
const reviewable = computed(() => canReview.value && selected.value?.record.status === (isAdmin.value ? 'WAIT_ADMIN' : 'WAIT_TEACHER'));
let active = true, revision = 0;
const controller = new AbortController();
onBeforeUnmount(() => { active = false; controller.abort(); });
async function load() {
  const rev = ++revision; loading.value = true; error.value = '';
  try {
    const [records, people] = await Promise.all([listPractices(studentId.value, controller.signal), practiceStudents(controller.signal)]);
    if (active && revision === rev) { items.value = records; students.value = people; }
  } catch (e) { if (active && revision === rev) error.value = e.message; }
  finally { if (active && revision === rev) loading.value = false; }
}
onMounted(load);
function navigate(next) { view.value = next; error.value = ''; notice.value = ''; deleting.value = ''; }
function newForm(item = null) { editing.value = item; navigate('form'); }
async function saved(message) { navigate('records'); notice.value = message; await load(); }
async function detail(item) {
  busy.value = true; error.value = '';
  try { selected.value = await getPractice(item.record.submissionId); opinion.value = ''; outcome.value = 'PASSED'; navigate('detail'); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function remove(item) {
  busy.value = true; error.value = '';
  try { await deletePractice(item.record.submissionId); deleting.value = ''; notice.value = '草稿已删除。'; await load(); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function review(decision) {
  if (!opinion.value.trim()) { error.value = '请填写办理意见。'; return; }
  busy.value = true; error.value = ''; notice.value = '';
  try {
    selected.value = await reviewPractice(selected.value.record.submissionId, { decision, opinion: opinion.value.trim() }, isAdmin.value);
    notice.value = decision === 'RETURN' ? '已退回学生补充材料。' : isAdmin.value ? '考核结果已登记。' : '已送管理端登记考核结果。';
    opinion.value = ''; await load();
  } catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function download(material) { try { await downloadPracticeMaterial(material); } catch (e) { error.value = e.message; } }
</script>

<template>
  <div class="academic practice">
    <div class="academic-heading"><h3>{{ isStudent ? '我的专业实践' : isAdmin ? '实践考核登记' : '专业实践审核' }}</h3><ActionButton :disabled="busy" @click="navigate(view === 'help' ? 'records' : 'help')">{{ view === 'help' ? '返回记录' : '查看说明' }}</ActionButton></div>
    <nav v-if="view !== 'help'" class="academic-tabs" aria-label="专业实践导航">
      <button type="button" :class="{ active: view === 'records' || view === 'detail' }" :aria-current="['records','detail'].includes(view) ? 'page' : undefined" :disabled="busy" @click="navigate('records'); load()">{{ isStudent ? '我的记录' : '实践记录' }}</button>
      <button v-if="canWrite" type="button" :class="{ active: view === 'form' }" :aria-current="view === 'form' ? 'page' : undefined" :disabled="busy" @click="newForm()">新增申报</button>
    </nav>
    <p v-if="notice && view !== 'form'" class="academic-success" role="status">{{ notice }}</p><p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <section v-if="view === 'help'" class="academic-help">
      <h3>专业实践办理说明</h3>
      <ol><li>填写实践主题、分段实践单位、岗位、起止日期、工作内容和实践总结。</li><li>分别上传实践报告与实践证明，提交导师审核；导师通过后送管理端登记培养单位的整体考核结论。</li><li>材料需要补充时退回修改，重新提交后再次经过导师审核。考核结论分为通过与未通过，可在详情查阅全部办理记录。</li></ol>
      <p>每份申报最多20段实践，各段日期不能重叠。起止日期均计入实践天数；多段实践合并提交、整体考核。材料合计最多5份，每份不超过5MB，支持PDF、JPG、PNG。</p>
    </section>
    <PracticeSubmissionForm v-else-if="view === 'form'" :key="editing?.record.submissionId || 'new'" :initial="editing" @busy="busy = $event" @saved="saved" @cancel="navigate('records'); load()" />
    <section v-else-if="view === 'detail' && selected" class="academic-detail">
      <div class="academic-heading"><div><p class="academic-meta">{{ selected.studentName }} · {{ selected.record.studentId }}</p><h3>{{ selected.record.content.title }}</h3></div><span class="academic-status" :data-status="selected.record.status">{{ statuses[selected.record.status] }}</span></div>
      <dl class="academic-facts"><div><dt>申报编号</dt><dd>{{ selected.record.submissionId }}</dd></div><div><dt>实践合计</dt><dd>{{ selected.record.content.segments.length }} 段 · {{ selected.totalDays }} 天</dd></div></dl>
      <section v-for="(segment, index) in selected.record.content.segments" :key="index" class="practice-detail-segment"><h4>第 {{ index + 1 }} 段 · {{ segment.organization }}</h4><p class="academic-meta">{{ segment.position }} · {{ segment.startDate }} 至 {{ segment.endDate }}</p><p class="academic-summary">{{ segment.workContent }}</p></section>
      <h4>实践总结</h4><p class="academic-summary">{{ selected.record.content.summary }}</p>
      <section class="academic-materials"><h4>实践材料</h4><ul v-if="selected.materials.length" class="material-list"><li v-for="material in selected.materials" :key="material.materialId"><button type="button" class="text-button" @click="download(material)">{{ material.fileName }}</button><span class="academic-meta">{{ materialKinds[material.kind] }} · {{ Math.ceil(material.fileSize / 1024) }} KB</span></li></ul><p v-else class="academic-meta">尚未上传材料</p></section>
      <section v-if="selected.reviews.length" class="academic-history"><h4>办理记录</h4><ol><li v-for="record in selected.reviews" :key="record.reviewId"><div><strong>{{ actions[record.actionCode] }}</strong><span class="academic-meta">{{ record.actorId }} · {{ record.createdAt.replace('T', ' ') }}</span></div><p>{{ record.opinion }}</p></li></ol></section>
      <form v-if="reviewable" class="academic-review" @submit.prevent="review(isAdmin ? outcome : 'APPROVE')">
        <h4>{{ isAdmin ? '登记培养单位考核结论' : '导师审核' }}</h4>
        <label v-if="isAdmin">考核结论 *<select v-model="outcome" :disabled="busy"><option value="PASSED">通过</option><option value="FAILED">未通过</option></select></label>
        <label>办理意见 *<textarea v-model="opinion" required maxlength="2000" rows="3" :disabled="busy"></textarea></label>
        <div class="academic-actions"><ActionButton type="submit" variant="primary" :loading="busy">{{ isAdmin ? '登记考核结果' : '通过并送管理端' }}</ActionButton><ActionButton :disabled="busy" @click="review('RETURN')">退回补充</ActionButton></div>
      </form>
      <div class="academic-actions"><ActionButton v-if="canWrite && editable(selected.record)" :disabled="busy" variant="primary" @click="newForm(selected)">编辑申报</ActionButton><ActionButton :disabled="busy" @click="navigate('records')">返回记录</ActionButton></div>
    </section>
    <section v-else>
      <div class="academic-filters"><label>状态<select v-model="filter"><option value="">全部状态</option><option v-for="(label, value) in statuses" :key="value" :value="value">{{ label }}</option></select></label><label v-if="!isStudent">学生<select v-model="studentId" :disabled="loading || busy" @change="load()"><option value="">全部学生</option><option v-for="student in students" :key="student.studentId" :value="student.studentId">{{ student.studentName }} · {{ student.studentId }}</option></select></label><ActionButton :disabled="loading || busy" @click="load">刷新</ActionButton></div>
      <p v-if="loading" class="academic-empty" role="status">正在加载实践记录…</p>
      <div v-else-if="!visible.length" class="academic-empty"><h4>{{ error ? '暂时无法加载' : '暂无符合条件的实践申报' }}</h4><ActionButton v-if="canWrite" @click="newForm()">新增申报</ActionButton></div>
      <template v-else><p class="academic-meta">共 {{ visible.length }} 项</p><article v-for="item in visible" :key="item.record.submissionId" class="academic-record"><div class="academic-record-main"><div><p class="academic-meta">{{ item.record.content.segments.length }} 段 · {{ item.totalDays }} 天<template v-if="!isStudent"> · {{ item.studentName }}</template></p><h4>{{ item.record.content.title }}</h4><span class="academic-status" :data-status="item.record.status">{{ statuses[item.record.status] }}</span></div><div class="academic-actions"><ActionButton :disabled="busy" @click="detail(item)">{{ !isStudent && item.record.status === (isAdmin ? 'WAIT_ADMIN' : 'WAIT_TEACHER') ? '办理' : '详情' }}</ActionButton><ActionButton v-if="canWrite && editable(item.record)" :disabled="busy" @click="newForm(item)">编辑</ActionButton><ActionButton v-if="canWrite && item.record.status === 'DRAFT'" :disabled="busy" @click="deleting = deleting === item.record.submissionId ? '' : item.record.submissionId">删除</ActionButton></div></div><div v-if="deleting === item.record.submissionId" class="academic-delete"><p>确认删除这份草稿及材料？</p><div class="academic-actions"><ActionButton :loading="busy" @click="remove(item)">确认删除</ActionButton><ActionButton :disabled="busy" @click="deleting = ''">取消</ActionButton></div></div></article></template>
    </section>
  </div>
</template>

<style scoped>
.practice-detail-segment { margin:24px 0; }
.practice .academic-status[data-status=PASSED] { color:var(--blue-deep); background:var(--blue-soft); }
.practice .academic-status[data-status=FAILED] { color:var(--rust); }
</style>
