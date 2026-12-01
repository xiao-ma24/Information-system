<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import PersonalPlanForm from './PersonalPlanForm.vue';
import SchemeRegistrationForm from './SchemeRegistrationForm.vue';
import TrainingSchemeDetails from './TrainingSchemeDetails.vue';
import { planStatuses, planActions, degreeLevels, degreeTypes, editablePlan, listPlans, planStudents, listSchemes, savePlanContext, getPlan, createPlan, actOnPlan } from './trainingPlans.js';
import './academic.css';
import './training-plans.css';
const isAdmin = computed(() => session.user?.role === 'ADMIN');
const isTeacher = computed(() => session.user?.role === 'TEACHER');
const permissions = computed(() => session.user?.permissions || []);
const canWrite = computed(() => isAdmin.value && permissions.value.includes('TRAINING_PLAN_WRITE'));
const canManageSchemes = computed(() => isAdmin.value && permissions.value.includes('TRAINING_SCHEME_MANAGE'));
const view = ref('records'), records = ref([]), people = ref([]), schemes = ref([]), selected = ref(null);
const loading = ref(false), busy = ref(false), error = ref(''), notice = ref(''), filter = ref(''), studentFilter = ref(''), opinion = ref('');
const creation = reactive({ studentId: '', schemeId: '', reason: '' });
const context = reactive({ degreeLevel: '', degreeType: '' });
const chosenPerson = computed(() => people.value.find(p => p.student.studentId === creation.studentId));
const chosenScheme = computed(() => schemes.value.find(s => s.schemeId === creation.schemeId));
const contextVerified = computed(() => chosenPerson.value?.context?.degreeLevel === context.degreeLevel && chosenPerson.value?.context?.degreeType === context.degreeType);
const visible = computed(() => records.value.filter(p => !filter.value || p.record.status === filter.value));
const reviewable = computed(() => selected.value && ((isTeacher.value && permissions.value.includes('TRAINING_PLAN_REVIEW') && selected.value.record.status === 'WAIT_TEACHER') || (isAdmin.value && permissions.value.includes('TRAINING_PLAN_CONFIRM') && selected.value.record.status === 'WAIT_ADMIN')));
let active = true, generation = 0;
const controller = new AbortController();
onBeforeUnmount(() => { active = false; controller.abort(); });
async function load() {
  const current = ++generation; loading.value = true; error.value = '';
  try {
    const [items, students] = await Promise.all([listPlans(studentFilter.value, controller.signal), planStudents(controller.signal)]);
    if (active && current === generation) { records.value = items; people.value = students; }
  } catch (e) { if (active && current === generation) error.value = e.message; }
  finally { if (active && current === generation) loading.value = false; }
}
onMounted(load);
function navigate(next) { view.value = next; error.value = ''; notice.value = ''; opinion.value = ''; }
async function run(work) {
  if (busy.value) return;
  busy.value = true; error.value = ''; notice.value = '';
  try { await work(); } catch (e) { if (active) error.value = e.message; }
  finally { busy.value = false; }
}
async function detail(item) { await run(async () => { selected.value = await getPlan(item.record.planId); navigate('detail'); }); }
async function studentChanged() {
  creation.schemeId = ''; schemes.value = []; error.value = '';
  Object.assign(context, { degreeLevel: chosenPerson.value?.context?.degreeLevel || '', degreeType: chosenPerson.value?.context?.degreeType || '' });
  if (creation.studentId) schemes.value = await listSchemes(creation.studentId, controller.signal);
}
async function startCreate() {
  await run(async () => {
    Object.assign(creation, { studentId: studentFilter.value || (people.value.length === 1 ? people.value[0].student.studentId : ''), schemeId: '', reason: '' });
    navigate('create'); await studentChanged();
  });
}
async function verifyContext() {
  await run(async () => {
    await savePlanContext(creation.studentId, { ...context });
    await load(); await studentChanged(); notice.value = '培养层次及学位类型已核对，已重新匹配方案。';
  });
}
async function create() {
  await run(async () => { selected.value = await createPlan({ ...creation }); navigate('edit'); await load(); });
}
async function saved(item) { selected.value = item; navigate('detail'); await load(); notice.value = '计划已保存，可继续检查并送导师确认。'; }
async function act(action) {
  if (!opinion.value.trim()) { error.value = '请填写办理意见或变更原因。'; return; }
  await run(async () => {
    selected.value = await actOnPlan(selected.value.record.planId, action, { revision: selected.value.record.revision, opinion: opinion.value.trim() });
    opinion.value = ''; await load(); notice.value = `${planActions[action.toUpperCase().replaceAll('-', '_')]}完成。`;
  });
}
async function showSchemes() { await run(async () => { schemes.value = await listSchemes('', controller.signal); navigate('schemes'); }); }
async function schemeSaved() {
  navigate('schemes');
  try { schemes.value = await listSchemes('', controller.signal); notice.value = '方案版本已登记并启用。'; }
  catch (e) { if (active) error.value = e.message; }
}
function courseName(code) { return selected.value?.scheme.definition.courses.find(c => c.code === code)?.name || code; }
function milestoneName(code) { return selected.value?.scheme.definition.milestones.find(m => m.code === code)?.name || code; }
</script>
<template>
  <div class="academic training-plans">
    <div class="academic-heading"><h3>{{ isAdmin ? '培养计划制定与备案' : isTeacher ? '指导学生培养计划' : '我的培养计划' }}</h3><ActionButton :disabled="busy" @click="navigate(view === 'help' ? 'records' : 'help')">{{ view === 'help' ? '返回记录' : '办理说明' }}</ActionButton></div>
    <nav class="academic-tabs" aria-label="培养计划导航"><button type="button" :disabled="busy" :class="{active: ['records','detail','edit'].includes(view)}" @click="navigate('records'); load()">计划记录</button><button v-if="canWrite" type="button" :disabled="busy || loading" :class="{active: view === 'create'}" @click="startCreate">制定／变更计划</button><button type="button" :disabled="busy" :class="{active: ['schemes','scheme-form'].includes(view)}" @click="showSchemes">培养方案</button></nav>
    <p v-if="notice" class="academic-success" role="status">{{ notice }}</p><p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <section v-if="view === 'help'" class="academic-help"><h3>培养计划办理说明</h3><ol><li>管理员核对学生培养层次、学位类型及已确认导师，按单位、年级、专业、层次和学位类型匹配方案版本。</li><li>管理员录入课程、拟修学期、培养环节安排，保存草稿。满足本方案要求后送导师确认。</li><li>导师确认后由管理端备案；退回时管理员修改原计划，重新送导师确认。</li><li>已备案计划不能直接改写。变更时建立新版本，新版本备案后替代原版本，办理历史和历次内容均保留。</li></ol><p>计划学分是拟修学分。课程实际选课、成绩、已取得学分仍需选课与成绩系统提供；当前页面不办理实际选课。</p></section>
    <PersonalPlanForm v-else-if="view === 'edit' && selected" :key="`${selected.record.planId}-${selected.record.revision}`" :initial="selected" @busy="busy = $event" @saved="saved" @cancel="navigate('detail')" />
    <SchemeRegistrationForm v-else-if="view === 'scheme-form' && canManageSchemes" :students="people" @busy="busy = $event" @saved="schemeSaved" @cancel="navigate('schemes')" />
    <section v-else-if="view === 'schemes'">
      <div class="academic-heading"><h3>可见培养方案版本</h3><ActionButton v-if="canManageSchemes" :disabled="busy" variant="primary" @click="navigate('scheme-form')">登记新方案版本</ActionButton></div>
      <p v-if="!schemes.length" class="academic-empty">暂无可见方案，请由管理端登记适用方案。</p>
      <details v-for="scheme in schemes" :key="scheme.schemeId" class="plan-scheme-panel"><summary>{{ scheme.definition.title }} · {{ scheme.definition.versionLabel }}</summary><TrainingSchemeDetails :scheme="scheme" /></details>
    </section>
    <form v-else-if="view === 'create' && canWrite" class="academic-form" @submit.prevent="create">
      <h3>制定或变更个人计划</h3>
      <label>学生 *<select v-model="creation.studentId" required :disabled="busy" @change="run(studentChanged)"><option value="">请选择学生</option><option v-for="person in people" :key="person.student.studentId" :value="person.student.studentId">{{ person.student.studentName }} · {{ person.student.studentId }}</option></select></label>
      <section v-if="chosenPerson" class="plan-context">
        <p>{{ chosenPerson.profile.department }} · {{ chosenPerson.profile.major }} · {{ chosenPerson.student.batchId }}级</p>
        <p>{{ chosenPerson.teacherId ? `已确认导师工号：${chosenPerson.teacherId}` : '尚未确认导师，请先办理导师选择。' }}</p>
        <div class="academic-form-grid"><label>培养层次 *<select v-model="context.degreeLevel" :disabled="busy"><option value="">请选择</option><option v-for="(label, key) in degreeLevels" :key="key" :value="key">{{ label }}</option></select></label><label>学位类型 *<select v-model="context.degreeType" :disabled="busy"><option value="">请选择</option><option v-for="(label, key) in degreeTypes" :key="key" :value="key">{{ label }}</option></select></label></div>
        <ActionButton :disabled="busy || !context.degreeLevel || !context.degreeType" @click="verifyContext">核对培养信息并匹配方案</ActionButton>
        <p v-if="!contextVerified" class="academic-meta">培养信息尚未核对，或选项已有更改，请先点击上方按钮完成核对。</p>
        <label>适用培养方案 *<select v-model="creation.schemeId" required :disabled="busy || !contextVerified"><option value="">请选择匹配方案</option><option v-for="scheme in schemes" :key="scheme.schemeId" :value="scheme.schemeId">{{ scheme.definition.title }} · {{ scheme.definition.versionLabel }}</option></select></label>
        <p v-if="!schemes.length" class="academic-meta">尚无匹配方案。请核对培养信息，或在“培养方案”中登记适用版本。</p>
      </section>
      <TrainingSchemeDetails v-if="chosenScheme" :scheme="chosenScheme" />
      <label>制定／变更原因 *<textarea v-model="creation.reason" required maxlength="2000" rows="3" :disabled="busy"></textarea></label>
      <p class="academic-meta">每名学生只允许一份未完成计划。变更会建立新版本，同方案下自动带入原有效计划的安排。</p>
      <div class="academic-actions"><ActionButton type="submit" variant="primary" :loading="busy" :disabled="!chosenPerson?.teacherId || !creation.schemeId || !contextVerified">建立计划并录入安排</ActionButton><ActionButton :disabled="busy" @click="navigate('records')">返回</ActionButton></div>
    </form>
    <section v-else-if="view === 'detail' && selected" class="academic-detail">
      <div class="academic-heading"><h3>{{ selected.record.content.title }}</h3><span class="academic-status" :data-status="selected.record.status">{{ planStatuses[selected.record.status] }}</span></div>
      <dl class="academic-facts"><div><dt>学生</dt><dd>{{ selected.studentName }} · {{ selected.record.studentId }}</dd></div><div><dt>计划编号／版本</dt><dd>{{ selected.record.planId }} · 第{{ selected.record.versionNo }}版</dd></div><div><dt>适用方案</dt><dd>{{ selected.scheme.definition.title }} · {{ selected.scheme.definition.versionLabel }}</dd></div><div><dt>拟修学分</dt><dd>总学分 {{ selected.totalCredits }}；学位课 {{ selected.degreeCredits }}</dd></div></dl>

      <ul v-if="selected.issues.length" class="plan-issues"><li v-for="issue in selected.issues" :key="issue">{{ issue }}</li></ul>
      <div class="plan-table-wrap"><table class="plan-table"><caption>个人计划课程安排</caption><thead><tr><th scope="col">课程</th><th scope="col">拟修学期</th></tr></thead><tbody><tr v-for="course in selected.record.content.courses" :key="course.courseCode"><td>{{ courseName(course.courseCode) }}<small>{{ course.courseCode }}</small></td><td>第{{ course.semester }}学期</td></tr><tr v-if="!selected.record.content.courses.length"><td colspan="2">尚未安排课程</td></tr></tbody></table></div>
      <h4>培养环节安排</h4><section v-for="milestone in selected.record.content.milestones" :key="milestone.code" class="plan-milestone"><strong>{{ milestoneName(milestone.code) }} · 第{{ milestone.semester }}学期</strong><p class="academic-summary">{{ milestone.arrangement }}</p></section><p v-if="!selected.record.content.milestones.length" class="academic-meta">尚未安排培养环节</p>
      <p class="academic-summary">{{ selected.record.content.note }}</p>
      <details class="plan-scheme-panel"><summary>查看完整培养方案</summary><TrainingSchemeDetails :scheme="selected.scheme" /></details>
      <section class="academic-history"><h4>办理与版本记录</h4><ol><li v-for="entry in selected.history" :key="entry.historyId"><strong>{{ planActions[entry.action] || entry.action }}</strong><span class="academic-meta"> · {{ entry.actorId }} · {{ entry.createdAt.replace('T',' ') }}</span><p>{{ entry.opinion }}</p><details><summary>查看本次保存的计划内容</summary><p>{{ entry.content.title }}</p><ul><li v-for="course in entry.content.courses" :key="course.courseCode">{{ courseName(course.courseCode) }} · 第{{ course.semester }}学期</li><li v-for="milestone in entry.content.milestones" :key="milestone.code">{{ milestoneName(milestone.code) }} · 第{{ milestone.semester }}学期：{{ milestone.arrangement }}</li></ul><p>{{ entry.content.note }}</p></details></li></ol></section>
      <form v-if="reviewable || (canWrite && ['DRAFT','RETURNED','WAIT_TEACHER','WAIT_ADMIN'].includes(selected.record.status))" class="academic-review" @submit.prevent="act(reviewable ? (isTeacher ? 'approve' : 'confirm') : 'submit')">
        <h4>{{ reviewable ? (isTeacher ? '导师确认' : '管理端备案') : '计划办理' }}</h4><label>办理意见／原因 *<textarea v-model="opinion" required maxlength="2000" rows="3" :disabled="busy"></textarea></label>
        <div class="academic-actions"><template v-if="reviewable"><ActionButton type="submit" variant="primary" :loading="busy">{{ isTeacher ? '确认并送管理端备案' : '确认备案' }}</ActionButton><ActionButton :disabled="busy" @click="act(isTeacher ? 'teacher-return' : 'admin-return')">退回管理员修改</ActionButton></template><template v-else><ActionButton v-if="editablePlan(selected.record)" type="submit" variant="primary" :loading="busy" :disabled="selected.issues.length > 0">送导师确认</ActionButton><ActionButton :disabled="busy" @click="act('cancel')">取消此未完成计划</ActionButton></template></div>
      </form>
      <div class="academic-actions"><ActionButton v-if="canWrite && editablePlan(selected.record)" variant="primary" :disabled="busy" @click="navigate('edit')">编辑课程与环节</ActionButton><ActionButton :disabled="busy" @click="navigate('records'); load()">返回记录</ActionButton></div>
    </section>
    <section v-else>
      <div class="academic-filters"><label>状态<select v-model="filter"><option value="">全部状态</option><option v-for="(label,key) in planStatuses" :key="key" :value="key">{{ label }}</option></select></label><label v-if="isAdmin || isTeacher">学生<select v-model="studentFilter" :disabled="loading || busy" @change="load"><option value="">全部可见学生</option><option v-for="person in people" :key="person.student.studentId" :value="person.student.studentId">{{ person.student.studentName }} · {{ person.student.studentId }}</option></select></label><ActionButton :disabled="loading || busy" @click="load">刷新</ActionButton></div>
      <p v-if="loading" class="academic-empty" role="status">正在加载培养计划…</p><div v-else-if="!visible.length" class="academic-empty"><h4>{{ error ? '暂时无法加载培养计划' : '暂无符合条件的培养计划' }}</h4><p>{{ canWrite ? '选择学生并核对培养信息后，可制定个人计划。' : '管理员制定计划后，可在此查看课程、培养环节和办理进度。' }}</p><ActionButton v-if="canWrite" @click="startCreate">制定个人计划</ActionButton></div>
      <article v-for="item in visible" v-else :key="item.record.planId" class="academic-record"><div class="academic-record-main"><div><p class="academic-meta">{{ item.studentName }} · 第{{ item.record.versionNo }}版 · {{ item.record.planId }}</p><h4>{{ item.record.content.title }}</h4><p class="academic-meta">{{ item.scheme.definition.title }} · 拟修 {{ item.totalCredits }} 学分</p><span class="academic-status" :data-status="item.record.status">{{ planStatuses[item.record.status] }}</span></div><ActionButton :disabled="busy" @click="detail(item)">{{ (isTeacher && item.record.status === 'WAIT_TEACHER') || (isAdmin && item.record.status === 'WAIT_ADMIN') ? '办理' : '查看计划' }}</ActionButton></div></article>
    </section>
  </div>
</template>
