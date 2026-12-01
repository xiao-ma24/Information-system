<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import AppIcon from "../../components/AppIcon.vue";
import ApplicationFields from "./ApplicationFields.vue";
import ApplicationAttachments from "./ApplicationAttachments.vue";
import ThesisFileField from "./ThesisFileField.vue";
import MyDegreeProgress from "./MyDegreeProgress.vue";
import DegreeProgress from "./DegreeProgress.vue";
import TrainingSummaryInbox from "./TrainingSummaryInbox.vue";
import { serviceStages } from "./progress.js";
import services from "./services.js";
import { request } from "../../api/request.js";
import { moduleApiPath } from "../../api/deployment.js";
import { session } from "../../auth/session.js";

const props = defineProps({ service: String });
const route = useRoute(), router = useRouter();
const workForm = ref(null), info = ref(null);
const advisor=ref(null);
const studentView = computed(() => session.user?.role === "STUDENT");
function locate() {
  const el = workForm.value || info.value;
  el?.focus({preventScroll:true});
  el?.scrollIntoView({block:"start"});
}
const rows = ref([]), detail = ref(null), step = ref(""), busy = ref(false);
const error = ref(""), notice = ref(""), creating = ref(false), all = ref(false);
const form = reactive({});
const extra = ref([]);
const attachments = ref([]);
const supplement = ref(null);
const file = ref(null), confirming = ref(false), confirmHeading = ref(null);
const reviewItems = ref([]);
const attachmentLabels = { NOMINATE:"学院评定材料附件", REVIEW:"专家评阅结论附件", PHD_OK:"预答辩结论附件", PHD_BACK:"预答辩结论附件", APPLY:"正式答辩论文", RESUBMIT:"补正后的草稿",SUBMIT:"正式送审论文",REVISION:"论文修改稿",
  DEFENSE:"答辩纪要",FAIL:"答辩纪要",DEFENSE_MODIFY:"答辩纪要",GRANT:"授予决定文件",DENY:"授予决定文件" };
const fileLabel = computed(() => creating.value ? "论文草稿文件" : attachmentLabels[step.value]);
const isApplication=computed(()=>creating.value || ["SUBMIT","APPLY","RESUBMIT"].includes(step.value));
const draftScope=computed(()=>creating.value ? "CREATE" : detail.value?.thesis.id+":"+step.value+":"+detail.value?.version);
async function draft(save) {
  await run(async()=>{
    const r=await request(path+"/draft?scope="+encodeURIComponent(draftScope.value),save?{method:"PUT",json:form}:{});
    if (!save && r.body) Object.assign(form,JSON.parse(r.body));
    notice.value=r.body ? (save?"申请内容已暂存。":"已恢复暂存内容。")+" 附件在正式提交时归档。" : "本轮暂无暂存内容。";
  });
}
function sendOptions(data) {
  if (!fileLabel.value) return {method:"POST",json:data};
  if (!file.value) throw new Error("请重新选择要提交的文件。");
  const body=new FormData();
  body.append("data",new Blob([JSON.stringify(data)],{type:"application/json"}));
  body.append("file",file.value);
  const extras = isApplication.value ? attachments.value : [supplement.value].filter(Boolean);
  if (extras.reduce((sum,f)=>sum+f.size,file.value.size)>5*1024*1024)
    throw new Error("本次论文和补充材料合计须在 5 MB 以内");
  for (const item of extras) body.append("supplement",item);
  return {method:"POST",body};
}
async function reviewOrSave() {
  if (fileLabel.value) { confirming.value=true; await nextTick(); confirmHeading.value?.focus(); }
  else save();
}
function formatSize(bytes) {
  return bytes<1024 ? bytes+" B" : bytes<1048576 ? (bytes/1024).toFixed(1)+" KB" : (bytes/1048576).toFixed(2)+" MB";
}
const path = "/api/m2/cases";
const downloadPath = moduleApiPath(path);
const defensePart = ref("全部答辩");
const fields = {
  expertEvidence:"专家资格及回避核验依据", verifiedLevel:"学籍核对层次", panel:"预答辩专家登录账号（多个用逗号分隔）", expertGroup:"评阅专家组别（按账号顺序，单组可只填一次）",
  training:"培养环节核验结果", credits:"学分核验结果", trainingEvidence:"培养完成依据（成绩单或核验记录编号）", creditEvidence:"学分核验依据（学分记录或证明编号）",
  duties:"委员职务（与委员顺序一致，用逗号分隔）", awardDate:"学位授予日期", reportStudent:"报盘学号", reportCategory:"报盘学位类别", reportDate:"报盘授予日期",
  expected:"应到人数", category:"学位类别代码", attachment: "附件版本标识", type: "论文类型代码", source: "课题来源代码", batch: "办理批次",
  response: "逐项回应说明", sourceId: "原意见", committee: "答辩委员登录账号（多个用逗号分隔）", minutes: "答辩纪要附件版本标识", expert: "评阅教师登录账号（多个用逗号分隔）", score: "评阅评分（0–100）", result: "结论", location: "修改稿页码或章节",
  locator: "原评阅意见位置", venue: "答辩地点", date: "办理日期时间", present: "实到人数",
  yes: "同意票", no: "反对票", abstain: "弃权票", session: "会议届次", payload: "报盘填报信息",
};
const required = {
  MASTER_OK:["verifiedLevel"], PHD_PLAN:["verifiedLevel","date","venue","panel"], NOMINATE:["batch","category"], REREVIEW:["expert","expertGroup","expertEvidence"], UNIT_RECOMMEND:["batch"], RECOMMEND:["batch"], CATEGORY:[], RESUBMIT:["attachment"], SUBMIT:["attachment","type","source"], INTAKE:["batch","expert","expertGroup","expertEvidence"], INTAKE_BACK:["batch"],
  REVIEW:["score","result"], REASSIGN:["expert","expertGroup","expertEvidence"], REVISION:["attachment","sourceId","locator","location","response"],
  ARRANGE:["training","trainingEvidence","credits","creditEvidence","venue","date","committee","duties"], DEFENSE:["minutes","score"], FAIL:["minutes","score"], DEFENSE_MODIFY:["minutes","score"], VOTE:["batch","session","date","expected","present","yes","no","abstain","result"],
  GRANT:["attachment","date"], DENY:["attachment","date"], REPORT:["reportStudent","reportCategory","reportDate","payload"], SAVE_REPORT:["reportStudent","reportCategory","reportDate","payload"],
};
const actionFields = computed(()=>{
  const base=required[step.value] || [];
  if (step.value==="NOMINATE" && detail.value?.masterAssessment) return [...base,"training","trainingEvidence","credits","creditEvidence"];
  if (["GRANT","DENY","CATEGORY","CONFIRM"].includes(step.value)) {
    const missing=[...base];
    if (!detail.value?.material?.学位类别) missing.push("category");
    if (step.value!=="DENY" && !detail.value?.material?.授予日期) missing.push("awardDate");
    return missing;
  }
  return base;
});
const numeric = ["score","expected","present","yes","no","abstain"];
const search = ref("");
const batchFilter = ref("");
const batches = computed(()=>[...new Set(current.value.map(r=>r.evaluationBatch).filter(Boolean))].sort());
const outdated = ref(false);
const teacherView=computed(()=>session.user?.role==="TEACHER");
const handled=ref([]);
const teacherRole=ref("导师审核");
const mentorList=computed(()=>teacherView.value && teacherRole.value==="导师审核");
const searchHint=computed(()=>mentorList.value ? "搜索姓名、学号或论文题目" : "搜索论文、学号、阶段或推荐批次");
const serviceHandled=computed(()=>handled.value.filter(r=>serviceStages[props.service].includes(r.stage) && r.task===teacherRole.value));
const current = computed(() => rows.value.filter(r => serviceStages[props.service].includes(r.stage) && (!teacherView.value || r.myTask===teacherRole.value)));
const serviceInfo = services.find(s => s.id === props.service);
const filtered = computed(() => {
  const term = search.value.trim().toLowerCase();
  let list = all.value ? (teacherView.value ? serviceHandled.value : rows.value) : current.value;
  if (!all.value && props.service==="evaluation" && batchFilter.value) list=list.filter(r=>r.evaluationBatch===batchFilter.value);
  if (!all.value && props.service==="defense" && defensePart.value!=="全部答辩") {
    list = list.filter(r => (["博士预答辩","预答辩结论登记"].includes(r.stage)) === (defensePart.value==="预答辩"));
  }
  return list.filter(r =>
    [r.title, r.studentName || "", r.student, r.stage, r.recommendedBatch || "",r.evaluationBatch || ""].some(value => String(value).toLowerCase().includes(term)));
});
const voteTotal = computed(() => ["yes","no","abstain"].reduce((sum,k) => sum + Number(form[k] || 0),0));
function back() { if (route.query.paper || route.query.start) router.replace({path:route.path}); outdated.value = false; error.value = ""; detail.value = null; creating.value = false; clearForm(); }
function clearForm() { attachments.value=[]; supplement.value=null; file.value=null; confirming.value=false; extra.value = []; reviewItems.value=[]; for (const key of Object.keys(form)) delete form[key]; }
const reportSteps = ["SAVE_REPORT","REPORT"];
function prepareForm(previous) {
  if (reportSteps.includes(step.value) && reportSteps.includes(previous)) return;
  clearForm();
  if (isApplication.value && detail.value) {
    const prev=detail.value.forms?.[0] || {};
    Object.assign(form,{level:prev.degree_level || "",title:detail.value.thesis.title,titleEn:prev.title_en || "",type:prev.thesis_type_code || "",
      source:prev.topic_source_code || "",keywords:(prev.keywords || []).join("；")});
  }
  if (step.value==="REVIEW") reviewItems.value=[{}];
  if (["INTAKE","INTAKE_BACK"].includes(step.value)) form.batch=detail.value?.thesis.recommendedBatch || "";
  if (step.value==="VOTE") form.batch=detail.value?.thesis.evaluationBatch;
  if (reportSteps.includes(step.value)) {
    form.reportStudent=detail.value.material.报盘学号 || detail.value.thesis.student;
    form.reportCategory=detail.value.material.报盘学位类别 || detail.value.material.学位类别 || "";
    form.reportDate=detail.value.material.报盘授予日期 || detail.value.material.授予日期 || "";
  }
  if (reportSteps.includes(step.value)) form.payload = detail.value?.material?.报盘填报内容 || "";
}
watch(step, (_, previous) => prepareForm(previous), { flush: "sync" });
async function run(fn) {
  if (busy.value) return;
  busy.value = true; error.value = ""; notice.value = "";
  try { await fn(); } catch (e) {
    error.value = e.message;
    if (e.code === "STALE_VERSION" || e.code === "STALE_STAGE") outdated.value = true;
  } finally { busy.value = false; }
}
async function load() {
  rows.value=await request(path);
  if (teacherView.value) handled.value=await request(path+"/handled");
  if (studentView.value) advisor.value=await request(path+"/advisor");
}
async function refreshAdvisor() {
  advisor.value = await request(path + "/advisor");
  confirming.value = false;
  outdated.value = false;
}
async function open(id) {
  const next = await request(path + "/" + encodeURIComponent(id));
  outdated.value = false; creating.value = false; detail.value = next; step.value = next.actions[0]?.code || ""; prepareForm();
}
async function save() {
  await run(async () => {
    let createdId;
    if (creating.value) {
      createdId = await request(path,sendOptions({...form,expectedAdvisor:advisor.value?.teacherId}));
      confirming.value=false;
      creating.value = false;
    } else {
      const id = detail.value.thesis.id;
      const data = { ...form, version: detail.value.version };
      if (studentView.value && detail.value.advisor) data.expectedAdvisor=detail.value.advisor.teacherId;
      if (step.value === "REVIEW") {
        data.reviewItemCount=String(reviewItems.value.length);
        reviewItems.value.forEach((item,i)=>{
          data["itemCode"+i]=item.code;
          data["itemScore"+i]=item.score;
          data["itemOpinion"+i]=item.opinion;
        });
      }
      if (step.value === "REVISION") {
        data.itemCount = String(extra.value.length + 1);
        extra.value.forEach((row,i) => Object.entries(row).forEach(([k,v]) => { data[k + (i+1)] = v; }));
      }
      await request(path + "/" + encodeURIComponent(id) + "/" + step.value,sendOptions(data));
      if (fileLabel.value && step.value!=="REVIEW") { createdId=id; confirming.value=false; }
      else back();
    }
    notice.value = "已保存，可在办理记录中查看。";
    try {
      await load();
      if (createdId) {
        await router.replace({path:route.path,query:{paper:createdId}});
        await open(createdId);
      }
    } catch {
      error.value = "记录已保存，最新内容读取失败。请刷新列表，无需再次提交。";
    }
  });
}
async function readLinkedPaper(id) {
  if (typeof id !== "string" || !id) return;
  await open(id);
  await nextTick();
  locate();
}
function startSubmission() {
  if (route.query.start==="1" && studentView.value && !rows.value.length && props.service==="pre-defense") {
    creating.value=true; clearForm(); form.level="硕士";
  }
}
onMounted(() => run(async () => { await load(); startSubmission(); await readLinkedPaper(route.query.paper); }));
watch(() => route.query.start, () => { creating.value=false; startSubmission(); });
watch(() => route.query.paper, id => {
  if (id) run(() => readLinkedPaper(id));
  else { detail.value = null; creating.value = false; }
});
</script>
<template>
  <div class="degree-desk" :aria-busy="busy">
    <p v-if="error" class="notice error" role="alert">{{ error }}</p><p v-if="notice" class="notice" role="status">{{ notice }}</p>
    <button v-if="outdated && creating" :disabled="busy" @click="run(refreshAdvisor)">刷新导师并重新核对</button>
    <button v-if="outdated && detail" :disabled="busy" @click="run(() => open(detail.thesis.id))">放弃本页填写，读取最新记录</button>
    <TrainingSummaryInbox v-if="service === 'defense' && session.user?.role === 'ADMIN' && !creating" :student-id="detail?.thesis.student || ''" />
    <template v-if="!creating && !detail">
      <MyDegreeProgress v-if="studentView && !busy && !error" :records="rows" />
      <div class="desk-head"><h2 v-if="!studentView">{{ service === 'evaluation' && !all ? '上会论文清单' : '论文办理记录' }}</h2>
        <button :disabled="busy" aria-label="刷新列表" @click="run(load)"><AppIcon name="refresh" :size="16"/> 刷新</button>
      </div>
      <template v-if="!studentView">
      <div v-if="teacherView && service==='review'" class="defense-filters" aria-label="办理身份">
        <button v-for="role in ['导师审核','专家评阅']" :key="role" :aria-pressed="teacherRole===role" @click="teacherRole=role">
          {{ role==='导师审核' ? '我的指导学生' : '我受邀的评阅' }}</button>
      </div>
      <div class="desk-tools">
        <div class="scope" aria-label="记录范围"><button :aria-pressed="!all" @click="all=false">{{ teacherView ? "我的待办" : "本环节" }} <b>{{ current.length }}</b></button>
          <button :aria-pressed="all" @click="all=true">{{ teacherView ? "我的已办" : "全部阶段" }} <b>{{ teacherView ? serviceHandled.length : rows.length }}</b></button></div>
        <label class="search"><AppIcon name="search" :size="17"/><input v-model="search" type="search" :aria-label="searchHint" :placeholder="searchHint"></label>
      </div>
      <label v-if="service==='evaluation' && !all && batches.length">上会批次
        <select v-model="batchFilter"><option value="">全部批次</option><option v-for="batch in batches" :key="batch">{{ batch }}</option></select>
      </label>
      <div v-if="service==='defense' && !all" class="defense-filters" aria-label="答辩类别">
        <button v-for="part in ['全部答辩','预答辩','正式答辩']" :key="part" :aria-pressed="part===defensePart" @click="defensePart=part">{{ part }}</button>
      </div>
      <table v-if="teacherView && all && filtered.length" class="records"><thead><tr><th>{{ mentorList ? "论文与学生" : "论文与学号" }}</th><th>我的办理</th><th>办理时间与意见</th></tr></thead>
        <tbody><tr v-for="r in filtered" :key="r.id"><td>{{ r.title }}<br><span v-if="mentorList">{{ r.studentName || "姓名未登记" }} · </span>{{ r.student }}</td><td>{{ r.task }} · {{ r.label }}</td>
          <td>{{ String(r.handledAt).replace('T',' ').slice(0,16) }}<br>{{ r.note }}</td></tr></tbody></table>
      <table v-else-if="filtered.length" class="records"><thead><tr><th>论文题目</th><th>{{ mentorList ? "姓名 / 学号" : "学号" }}</th><th>当前阶段</th></tr></thead>
        <tbody><tr v-for="r in filtered" :key="r.id"><td><button :disabled="busy" @click="run(() => open(r.id))">{{ r.title }}</button></td>
          <td :data-label="mentorList ? '学生' : '学号'"><span v-if="mentorList">{{ r.studentName || "姓名未登记" }}<br></span>{{ r.student }}</td><td><span class="stage">{{ r.stage }}</span><small v-if="r.myTask"> · {{ r.myTask }}</small><small v-if="service==='evaluation'"> · {{ r.evaluationBatch || "待审核材料" }}</small><small v-else-if="r.recommendedBatch"> · 推荐批次 {{ r.recommendedBatch }}</small></td></tr></tbody>
      </table>
      <div v-else-if="!error" class="empty"><span class="symbol"><AppIcon :name="search ? 'search' : serviceInfo.icon" :size="25"/></span>
        <h3>{{ busy ? '正在读取记录…' : search ? '没有匹配的论文' : teacherView ? (all ? '本环节暂无已办事项' : '本环节暂无待办事项') : all ? '暂无可查看的论文' : '本环节暂无论文' }}</h3>
        <p>{{ search ? '试试更短的题目关键词、学号或阶段名称。' : serviceInfo.entry }}</p>
        <button v-if="search" @click="search=''">清除搜索</button>
        <button v-else-if="!all && (teacherView ? serviceHandled.length : rows.length)" @click="all=true">{{ teacherView ? "查看我的已办" : "查看全部阶段" }} <AppIcon name="arrow" :size="15"/></button>
      </div>
      </template>
    </template>
    <button v-else class="back" :disabled="busy" @click="back"><AppIcon name="back" :size="16"/> 返回记录列表</button>
    <div v-if="creating" v-show="!confirming" class="intake-layout">
    <form @submit.prevent="reviewOrSave">
      <ApplicationFields :form="form" initial heading="毕业论文初审申请"/>
      <p class="route-note"><strong>指导教师　{{ advisor?.name || '待确定' }}</strong> {{ advisor?.teacherId || advisor?.message }}
        <RouterLink v-if="!advisor?.teacherId" to="/training/supervisor">查看培养关系</RouterLink></p>
      <p class="route-note">{{ form.level==='博士' ? '此申请将进入答辩管理，由管理员登记博士预答辩结论。' : '硕士由导师审核后送审，评阅及必要修改通过后直接进入学位评定。' }}</p>
      <h3 class="materials-heading">申请材料</h3>
      <ThesisFileField label="论文草稿文件" @selected="file=$event"/>
      <ApplicationAttachments v-model="attachments" :main-bytes="file?.size || 0"/>
      <small>论文与补充材料合计最大 5 MB。</small>
      <div class="form-draft"><button type="button" :disabled="busy" @click="draft(true)">暂存申请内容</button><button type="button" :disabled="busy" @click="draft(false)">读取暂存</button></div>
      <div><button :disabled="busy || !advisor?.teacherId">核对提交信息</button> <button type="button" :disabled="busy" @click="back">取消</button></div>
    </form>
    <aside class="checklist">
      <header><AppIcon name="list" :size="20"/><h3>提交前检查</h3></header>
      <ul><li v-for="(ok,label) in {'中文论文题目':!!form.title?.trim(),'论文分类与来源':!!(form.type?.trim() && form.source?.trim()),'论文关键词':!!form.keywords?.trim(),'论文文件':!!file}" :key="label">
        <span :class="{ready:ok}">{{ ok?'✓':'○' }}</span>{{ label }}</li></ul>
      <div><small>提交后流向</small><strong>{{ form.level==='博士'?'博士预答辩':'硕士导师审核' }}</strong></div>
      <small v-if="file">{{ file.name }} · {{ formatSize(file.size) }}</small>
    </aside></div>
    <section v-if="detail" v-show="!confirming">
      <DegreeProgress :detail="detail" in-detail @locate="locate" />
      <p v-if="detail.advisor" class="route-note">指导教师　{{ detail.advisor.name || detail.advisor.message }} {{ detail.advisor.teacherId }}</p>
      <p ref="info" tabindex="-1"><template v-if="teacherView && detail.advisor">学生姓名　{{ detail.thesis.studentName || "姓名未登记" }}　</template>学生学号　{{ detail.thesis.student }}</p>
      <details v-for="(record,i) in detail.forms" :key="record.application_id+':'+record.round_no" :open="i===0">
        <summary>{{ record.form_kind || '正式送审' }}申请表 · 第 {{ record.round_no }} 轮</summary>
        <dl><dt>中文论文题目</dt><dd>{{ record.title_zh || detail.thesis.title }}</dd><dt>英文论文题目</dt><dd>{{ record.title_en || '未填写' }}</dd>
        <dt>培养层次</dt><dd>{{ record.degree_level || '未记录' }}</dd><dt>论文类型</dt><dd>{{ record.thesis_type_code }}</dd><dt>选题来源</dt><dd>{{ record.topic_source_code }}</dd>
        <dt>关键词</dt><dd>{{ record.keywords.join('、') || '未记录' }}</dd><dt>提交时间</dt><dd>{{ String(record.submitted_at).replace('T',' ').slice(0,19) }}</dd>
        <template v-if="record.recommendation"><dt>推荐送审批次</dt><dd>{{ record.batch_code }}</dd><dt>推荐意见</dt><dd>{{ record.recommendation }}</dd><dt>推荐人及时间</dt><dd>{{ record.recommended_by }} · {{ String(record.recommended_at).replace('T',' ').slice(0,16) }}</dd></template>
        <template v-for="f in detail.files.filter(f=>f.file_id===record.attachment_id || f.file_id===record.supplement_id || record.supplement_ids?.includes(f.file_id))" :key="f.file_id"><dt>{{ f.purpose }}</dt><dd><a :href="downloadPath+'/'+detail.thesis.id+'/files/'+f.file_id" download>{{ f.file_name }}</a></dd></template></dl>
      </details>
      <section v-if="detail.files?.length" class="file-receipts">
        <h3>材料提交回执</h3>
        <article v-for="f in detail.files" :key="f.file_id">
          <div><strong>{{ f.purpose }}</strong><span v-if="f.file_id===detail.thesis.attachment">当前论文版本</span>
          <p>{{ f.file_name }} · {{ formatSize(f.size_bytes) }}</p>
          <small>{{ String(f.submitted_at).replace("T"," ").slice(0,19) }} 收件 · 编号 {{ f.file_id }}</small></div>
          <a :href="downloadPath+'/'+detail.thesis.id+'/files/'+f.file_id" download>下载原件</a>
        </article>
      </section>
      <p v-else>历史材料编号　{{ detail.thesis.attachment }}</p>
      <dl v-if="Object.keys(detail.material).length"><template v-for="(value,key) in detail.material" :key="key"><dt>{{ key }}</dt><dd>{{ value }}</dd></template></dl>
      <details v-if="detail.responses.length"><summary>论文修改与逐项回应</summary>
        <ol><li v-for="(r,i) in detail.responses" :key="i">{{ r.version_no }} · {{ r.source_opinion_locator }} → {{ r.change_location }}<p>{{ r.response_text }}</p><a v-if="r.feedback_file_id" :href="downloadPath+'/'+detail.thesis.id+'/files/'+r.feedback_file_id" download>下载本轮反馈说明</a></li></ol>
      </details>
      <details v-if="detail.predefenses?.length"><summary>博士预答辩记录（{{ detail.predefenses.length }}）</summary>
        <ol><li v-for="entry in detail.predefenses" :key="entry.round_no">
          <p v-if="entry.defense_at">{{ String(entry.defense_at).replace("T"," ") }} · {{ entry.predefense_venue }} · 专家 {{ entry.panel }}</p><strong>第 {{ entry.round_no }} 轮 · {{ entry.conclusion }}</strong><p>{{ entry.opinion }}</p>
          <a v-if="entry.attachment_id && detail.files.some(f=>f.file_id===entry.attachment_id)" :href="downloadPath+'/'+detail.thesis.id+'/files/'+entry.attachment_id" download>下载本轮结论附件</a>
        </li></ol></details>
      <details v-if="detail.reviews?.length" open><summary>已提交的评阅意见（{{ detail.reviews.length }}）</summary>
        <ul><li v-for="r in detail.reviews" :key="r.review_id"><strong>第 {{ r.review_round }} 轮 · {{ r.expert_group_code }} · {{ r.result }}</strong><span v-if="r.total_score!=null"> · {{ r.total_score }} 分</span><p>{{ r.opinion }}</p><small v-if="r.assignment_evidence">专家安排核验依据 · {{ r.assignment_evidence }}</small>
          <ol v-if="r.items?.length"><li v-for="item in r.items" :key="item.item_id">{{ item.item_code }} · {{ item.score }} 分 · {{ item.opinion }}</li></ol>
          <a v-if="r.conclusion_attachment_id" :href="downloadPath+'/'+detail.thesis.id+'/files/'+r.conclusion_attachment_id" download>下载本轮评阅结论</a></li></ul>
      </details>
      <details v-if="detail.votes?.length" open><summary>会议表决记录（{{ detail.votes.length }}）</summary>
        <ul><li v-for="v in detail.votes" :key="v.vote_id"><strong>{{ v.meeting_session_no }} · {{ v.decision }}</strong><p>{{ String(v.meeting_at || "").replace("T"," ").slice(0,16) }} · 应到 {{ v.expected_count ?? "未登记" }} 人，实到 {{ v.actual_count }} 人 · 同意 {{ v.agree_count }} 票，反对 {{ v.against_count }} 票，弃权 {{ v.abstain_count }} 票</p></li></ul>
      </details>
      <details v-if="detail.submissions?.length">
        <summary>报盘提交记录（{{ detail.submissions.length }}）</summary>
        <ol><li v-for="r in detail.submissions" :key="r.round_no">
          <strong>第 {{ r.round_no }} 轮 · {{ r.action_code === 'CONFIRM' ? '已确认' : r.action_code === 'RETURN_REPORT' ? '退回补充' : '已提交' }}</strong>
          <p>{{ String(r.submitted_at).replace("T"," ").slice(0,16) }} · {{ r.content }}</p><p v-if="r.report_student">{{ r.report_student }} · {{ r.report_category }} · {{ r.award_date }}</p><p v-if="r.opinion">处理意见：{{ r.opinion }}</p>
        </li></ol>
      </details>
      <details v-if="detail.history.length"><summary>办理历史（{{ detail.history.length }}）</summary><ol><li v-for="h in detail.history" :key="h.created_at">
        <strong>{{ h.stage_after }}</strong> · {{ String(h.created_at).replace("T"," ").slice(0,16) }}<p>{{ h.opinion }}</p></li></ol></details>
      <form v-if="detail.actions.length" ref="workForm" v-show="!confirming" tabindex="-1" @submit.prevent="reviewOrSave">
        <h3>办理此论文</h3>
        <label>办理操作<select v-model="step"><option v-for="a in detail.actions" :key="a.code" :value="a.code">{{ a.label }}</option></select></label>
        <ApplicationFields v-if="isApplication" :form="form" :initial="step==='RESUBMIT'" :level="detail.forms?.[0]?.degree_level" :heading="step==='APPLY'?'正式答辩申请':step==='SUBMIT'?'论文送审申请':'论文草稿补正'"/>
        <ThesisFileField v-if="fileLabel" :key="step" :label="fileLabel" @selected="file=$event" />
        <template v-if="isApplication"><ApplicationAttachments v-model="attachments" :main-bytes="file?.size || 0"/>
          <small>论文与补充材料合计最大 5 MB。</small><div class="form-draft"><button type="button" :disabled="busy" @click="draft(true)">暂存申请内容</button><button type="button" :disabled="busy" @click="draft(false)">读取暂存</button></div></template>
        <label v-for="f in actionFields.filter(k=>!['attachment','minutes','type','source'].includes(k))" :key="f">{{ f==='score' && step!=='REVIEW' ? '答辩成绩（0–100）' : fields[f] }}
          <select v-if="f==='verifiedLevel'" v-model="form[f]" required><option disabled value="">按学籍材料核对</option><option>硕士</option><option>博士</option></select>
          <select v-else-if="['training','credits'].includes(f)" v-model="form[f]" required><option disabled value="">请选择</option><option>已通过</option><option>未通过</option></select>
          <select v-else-if="f==='sourceId'" v-model="form[f]" required><option v-for="s in detail.sources" :key="s.id" :value="s.id">{{ s.opinion }}</option></select>
          <select v-else-if="step==='VOTE' && f==='result'" v-model="form[f]" required><option>同意授予</option><option>暂缓</option><option>不同意授予</option></select>
          <textarea v-else-if="f==='payload'" v-model="form[f]" required maxlength="4000"/>
          <input v-else v-model="form[f]" :readonly="step==='VOTE' && f==='batch'" :type="['awardDate','reportDate'].includes(f) ? 'date' : f==='date' ? 'datetime-local' : numeric.includes(f) ? 'number':'text'"
            :step="f==='score'?0.01:undefined" :min="f==='present'?1:numeric.includes(f)?0:undefined" :max="f==='score'?100:undefined" required>
        </label>
        <template v-if="step==='REVIEW'">
          <fieldset v-for="(item,i) in reviewItems" :key="i"><legend>分项评阅 {{ i+1 }}</legend>
            <label>评价项目<input v-model.trim="item.code" required maxlength="100"></label>
            <label>分项评分<input v-model="item.score" required type="number" min="0" max="100" step=".01"></label>
            <label>分项意见<textarea v-model.trim="item.opinion" required maxlength="4000"/></label>
            <button v-if="reviewItems.length>1" type="button" @click="reviewItems.splice(i,1)">移除此项目</button>
          </fieldset>
          <button v-if="reviewItems.length<50" type="button" @click="reviewItems.push({})">增加评阅项目</button>
        </template>
        <template v-if="step==='REVISION'">
          <ThesisFileField optional label="修改反馈说明附件（选填）" @selected="supplement=$event"/>
          <fieldset v-for="(row,i) in extra" :key="i"><legend>意见回应 {{ i+2 }}</legend>
            <label>原意见<select v-model="row.sourceId" required><option v-for="s in detail.sources" :key="s.id" :value="s.id">{{ s.opinion }}</option></select></label>
            <label v-for="f in ['locator','location','response']" :key="f">{{ fields[f] }}<input v-model="row[f]" required></label>
            <button type="button" @click="extra.splice(i,1)">移除此回应</button>
          </fieldset>
          <button v-if="extra.length<49" type="button" @click="extra.push({})">添加一条回应</button>
        </template>
        <p v-if="step==='VOTE'" class="count" role="status">已录入 {{ voteTotal }} 票 · 实到 {{ form.present || 0 }} 人<span v-if="form.present && voteTotal!==Number(form.present)">，合计须与实到人数相等</span></p>
        <label>办理说明<textarea v-model="form.note" required maxlength="4000"/></label>
        <button :disabled="busy || outdated || (step==='VOTE' && voteTotal!==Number(form.present))">{{ fileLabel ? '核对提交信息' : '提交办理' }}</button>
      </form>
    </section>
    <section v-if="confirming" class="confirm" aria-label="提交前核对">
      <h3 ref="confirmHeading" tabindex="-1">请核对本次提交</h3><dl>
        <dt>论文题目</dt><dd>{{ isApplication ? form.title : detail?.thesis.title }}</dd>
        <template v-if="studentView && (isApplication || step==='REVISION')"><dt>指导教师</dt><dd>{{ (creating ? advisor : detail?.advisor)?.name }} · {{ (creating ? advisor : detail?.advisor)?.teacherId }}</dd></template>
        <template v-if="creating"><dt>培养层次</dt><dd>{{ form.level }}</dd></template>
        <template v-if="isApplication"><dt>申请人</dt><dd>{{ session.user?.profile?.name }} · {{ session.user?.businessId }}</dd><dt>英文论文题目</dt><dd>{{ form.titleEn || '未填写' }}</dd><dt>论文类型</dt><dd>{{ form.type }}</dd><dt>选题来源</dt><dd>{{ form.source }}</dd><dt>关键词</dt><dd>{{ form.keywords }}</dd><dt v-if="attachments.length">补充材料（{{ attachments.length }} 份）</dt><dd v-if="attachments.length"><ul><li v-for="(item,i) in attachments" :key="i">{{ item.name }} · {{ formatSize(item.size) }}</li></ul></dd></template>
        <dt>提交事项</dt><dd>{{ creating ? "首次提交论文草稿" : detail?.actions.find(a=>a.code===step)?.label }}</dd>
        <template v-if="step==='REVIEW'"><dt>分项评阅</dt><dd><ol><li v-for="(item,i) in reviewItems" :key="i">{{ item.code }} · {{ item.score }} 分 · {{ item.opinion }}</li></ol></dd></template>
        <template v-if="step==='REVISION' && supplement"><dt>修改反馈说明</dt><dd>{{ supplement.name }}</dd></template>
        <dt>文件</dt><dd>{{ file?.name }} · {{ formatSize(file?.size || 0) }}</dd>
        <template v-for="k in actionFields.filter(k=>form[k] && !creating && !['type','source'].includes(k))" :key="k"><dt>{{ fields[k] }}</dt><dd>{{ k==='sourceId' ? detail.sources.find(s=>s.id===form[k])?.opinion : form[k] }}</dd></template>
        <template v-if="form.note"><dt>办理说明</dt><dd>{{ form.note }}</dd></template>
      </dl>
      <p>确认后将归档此版本，并记录提交时间。</p>
      <div><button :disabled="busy" @click="confirming=false">返回修改</button>
        <button class="primary" :disabled="busy || outdated" @click="save">{{ busy ? "正在提交…" : "确认并正式提交" }}</button></div>
    </section>
  </div>
</template>
<style scoped>
.intake-layout{display:grid;grid-template-columns:minmax(0,1fr) minmax(180px,21%);gap:20px;align-items:start}
.checklist{border:1px solid var(--blue-line);border-radius:12px;background:linear-gradient(150deg,var(--blue-soft),var(--blue-wash));padding:18px;position:sticky;top:16px;color:var(--blue-deep)}
.checklist header{display:flex;align-items:center;gap:8px}.checklist h3{margin:0;font-size:1rem}.checklist ul{list-style:none;padding:0;margin:14px 0}.checklist li{display:flex;align-items:center;gap:8px;font-size:.88rem;margin:9px 0}.checklist li span{color:var(--muted)}.checklist .ready{color:var(--blue);font-weight:700}.checklist div{border-top:1px solid var(--blue-line);padding-top:10px}.checklist small,.checklist strong{display:block;overflow-wrap:anywhere;margin-top:4px}
@media(max-width:1100px){.intake-layout{grid-template-columns:minmax(0,1fr)}.checklist{position:static}.checklist ul{display:flex;gap:12px;flex-wrap:wrap}}

.degree-desk form{max-width:58rem}.materials-heading{grid-column:1/-1}.form-draft{grid-column:1/-1;flex-wrap:wrap;padding-top:6px}.degree-desk>form>small{grid-column:1/-1;color:var(--muted)}

.confirm,.file-receipts{margin:20px 0;padding:18px;border:1px solid var(--blue-line);border-radius:10px}
.confirm div,.file-receipts article{display:flex;align-items:center;justify-content:space-between;gap:12px}.file-receipts article{padding:13px 0;border-top:1px solid var(--line);margin-top:10px}.file-receipts article p{margin:.4em 0}.file-receipts span{margin-left:10px;color:var(--blue);font-size:.82rem}.file-receipts small{color:var(--muted)}.file-receipts a{white-space:nowrap;color:var(--blue);font-weight:600}

.defense-filters{display:flex;flex-wrap:wrap;gap:8px;margin-bottom:16px}.defense-filters button[aria-pressed=true]{background:var(--blue-deep);color:white}
.route-note{grid-column:1/-1;margin:0;padding:10px 14px;border-left:3px solid var(--blue);background:var(--blue-wash);color:var(--blue-deep)}

.degree-desk { color:var(--ink); background:white; border:1px solid var(--line); border-radius:14px; padding:clamp(16px,2.5vw,32px); box-shadow:0 4px 20px #193c5308; min-width:0; }
.desk-head,.desk-tools,.scope,.search,.degree-desk button { display:flex; align-items:center; gap:8px; }
.desk-head,.desk-tools { gap:12px; flex-wrap:wrap; }
.desk-head h2 { margin:0 auto 0 0; font-size:1.2rem; }
.desk-tools { justify-content:space-between; padding:20px 0 16px; }
button,input,textarea,select { font:inherit; }
.degree-desk button { cursor:pointer; padding:8px 13px; color:var(--blue-deep); background:white; border:1px solid var(--line-strong); border-radius:7px; }
button:hover { background:var(--blue-wash); }
button:disabled { opacity:.55; cursor:wait; }
.degree-desk :focus-visible { outline:3px solid var(--focus); outline-offset:2px; }
.scope { border-radius:8px; padding:3px; gap:2px; background:var(--blue-soft); }
.scope button { background:transparent; border-color:transparent; padding:6px 9px; color:var(--muted); }
.scope button[aria-pressed=true] { background:white; border-color:var(--line); color:var(--blue-deep); box-shadow:0 1px 4px #1b405720; }
.scope b { font-size:.8rem; font-variant-numeric:tabular-nums; }
.search { color:var(--muted); padding:0 10px; min-height:38px; border:1px solid var(--line-strong); border-radius:7px; }
.search input { width:13em; min-width:0; border:0; background:transparent; color:var(--ink); }
.records { width:100%; border-collapse:collapse; font-size:.91rem; }
.records th,.records td { text-align:left; padding:13px 12px; border-bottom:1px solid var(--line); }
.records th { background:var(--blue-wash); color:var(--muted); font-weight:600; }
.records tr:hover td { background:var(--blue-wash); }
.records td:first-child { width:52%; }
.records td button { color:var(--blue); font-weight:600; text-align:left; background:none; border:0; padding:4px 0; overflow-wrap:anywhere; }
.stage { display:inline-block; background:var(--blue-soft); color:var(--blue-deep); border-radius:5px; padding:3px 8px; font-size:.84rem; }
.empty { text-align:center; padding:clamp(25px,5vw,58px) 12px; border:1px dashed var(--blue-line); border-radius:9px; background:var(--blue-wash); }
.empty h3 { margin:14px 0 5px; font-size:1.08rem; }.empty p { margin:0; color:var(--muted); line-height:1.7; }.empty button { margin:15px auto 0; }
.symbol { display:inline-grid; place-items:center; width:48px; height:48px; border-radius:12px; background:var(--blue-soft); color:var(--blue); }
.back { margin-bottom:20px; }
section,form { overflow-wrap:anywhere; }
section h3, form h3 { margin:0; font-size:1.22rem; }section p { line-height:1.6; }
form { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:16px; max-width:50rem; }
form h3,form div,form fieldset,form label:has(textarea),form .count { grid-column:1/-1; }
form label { display:grid; gap:6px; align-content:start; font-size:.93rem; font-weight:550; }
form input,form textarea,form select { width:100%; min-width:0; border:1px solid var(--line-strong); background:white; padding:10px; border-radius:6px; color:var(--ink); }
textarea { min-height:78px; resize:vertical; }
form button { justify-self:start; align-self:end; }form div:has(> button) { display:flex; gap:8px;flex-wrap:wrap; }
form button:not([type=button]),.degree-desk .primary { color:white; background:var(--blue-deep); }
section form { margin-top:22px; border-top:1px solid var(--line); padding-top:20px; }
details { border-top:1px solid var(--line); padding:12px 0; }
summary { cursor:pointer; font-weight:600; }
dl { display:grid; grid-template-columns:minmax(6em,auto) 1fr; background:var(--blue-wash); gap:8px 16px; padding:16px; border-radius:8px; }dt { color:var(--muted); }dd { margin:0; }
li p,dd { white-space:pre-wrap; overflow-wrap:anywhere; }
.notice,.count { padding:10px 14px; border-radius:6px; background:var(--blue-soft); color:var(--blue-deep); }
.error { background:var(--rust-soft); color:var(--rust); }
@media (max-width:650px) {
  form { grid-template-columns:minmax(0,1fr); }
  .search { width:100%; }.search input { width:100%; }
  .records, .records tbody { display:block; }
  .records thead { position:absolute; width:1px; height:1px; overflow:hidden; clip-path:inset(50%); }
  .records tr { display:grid; grid-template-columns:1fr auto; gap:4px; border-top:1px solid var(--line); padding:10px 0; }
  .records td { padding:2px 0; border:0; align-self:center; }
  .records td:first-child { width:auto; grid-column:1/-1; }
  .records td[data-label]::before { content:attr(data-label) " "; color:var(--muted); }
}
</style>
