<script setup>
import { computed, onMounted, ref } from "vue";
import ActionButton from "../../components/ActionButton.vue";
import M4Status from "./M4Status.vue";
import { focusM4Target } from "./focusTarget.js";
import M4Fields from "./M4Fields.vue";
import M4ScopeBar from "./M4ScopeBar.vue";
import { useM4Workspace } from "./useM4Workspace.js";
import "./workflow.css";

const { scopes, scopeIndex, busy, message, error, api, run, can, loadGrants } = useM4Workspace();
const materials = () => [{ code: "", type: "", ref: "" }];
const emptyApplication = () => ({ catalogEntryId: "", sourceApplicationNo: "", candidateId: "", tutorId: "",
  planGroup: "", materialVersion: 1, materials: materials() });
const catalogs = ref([]);
const apps = ref([]);
const detail = ref(null);
const detailTitle = ref(null);
const receivePanel = ref(null);
const application = ref(emptyApplication());
const conditionCatalog = ref("");
const conditions = ref([]);
const currentConditions = ref([]);
const condition = ref({ minimum: 60, maxShortlist: "", extra: "", sourceRef: "" });
const review = ref({ result: "PASSED", score: "", evidence: "" });
const shortlist = ref({ ruleId: "", shortlisted: true, conditionsMet: false, evidence: "" });
const exam = ref({ result: "QUALIFIED", schemeRef: "", components: [{ code: "", score: "", maxScore: "" }] });
const app = computed(() => detail.value?.application);
const currentReview = computed(() => detail.value?.reviews.find((item) => item.material_batch_version === app.value?.material_version));
const currentExam = computed(() => detail.value?.assessments.find((item) => item.review_id === currentReview.value?.review_id));

const applicationFields = computed(() => [
  { key: "catalogEntryId", label: "现行博士目录", emptyLabel: "选择目录", options: catalogs.value.map((item) =>
    [item.catalog_entry_id, item.major_name + " · 版本 " + item.version_no]) },
  { key: "sourceApplicationNo", label: "来源申请编号", maxlength: 64 },
  { key: "candidateId", label: "来源考生标识", maxlength: 32 },
  { key: "tutorId", label: "报考导师标识（学术学位必填）", maxlength: 32, required: false },
  { key: "planGroup", label: "实际计划分组", maxlength: 64 },
  { key: "materialVersion", label: "材料批次版本", type: "number", min: 1 },
]);
const materialFields = [
  { key: "code", label: "材料编号", maxlength: 32 }, { key: "type", label: "材料类别", maxlength: 32 },
  { key: "ref", label: "受控材料索引", maxlength: 255 },
];
const conditionFields = [
  { key: "minimum", label: "材料评议最低分", type: "number", min: 0, max: 100, step: "0.01" },
  { key: "maxShortlist", label: "入围人数上限", type: "number", min: 0 },
  { key: "extra", label: "其他入围条件", type: "textarea", maxlength: 2000, required: false },
  { key: "sourceRef", label: "条件来源依据", maxlength: 255 },
];
const componentFields = [
  { key: "code", label: "分项编号", maxlength: 32 },
  { key: "score", label: "分项得分", type: "number", min: 0, max: 100, step: "0.01" },
  { key: "maxScore", label: "分项满分", type: "number", min: 0.01, max: 100, step: "0.01" },
];
const status = { PASSED: "通过", FAILED: "不通过", SHORTLISTED: "入围", NOT_SHORTLISTED: "未入围", PENDING: "待决定" };
const examStatus = { QUALIFIED: "合格", NOT_QUALIFIED: "不合格", ABSENT: "缺考" };
const formatTime = (time) => time ? String(time).replace("T", " ") : "—";

async function conditionsFor(catalogEntryId) { return api("/doctoral/conditions", { params: { catalogEntryId } }); }
async function listConditions() {
  conditions.value = conditionCatalog.value ? await conditionsFor(conditionCatalog.value) : [];
}
async function listApplications() { apps.value = await api("/doctoral/applications"); }
function reload() {
  return run(async () => {
    detail.value = null;
    application.value = emptyApplication();
    catalogs.value = [];
    apps.value = [];
    conditions.value = [];
    if (!await loadGrants("DOCTOR_VIEW")) return;
    [catalogs.value] = await Promise.all([api("/published-catalog", { params: { level: "DOCTOR" } }), listApplications()]);
    conditionCatalog.value = catalogs.value[0]?.catalog_entry_id ?? "";
    await listConditions();
  });
}
async function open(id) {
  detail.value = await api("/doctoral/applications/" + id);
  currentConditions.value = (await conditionsFor(app.value.catalog_entry_id)).filter((row) => row.condition_status === "CONFIRMED");
  review.value = { result: "PASSED", score: "", evidence: "" };
  shortlist.value = { ruleId: currentConditions.value[0]?.screening_rule_id ?? "",
    shortlisted: true, conditionsMet: false, evidence: "" };
  const old = currentExam.value;
  exam.value = old ? { result: old.assessment_result, schemeRef: old.scheme_ref,
    components: detail.value.components.filter((c) => c.assessment_id === old.assessment_id)
      .map((c) => ({ code: c.component_code, score: c.score, maxScore: c.max_score })) }
    : { result: "QUALIFIED", schemeRef: "", components: [{ code: "", score: "", maxScore: "" }] };
  if (!exam.value.components.length) exam.value.components.push({ code: "", score: "", maxScore: "" });
}
function receive() {
  return run(async () => {
    const id = await api("/doctoral/applications/import", { method: "POST", json: application.value });
    await listApplications();
    await open(id);
    application.value = emptyApplication();
    message.value = "已接收博士申请及材料批次。";
  });
}
function inspect(id) {
  return run(async () => {
    await open(id);
    await focusM4Target(detailTitle);
  });
}
function supplement() {
  const current = app.value;
  application.value = { catalogEntryId: current.catalog_entry_id, sourceApplicationNo: current.source_application_no,
    candidateId: current.candidate_id, tutorId: current.tutor_id ?? "", planGroup: current.plan_group,
    materialVersion: current.material_version + 1,
    materials: detail.value.materials.filter((m) => m.material_batch_version === current.material_version)
      .map((m) => ({ code: m.material_code, type: m.material_type, ref: m.material_ref })) };
  if (receivePanel.value) receivePanel.value.open = true;
  void focusM4Target(receivePanel, "summary");
}
function createCondition() {
  return run(async () => {
    await api("/doctoral/conditions", { method: "POST", json: { ...condition.value, catalogEntryId: conditionCatalog.value } });
    await listConditions();
    message.value = "已保存入围条件草稿。";
  });
}
function changeCondition(item, action) {
  return run(async () => {
    await api("/doctoral/conditions/" + item.screening_rule_id + "/" + action, { method: "POST" });
    await listConditions();
    if (app.value) await open(app.value.application_id);
    message.value = "已更新入围条件状态。";
  });
}
function act(endpoint, payload, done) {
  return run(async () => {
    const id = app.value.application_id;
    await api("/doctoral/applications/" + id + "/" + endpoint, { method: "POST", json: payload });
    await listApplications();
    await open(id);
    message.value = done;
  });
}
const reviewNow = () => act("material-review", { ...review.value, materialVersion: app.value.material_version,
  score: review.value.score === "" ? null : review.value.score }, "已登记材料评议。");
const shortlistNow = () => act("shortlist", { ...shortlist.value, reviewId: currentReview.value.review_id }, "已登记入围结论。");
const assess = () => act("assessments", { ...exam.value, reviewId: currentReview.value.review_id,
  expectedVersion: currentExam.value?.assessment_version ?? 0,
  components: exam.value.result === "ABSENT" ? [] : exam.value.components }, "已保存综合考核版本。");
onMounted(reload);
</script>

<template>
  <section class="m4-workspace">
    <M4ScopeBar v-model="scopeIndex" :scopes :busy :message :error @refresh="reload">
      <h2>博士普通招考</h2>
    </M4ScopeBar>
    <template v-if="can('DOCTOR_VIEW')">
      <details v-if="can('DOCTOR_RECEIVE')" ref="receivePanel" class="m4-disclosure">
        <summary class="m4-focus-target">{{ application.materialVersion > 1 ? "接收补正后的完整材料批次" : "接收博士普通招考申请" }}</summary>
        <form class="m4-form" @submit.prevent="receive">
          <M4Fields v-model="application" :fields="applicationFields" :disabled="busy" />
          <fieldset v-for="(_, i) in application.materials" :key="i" class="m4-span m4-form">
            <legend>材料 {{ i + 1 }}</legend>
            <M4Fields v-model="application.materials[i]" :fields="materialFields" :disabled="busy" />
            <ActionButton v-if="application.materials.length > 1" :disabled="busy" @click="application.materials.splice(i, 1)">移除此项</ActionButton>
          </fieldset>
          <ActionButton :disabled="busy || application.materials.length >= 40" @click="application.materials.push({ code: '', type: '', ref: '' })">添加材料</ActionButton>
          <button type="submit" class="action-button action-button--primary" :disabled="busy || !catalogs.length">接收申请与材料</button>
        </form>
      </details>
      <details class="m4-disclosure">
        <summary>入围条件</summary>
        <label class="m4-inline">博士目录<select v-model.number="conditionCatalog" :disabled="busy" @change="run(listConditions)">
          <option v-for="item in catalogs" :key="item.catalog_entry_id" :value="item.catalog_entry_id">{{ item.major_name }}</option>
        </select></label>
        <form v-if="can('DOCTOR_CONDITION_DRAFT')" class="m4-form" @submit.prevent="createCondition">
          <M4Fields v-model="condition" :fields="conditionFields" :disabled="busy" />
          <button type="submit" class="action-button action-button--primary" :disabled="busy || !conditionCatalog">保存条件草稿</button>
        </form>
        <ul v-if="conditions.length"><li v-for="item in conditions" :key="item.screening_rule_id">
          版本 {{ item.version_no }} · 最低 {{ item.minimum_review_score }} 分 · 最多 {{ item.max_shortlist_count }} 人
          · {{ { DRAFT: "草拟", CONFIRMED: "已确认", DISABLED: "已停用" }[item.condition_status] }} · {{ item.source_ref }}
          <ActionButton v-if="can('DOCTOR_CONDITION_CONFIRM') && item.condition_status === 'DRAFT'" :disabled="busy" @click="changeCondition(item, 'confirm')">确认条件</ActionButton>
          <ActionButton v-if="can('DOCTOR_CONDITION_CONFIRM') && item.condition_status === 'CONFIRMED'" :disabled="busy" @click="changeCondition(item, 'disable')">停用条件</ActionButton>
        </li></ul>
      </details>
      <h3>博士申请名单</h3>
      <p v-if="!apps.length && !busy && !error" class="m4-empty">当前范围没有普通招考申请。可切换办理范围，或展开「接收博士普通招考申请」。</p>
      <div v-else-if="apps.length" class="m4-scroll" tabindex="0" role="region" aria-label="博士申请名单表格"><table class="m4-table">
        <thead><tr><th scope="col">考生标识</th><th scope="col">专业</th><th scope="col">计划分组</th><th scope="col">材料批次</th><th scope="col">材料评议和入围</th><th scope="col">操作</th></tr></thead>
        <tbody><tr v-for="row in apps" :key="row.application_id">
          <td>{{ row.candidate_id }}</td><td>{{ row.major_name }}</td><td>{{ row.plan_group }}</td><td>{{ row.material_version }}</td>
          <td><div class="m4-actions">
            <M4Status :code="row.material_review_result || 'PENDING'">{{ status[row.material_review_result] || "待评议" }}</M4Status>
            <M4Status :code="row.shortlist_status || 'PENDING'">{{ status[row.shortlist_status] || "待决定" }}</M4Status>
          </div></td>
          <td><ActionButton :disabled="busy" @click="inspect(row.application_id)">查看与办理</ActionButton></td>
        </tr></tbody>
      </table></div>

      <section v-if="app" class="m4-panel">
        <h3 ref="detailTitle" class="m4-focus-target" tabindex="-1">{{ app.candidate_id }} · 材料批次 {{ app.material_version }}</h3>
        <ActionButton v-if="can('DOCTOR_RECEIVE')" :disabled="busy" @click="supplement">填入下一版材料</ActionButton>
        <ul><li v-for="m in detail.materials.filter(r => r.material_batch_version === app.material_version)" :key="m.material_code">
          {{ m.material_code }} · {{ m.material_type }} · {{ m.material_ref }}
        </li></ul>
        <form v-if="can('DOCTOR_REVIEW') && !currentReview" class="m4-form" @submit.prevent="reviewNow">
          <label>材料评议结论<select v-model="review.result" :disabled="busy">
            <option value="PASSED">通过</option><option value="FAILED">不通过</option>
          </select></label>
          <label>材料评议分<input v-model.number="review.score" type="number" min="0" max="100" step="0.01" :required="review.result === 'PASSED'" :disabled="busy" /></label>
          <label>材料评议依据或不通过原因<input v-model.trim="review.evidence" maxlength="255" required :disabled="busy" /></label>
          <button type="submit" class="action-button action-button--primary" :disabled="busy">登记评议</button>
        </form>
        <form v-else-if="can('DOCTOR_REVIEW') && currentReview?.shortlist_status === 'PENDING'" class="m4-form" @submit.prevent="shortlistNow">
          <label>已确认入围条件<select v-model.number="shortlist.ruleId" required :disabled="busy">
            <option v-for="item in currentConditions" :key="item.screening_rule_id" :value="item.screening_rule_id">版本 {{ item.version_no }} · {{ item.source_ref }}</option>
          </select></label>
          <label>入围结论<select v-model="shortlist.shortlisted" :disabled="busy"><option :value="true">入围</option><option :value="false">未入围</option></select></label>
          <label v-if="shortlist.shortlisted">其他入围条件已核对符合<input v-model="shortlist.conditionsMet" type="checkbox" :disabled="busy" /></label>
          <label>入围依据或未入围原因<input v-model.trim="shortlist.evidence" maxlength="255" required :disabled="busy" /></label>
          <button type="submit" class="action-button action-button--primary" :disabled="busy || !shortlist.ruleId">登记入围结论</button>
        </form>
        <form v-else-if="can('DOCTOR_SCORE') && currentReview?.shortlist_status === 'SHORTLISTED'" class="m4-form" @submit.prevent="assess">
          <label>综合考核结论<select v-model="exam.result" :disabled="busy">
            <option v-for="(label, value) in examStatus" :key="value" :value="value">{{ label }}</option>
          </select></label>
          <label>考核方案及成绩依据<input v-model.trim="exam.schemeRef" maxlength="255" required :disabled="busy" /></label>
          <template v-if="exam.result !== 'ABSENT'">
            <fieldset v-for="(_, i) in exam.components" :key="i" class="m4-span m4-form">
              <legend>综合考核分项 {{ i + 1 }}</legend>
              <M4Fields v-model="exam.components[i]" :fields="componentFields" :disabled="busy" />
              <ActionButton v-if="exam.components.length > 1" :disabled="busy" @click="exam.components.splice(i, 1)">移除此项</ActionButton>
            </fieldset>
            <ActionButton :disabled="busy || exam.components.length >= 30" @click="exam.components.push({ code: '', score: '', maxScore: '' })">添加分项</ActionButton>
          </template>
          <button type="submit" class="action-button action-button--primary" :disabled="busy">保存综合考核版本</button>
        </form>
        <details v-if="detail.reviews.length || detail.assessments.length">
          <summary>材料评议与综合考核历史</summary>
          <ul><li v-for="r in detail.reviews" :key="r.review_id">
            材料批次 {{ r.material_batch_version }} · {{ status[r.material_review_result] }} · {{ r.review_score ?? "—" }}
            · {{ status[r.shortlist_status] }} · {{ r.review_note }}
          </li></ul>
          <ul><li v-for="a in detail.assessments" :key="a.assessment_id">
            评议版本 {{ a.review_version }} / 考核版本 {{ a.assessment_version }} · {{ examStatus[a.assessment_result] }}
            · {{ a.assessment_score ?? "—" }} · {{ formatTime(a.verified_at) }}
          </li></ul>
        </details>
      </section>
    </template>
  </section>
</template>
