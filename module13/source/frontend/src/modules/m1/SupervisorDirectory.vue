<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { session } from '../../auth/session.js';
import SupervisorProfileDetails from './SupervisorProfileDetails.vue';
import SupervisorTeaching from './SupervisorTeaching.vue';
import { supervisorFilters, searchSupervisors, supervisorDetail, mySupervisor, applyForSupervisor, supervisorStudents, applicationStatuses, validateSupervisorResume, supervisorResumeUrl } from './supervisors.js';

const isStudent = computed(() => session.user?.role === 'STUDENT');
const isTeacher = computed(() => session.user?.role === 'TEACHER');
const isAdmin = computed(() => session.user?.role === 'ADMIN');
const blank = () => ({ keyword: '', department: '', major: '', title: '' });
const query = reactive(blank());
let applied = blank();
const filters = ref({ departments: [], majors: [], titles: [] });
const result = ref({ items: [], total: 0, page: 1, pageSize: 10 });
const selected = ref(null);
const mine = ref(null), students = ref([]), mode = ref('home'), resume = ref(null), busy = ref(false), notice = ref('');
const hasPending = computed(() => mine.value?.applications.some(item => item.status === 'PENDING'));
const canApply = computed(() => isStudent.value && mine.value && !mine.value.hasSupervisor && !hasPending.value);
const loading = ref(false);
const error = ref('');
const filterError = ref('');
const pages = computed(() => Math.max(1, Math.ceil(result.value.total / result.value.pageSize)));
let pending;
const filterController = new AbortController();

async function run(fetcher, accept) {
  pending?.abort();
  const controller = new AbortController(); pending = controller;
  loading.value = true; error.value = '';
  try {
    const data = await fetcher(controller.signal);
    if (!controller.signal.aborted) accept(data);
  } catch (e) {
    if (!controller.signal.aborted) error.value = e.message;
  } finally { if (pending === controller) loading.value = false; }
}
function load(page = 1) {
  mode.value = 'browse'; selected.value = null;
  return run(signal => searchSupervisors({ ...applied, page, pageSize: 10 }, signal), data => { result.value = data; });
}
function loadMine() {
  mode.value = 'home'; selected.value = null;
  return run(mySupervisor, data => { mine.value = data; });
}
function browse() { loadFilters(); load(); }
function initialize() { if (isAdmin.value) browse(); else if (isStudent.value) loadMine(); }
function search() { applied = { ...query, keyword: query.keyword.trim() }; load(); }
function reset() { Object.assign(query, blank()); search(); }
async function detail(teacherId) {
  mode.value = 'detail'; selected.value = null; students.value = []; resume.value = null;
  await run(signal => Promise.all([supervisorDetail(teacherId, signal), isAdmin.value ? supervisorStudents(teacherId, signal) : Promise.resolve([])]),
    ([profile, list]) => { selected.value = profile; students.value = list; });
}
function back() { load(result.value.page); }
function selectResume(event) {
  resume.value = null; error.value = '';
  const file = event.target.files?.[0];
  if (!file) return;
  try { validateSupervisorResume(file); resume.value = file; }
  catch (e) { error.value = e.message; event.target.value = ''; }
}
async function apply() {
  if (busy.value) return;
  busy.value = true; error.value = ''; notice.value = '';
  try {
    await applyForSupervisor(selected.value.teacherId, resume.value);
    notice.value = '简历与申请已提交，请等待导师处理'; resume.value = null; await loadMine();
  } catch (e) { error.value = e.message; }
  finally { busy.value = false; }
}
async function loadFilters() {
  filterError.value = '';
  try { filters.value = await supervisorFilters(filterController.signal); }
  catch (e) { if (!filterController.signal.aborted) filterError.value = '筛选选项加载失败，可继续输入姓名或研究方向查询。'; }
}
onMounted(initialize);
onUnmounted(() => { pending?.abort(); filterController.abort(); });
</script>

<template>
  <div class="supervisor-directory">
    <SupervisorTeaching v-if="isTeacher" />
    <template v-else>
    <p v-if="notice" class="supervisor-notice" role="status">{{ notice }}</p>
    <div v-if="error" class="supervisor-error" role="alert"><p>{{ error }}</p><ActionButton :disabled="busy" @click="initialize">重新加载</ActionButton></div>
    <template v-if="mode === 'home' && isStudent">
      <header class="supervisor-home-heading"><h2>{{ mine?.hasSupervisor ? '我的导师' : '选择导师' }}</h2><ActionButton :disabled="loading || busy" @click="loadMine">刷新</ActionButton></header>
      <p v-if="loading" class="supervisor-loading" role="status">正在查询导师关系…</p>
      <template v-else-if="mine">
        <template v-if="mine.hasSupervisor"><SupervisorProfileDetails v-if="mine.supervisor" :profile="mine.supervisor" /><p v-else>导师工号：{{ mine.teacherId }}，公开资料暂未发布。</p></template>
        <section v-else class="supervisor-empty"><h3>{{ hasPending ? '导师申请处理中' : '尚未选择导师' }}</h3><p>{{ hasPending ? '请等待导师处理，可刷新查看结果。' : '请查阅导师资料，选择导师并提交申请。' }}</p><ActionButton variant="primary" @click="browse">{{ hasPending ? '查看导师' : '选取导师' }}</ActionButton></section>
        <section v-if="mine.applications.length" class="supervisor-history" aria-label="我的导师申请记录"><h3>申请记录</h3><article v-for="item in mine.applications" :key="item.applicationId"><div class="supervisor-home-heading"><strong>{{ item.teacherName }}</strong><span>{{ applicationStatuses[item.status] }}</span></div><p v-if="item.resume"><a :href="supervisorResumeUrl(item.applicationId)" download>下载简历：{{ item.resume.fileName }}</a> · {{ Math.ceil(item.resume.fileSize / 1024) }} KB</p><p v-if="item.message">{{ item.message }}</p><p v-if="item.opinion">处理意见：{{ item.opinion }}</p><small>申请时间：{{ item.createdAt.replace('T', ' ') }}</small></article></section>
      </template>
    </template>
    <template v-else>
    <div v-if="isStudent" class="supervisor-back"><ActionButton :disabled="busy" @click="loadMine">返回我的导师</ActionButton></div>
    <template v-if="mode === 'browse'">
      <form class="supervisor-search" aria-label="导师查询条件" @submit.prevent="search">
        <label class="supervisor-keyword">姓名 / 研究方向
          <input v-model="query.keyword" type="search" maxlength="80" placeholder="输入导师姓名或研究方向" />
        </label>
        <label>学院<select v-model="query.department"><option value="">全部学院</option><option v-for="value in filters.departments" :key="value">{{ value }}</option></select></label>
        <label>专业<select v-model="query.major"><option value="">全部专业</option><option v-for="value in filters.majors" :key="value">{{ value }}</option></select></label>
        <label>职称<select v-model="query.title"><option value="">全部职称</option><option v-for="value in filters.titles" :key="value">{{ value }}</option></select></label>
        <div class="supervisor-buttons"><ActionButton type="submit" variant="primary" :disabled="loading">查询</ActionButton><ActionButton :disabled="loading" @click="reset">重置</ActionButton></div>
      </form>
      <p v-if="filterError" class="supervisor-error" role="alert">{{ filterError }} <button type="button" class="text-button" @click="loadFilters">重试</button></p>
    </template>
    <div v-else class="supervisor-back"><ActionButton :disabled="busy" @click="back">返回列表</ActionButton></div>
    <div v-if="loading" class="supervisor-loading" role="status" aria-live="polite"><p>正在加载导师信息…</p><div v-for="n in 3" :key="n" class="supervisor-skeleton" aria-hidden="true"></div></div>
    <section v-else-if="mode === 'detail' && selected">
      <SupervisorProfileDetails :profile="selected" />
      <form v-if="canApply" class="supervisor-apply" @submit.prevent="apply">
        <h3>申请该导师</h3>
        <label>上传个人简历 *<input type="file" accept=".pdf,.docx" required :disabled="busy" aria-describedby="resume-help" @change="selectResume" /></label>
        <p id="resume-help" class="supervisor-subline">支持PDF、Word（.docx），单份不超过5MB。简历将随申请提交给所选导师。</p>
        <p v-if="resume" class="supervisor-subline">已选择：{{ resume.name }} · {{ Math.ceil(resume.size / 1024) }} KB</p>
        <ActionButton type="submit" variant="primary" :loading="busy" :disabled="!resume || busy">提交导师申请</ActionButton>
      </form>
      <p v-else-if="isStudent" class="supervisor-notice">已有待处理申请，请等待导师处理。</p>
      <section v-if="isAdmin" class="supervisor-students" aria-label="导师对应学生"><h3>指导学生 <span>共 {{ students.length }} 人</span></h3><p v-if="!students.length" class="supervisor-empty">暂无指导学生</p><table v-else class="supervisor-table"><thead><tr><th scope="col">姓名</th><th scope="col">学号</th><th scope="col">学院</th><th scope="col">专业</th></tr></thead><tbody><tr v-for="student in students" :key="student.studentId"><th scope="row">{{ student.name }}</th><td>{{ student.studentId }}</td><td>{{ student.department }}</td><td>{{ student.major }}</td></tr></tbody></table></section>
    </section>
    <template v-else-if="mode === 'browse' && !error">
      <div class="supervisor-result-heading" role="status" aria-live="polite">共 {{ result.total }} 位导师</div>
      <div v-if="!result.items.length" class="supervisor-empty"><h3>未找到符合条件的导师</h3><p>试试其他姓名、研究方向，或清空筛选条件。</p><ActionButton @click="reset">清空筛选</ActionButton></div>
      <div v-else class="supervisor-table-wrap"><table class="supervisor-table"><caption class="supervisor-sr-only">导师公开信息查询结果</caption><thead><tr><th scope="col">导师</th><th scope="col">学院 / 专业</th><th scope="col">研究方向</th><th scope="col">操作</th></tr></thead><tbody><tr v-for="item in result.items" :key="item.teacherId"><th scope="row"><button type="button" class="text-button supervisor-name" @click="detail(item.teacherId)">{{ item.name }}</button><span class="supervisor-subline">{{ item.title }} · {{ item.supervisorType }}</span></th><td>{{ item.department }}<span class="supervisor-subline">{{ item.major }}</span></td><td class="supervisor-directions">{{ item.researchDirections }}</td><td><ActionButton :aria-label="`查看${item.name}的详情`" @click="detail(item.teacherId)">查看详情</ActionButton></td></tr></tbody></table></div>
      <nav v-if="result.total > 0" class="supervisor-pagination" aria-label="导师列表分页"><span>第 {{ result.page }} / {{ pages }} 页</span><ActionButton :disabled="result.page <= 1" @click="load(result.page - 1)">上一页</ActionButton><ActionButton :disabled="result.page >= pages" @click="load(result.page + 1)">下一页</ActionButton></nav>
    </template>
    </template>
    </template>
  </div>
</template>

<style scoped>
.supervisor-directory { padding:24px 30px 30px; }
.supervisor-search { display:flex; align-items:flex-end; flex-wrap:wrap; gap:16px; padding-bottom:24px; border-bottom:1px solid var(--line); }
.supervisor-search label { display:flex; flex-direction:column; gap:8px; font-size:14px; font-weight:600; flex:1 1 140px; min-width:0; }
.supervisor-search .supervisor-keyword { flex:2 1 240px; }
.supervisor-search input, .supervisor-search select { width:100%; min-width:0; box-sizing:border-box; font:inherit; font-weight:400; color:var(--ink); background:var(--white); border:1px solid var(--line-strong); border-radius:4px; padding:10px 12px; height:42px; }
.supervisor-search input::placeholder { color:var(--muted); }
.supervisor-search input:focus-visible, .supervisor-search select:focus-visible { outline:2px solid var(--focus); outline-offset:3px; }
.supervisor-buttons { display:flex; gap:8px; }
.supervisor-result-heading { padding:20px 0 12px; color:var(--muted); font-size:14px; }
.supervisor-table-wrap { overflow-x:auto; }
.supervisor-table { width:100%; border-collapse:collapse; text-align:left; font-size:14px; }
.supervisor-table thead { background:var(--blue-wash); }
.supervisor-table th, .supervisor-table td { padding:18px 14px; border-bottom:1px solid var(--line); vertical-align:top; }
.supervisor-table thead th { color:var(--muted); font-size:13px; font-weight:500; padding-top:12px; padding-bottom:12px; }
.supervisor-table tbody th { min-width:180px; font-weight:400; }
.supervisor-table tbody tr:hover { background:var(--blue-wash); }
.supervisor-directory .text-button { border:0; background:none; color:var(--blue); padding:0; font:inherit; cursor:pointer; text-align:left; }
.supervisor-directory .text-button:hover { text-decoration:underline; }
.supervisor-directory .text-button:focus-visible { outline:2px solid var(--focus); outline-offset:4px; }
.supervisor-directory .supervisor-name { font-size:16px; font-weight:600; }
.supervisor-subline { display:block; color:var(--muted); margin-top:8px; font-size:13px; line-height:1.6; }
.supervisor-directions { max-width:300px; line-height:1.8; overflow-wrap:anywhere; }
.supervisor-pagination { display:flex; justify-content:flex-end; gap:12px; align-items:center; margin-top:20px; font-size:13px; color:var(--muted); }
.supervisor-empty { padding:48px 16px; text-align:center; }
.supervisor-empty h3 { margin:0 0 12px; font-size:18px; }
.supervisor-empty p { color:var(--muted); margin:0 0 20px; }
.supervisor-error { color:var(--rust); padding:16px 0; }
.supervisor-error p { margin:0 0 12px; }
.supervisor-loading { padding:20px 0; color:var(--muted); }
.supervisor-skeleton { background:var(--blue-wash); height:65px; margin:14px 0; border-radius:4px; }
.supervisor-back { margin-bottom:24px; }
.supervisor-home-heading { display:flex; align-items:center; justify-content:space-between; gap:20px; margin-bottom:24px; }
.supervisor-home-heading h2 { margin:0; font-size:20px; color:var(--blue-deep); }
.supervisor-notice { padding:12px 16px; background:var(--blue-soft); color:var(--blue-deep); }
.supervisor-history, .supervisor-apply, .supervisor-students { border-top:1px solid var(--line); padding-top:24px; margin-top:32px; }
.supervisor-history h3, .supervisor-apply h3, .supervisor-students h3 { margin:0 0 20px; font-size:17px; }
.supervisor-history article { padding:20px 0; border-bottom:1px solid var(--line); }
.supervisor-history .supervisor-home-heading { margin-bottom:12px; }
.supervisor-history .supervisor-home-heading span { color:var(--blue-deep); font-size:13px; }
.supervisor-history p { line-height:1.8; white-space:pre-wrap; overflow-wrap:anywhere; max-width:72ch; }
.supervisor-history small { color:var(--muted); }
.supervisor-apply { max-width:720px; }
.supervisor-apply label { display:flex; flex-direction:column; gap:8px; font-size:14px; margin-bottom:16px; }
.supervisor-apply input[type="file"] { font:inherit; padding:12px; color:var(--ink); border:1px solid var(--line-strong); border-radius:4px; max-width:100%; box-sizing:border-box; }
.supervisor-apply input:focus-visible { outline:2px solid var(--focus); outline-offset:3px; }
.supervisor-apply > .supervisor-subline { margin:12px 0 16px; }
.supervisor-history a { color:var(--blue); overflow-wrap:anywhere; }
.supervisor-students h3 span { font-size:13px; margin-left:12px; font-weight:400; color:var(--muted); }
.supervisor-sr-only { position:absolute; width:1px; height:1px; padding:0; overflow:hidden; clip-path:inset(50%); white-space:nowrap; }
</style>
