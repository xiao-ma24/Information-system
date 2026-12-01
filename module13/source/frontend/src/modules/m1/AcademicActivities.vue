<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import AcademicSubmissionForm from './AcademicSubmissionForm.vue';
import AcademicRequirements from './AcademicRequirements.vue';
import { activityStudents } from './api.js';
import { categories, statuses, types, roles, languages, publications, editable, listSubmissions, getSubmission, deleteSubmission, reviewSubmission, downloadMaterial } from './academic.js';
import './academic.css';
const isStudent = computed(() => session.user?.role === 'STUDENT');
const isAdmin = computed(() => session.user?.role === 'ADMIN');
const canWrite = computed(() => isStudent.value && session.user?.permissions?.includes('ACADEMIC_ACTIVITY_WRITE'));
const canReview = computed(() => session.user?.permissions?.includes(isAdmin.value ? 'ACADEMIC_ACTIVITY_CONFIRM' : 'ACADEMIC_ACTIVITY_REVIEW'));
const view = ref('records'), items = ref([]), students = ref([]), studentId = ref('');
const loading = ref(false), busy = ref(false), error = ref(''), notice = ref('');
const selected = ref(null), editing = ref(null), opinion = ref(''), recognized = ref(true), deleting = ref('');
const filter = ref(isStudent.value ? '' : isAdmin.value ? 'WAIT_ADMIN' : 'WAIT_TEACHER');
const visible = computed(() => items.value.filter(x => !filter.value || x.record.status === filter.value));
const confirmedCount = computed(() => items.value.filter(x => x.record.status === 'CONFIRMED' && x.record.recognizedActivity).length);
const pendingCount = computed(() => items.value.filter(x => x.record.status === (isAdmin.value ? 'WAIT_ADMIN' : 'WAIT_TEACHER')).length);
let active = true, revision = 0;
const controller = new AbortController();
onBeforeUnmount(() => { active = false; controller.abort(); });
async function load(init = false) {
  const rev = ++revision; loading.value = true; error.value = '';
  try {
    const [records, people] = await Promise.all([listSubmissions(studentId.value, controller.signal), init ? activityStudents(controller.signal) : Promise.resolve(students.value)]);
    if (active && rev === revision) { items.value = records; students.value = people; }
  } catch (e) { if (active && rev === revision) error.value = e.message; }
  finally { if (active && rev === revision) loading.value = false; }
}
onMounted(() => load(true));
function navigate(target) { view.value = target; error.value = ''; notice.value = ''; deleting.value = ''; }
function newForm(item = null) { editing.value = item; navigate('form'); }
async function saved(message) { navigate('records'); notice.value = message; await load(); }
async function detail(item) {
  busy.value = true; error.value = '';
  try { selected.value = await getSubmission(item.record.submissionId); opinion.value = ''; recognized.value = true; navigate('detail'); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function remove(item) {
  busy.value = true; error.value = '';
  try { await deleteSubmission(item.record.submissionId); deleting.value = ''; notice.value = '草稿已删除。'; await load(); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function review(approved) {
  if (!opinion.value.trim()) { error.value = '请填写审核意见。'; return; }
  busy.value = true; error.value = '';
  try {
    selected.value = await reviewSubmission(selected.value.record.submissionId, { approved, opinion: opinion.value, recognizedActivity: recognized.value }, isAdmin.value);
    notice.value = approved ? (isAdmin.value ? '已完成管理端确认。' : '审核通过，已送管理端确认。') : '已退回学生修改。';
    opinion.value = ''; await load();
  } catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function download(m) { try { await downloadMaterial(m); } catch (e) { error.value = e.message; } }
const reviewable = computed(() => selected.value?.record.status === (isAdmin.value ? 'WAIT_ADMIN' : 'WAIT_TEACHER') && canReview.value);
const actions = { SUBMIT: '学生提交', WAIT_ADMIN: '导师通过', TEACHER_RETURNED: '导师退回', ADMIN_RETURNED: '管理端退回', CONFIRMED: '管理端确认' };
</script>
<template>
  <div class="academic">
    <div class="academic-heading">
      <div><h3>学术活动与成果</h3><p class="academic-meta">{{ isStudent ? '我的申报' : isAdmin ? '管理端确认' : '导师审核' }} · {{ isStudent ? `已确认活动 ${confirmedCount} 次` : `待办理 ${pendingCount} 项` }}</p></div>
      <ActionButton :disabled="busy" @click="navigate(view === 'help' ? 'records' : 'help')">{{ view === 'help' ? '返回记录' : '查看说明' }}</ActionButton>
    </div>
    <nav v-if="view !== 'help'" class="academic-tabs" aria-label="学术申报导航">
      <button type="button" :class="{ active: view === 'records' || view === 'detail' }" :aria-current="view === 'records' || view === 'detail' ? 'page' : undefined" :disabled="busy" @click="navigate('records'); load()">{{ isStudent ? '我的记录' : '申报记录' }}</button>
      <button v-if="canWrite" type="button" :class="{ active: view === 'form' }" :aria-current="view === 'form' ? 'page' : undefined" :disabled="busy" @click="newForm()">新增申报</button>
    </nav>
    <p v-if="notice && view !== 'form'" class="academic-success" role="status">{{ notice }}</p>
    <p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <AcademicRequirements v-if="view === 'help'" />
    <AcademicSubmissionForm v-else-if="view === 'form'" :key="editing?.record.submissionId || 'new'" :initial="editing" @busy="busy = $event" @saved="saved" @cancel="navigate('records'); load()" />
    <section v-else-if="view === 'detail' && selected" class="academic-detail">
      <div class="academic-heading"><div><p class="academic-meta">{{ categories[selected.record.content.category] }} · {{ selected.studentName }} · {{ selected.record.studentId }}</p><h3>{{ selected.record.content.title }}</h3></div><span class="academic-status" :data-status="selected.record.status">{{ statuses[selected.record.status] }}</span></div>
      <dl class="academic-facts">
        <div><dt>申报编号</dt><dd>{{ selected.record.submissionId }}</dd></div>
        <div><dt>日期</dt><dd>{{ selected.record.content.occurredOn }}</dd></div>
        <template v-if="selected.record.content.category === 'ACTIVITY'">
          <div><dt>活动类型</dt><dd>{{ types[selected.record.content.activityType] }}</dd></div><div><dt>参与方式</dt><dd>{{ roles[selected.record.content.participationRole] }}</dd></div><div><dt>语言</dt><dd>{{ languages[selected.record.content.languageCode] }}</dd></div>
          <div v-if="selected.record.status === 'CONFIRMED'"><dt>计入活动次数</dt><dd>{{ selected.record.recognizedActivity ? '是（1次）' : '否' }}</dd></div>
        </template>
        <template v-else><div><dt>期刊 / 会议</dt><dd>{{ selected.record.content.venue }}</dd></div><div><dt>作者顺序</dt><dd>{{ selected.record.content.authors }}</dd></div><div><dt>发表状态</dt><dd>{{ publications[selected.record.content.publicationStatus] }}</dd></div><div v-if="selected.record.content.doi"><dt>DOI / 检索号</dt><dd>{{ selected.record.content.doi }}</dd></div></template>
      </dl>
      <p class="academic-summary">{{ selected.record.content.summary }}</p>
      <section class="academic-materials"><h4>证明材料</h4><ul v-if="selected.materials.length" class="material-list"><li v-for="m in selected.materials" :key="m.materialId"><button type="button" class="text-button" @click="download(m)">{{ m.fileName }}</button><span class="academic-meta">{{ Math.ceil(m.fileSize / 1024) }} KB</span></li></ul><p v-else class="academic-meta">尚未上传材料</p></section>
      <section v-if="selected.reviews.length" class="academic-history"><h4>办理记录</h4><ol><li v-for="r in selected.reviews" :key="r.reviewId"><div><strong>{{ actions[r.actionCode] }}</strong><span class="academic-meta">{{ r.actorId }} · {{ r.createdAt.replace('T',' ') }}</span></div><p>{{ r.opinion }}</p></li></ol></section>
      <form v-if="reviewable" class="academic-review" @submit.prevent="review(true)"><h4>{{ isAdmin ? '管理端确认' : '导师审核' }}</h4><label>审核意见 *<textarea v-model="opinion" required maxlength="2000" rows="3" :disabled="busy"></textarea></label><label v-if="isAdmin && selected.record.content.category === 'ACTIVITY'" class="academic-checkbox"><input v-model="recognized" type="checkbox" :disabled="busy" />计入有效活动次数（1次）</label><div class="academic-actions"><ActionButton type="submit" variant="primary" :loading="busy">{{ isAdmin ? '确认' : '通过并送管理端' }}</ActionButton><ActionButton :disabled="busy" @click="review(false)">退回修改</ActionButton></div></form>
      <div class="academic-actions"><ActionButton v-if="canWrite && editable(selected.record)" variant="primary" @click="newForm(selected)">编辑申报</ActionButton><ActionButton :disabled="busy" @click="navigate('records')">返回记录</ActionButton></div>
    </section>
    <section v-else class="academic-records">
      <div class="academic-filters"><label>状态<select v-model="filter"><option value="">全部状态</option><option v-for="(label,key) in statuses" :key="key" :value="key">{{ label }}</option></select></label><label v-if="!isStudent">学生<select v-model="studentId" :disabled="loading" @change="load()"><option value="">全部学生</option><option v-for="s in students" :key="s.studentId" :value="s.studentId">{{ s.studentName }} · {{ s.studentId }}</option></select></label><ActionButton :disabled="loading || busy" @click="load(true)">刷新</ActionButton></div>
      <p v-if="loading" class="academic-empty" role="status">正在加载申报记录…</p>
      <div v-else-if="!visible.length" class="academic-empty"><h4>{{ error ? '暂时无法加载' : '暂无符合条件的申报' }}</h4><ActionButton v-if="canWrite" @click="newForm()">新增申报</ActionButton></div>
      <div v-else><p class="academic-meta">共 {{ visible.length }} 项</p><article v-for="item in visible" :key="item.record.submissionId" class="academic-record"><div class="academic-record-main"><div><p class="academic-meta">{{ categories[item.record.content.category] }} · {{ item.record.content.occurredOn }}<template v-if="!isStudent"> · {{ item.studentName }}</template></p><h4>{{ item.record.content.title }}</h4><span class="academic-status" :data-status="item.record.status">{{ statuses[item.record.status] }}</span></div><div class="academic-actions"><ActionButton :disabled="busy" @click="detail(item)">{{ !isStudent && item.record.status === (isAdmin ? 'WAIT_ADMIN' : 'WAIT_TEACHER') ? '办理' : '详情' }}</ActionButton><ActionButton v-if="canWrite && editable(item.record)" :disabled="busy" @click="newForm(item)">编辑</ActionButton><ActionButton v-if="canWrite && item.record.status === 'DRAFT'" :disabled="busy" @click="deleting = deleting === item.record.submissionId ? '' : item.record.submissionId">删除</ActionButton></div></div><div v-if="deleting === item.record.submissionId" class="academic-delete"><p>确认删除这份草稿及其材料？</p><div class="academic-actions"><ActionButton :loading="busy" @click="remove(item)">确认删除</ActionButton><ActionButton :disabled="busy" @click="deleting = ''">取消</ActionButton></div></div></article></div>
    </section>
  </div>
</template>
