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
const education = [["MASTER", "硕士"], ["DOCTOR", "博士"]];
const degrees = [["ACADEMIC", "学术学位"], ["PROFESSIONAL", "专业学位"]];
const modes = [["FULL_TIME", "全日制"], ["PART_TIME", "非全日制"]];
const scopeFields = [
  { key: "admissionYear", label: "招生年度", type: "number", min: 2000 },
  { key: "majorCode", label: "专业代码", maxlength: 32 },
  { key: "education", label: "培养层次", options: education },
  { key: "degree", label: "学位类型", options: degrees },
  { key: "studyMode", label: "学习形式", options: modes },
  { key: "directionCode", label: "方向代码", required: false, maxlength: 32 },
];
const qFields = [
  { key: "sourceNo", label: "师资来源资格编号", maxlength: 64 },
  { key: "sourceVersion", label: "师资来源版本", type: "number", min: 1 },
  { key: "tutorId", label: "导师标识", maxlength: 32 },
  { key: "academicTitle", label: "职称", options: [["教授", "教授"], ["副教授", "副教授"], ["讲师", "讲师"]] },
  { key: "postGrade", label: "岗位等级", type: "number", min: 0 },
  { key: "status", label: "师资来源状态", options: [["VALID", "有效"], ["REVOKED", "撤销"]] },
  ...scopeFields,
];
const blankScope = () => ({ admissionYear: 2024, majorCode: "", directionCode: "", education: "MASTER",
  degree: "ACADEMIC", studyMode: "FULL_TIME" });
const qualification = ref({ ...blankScope(), sourceNo: "", sourceVersion: 1, tutorId: "", academicTitle: "教授",
  postGrade: "", status: "VALID" });
function emptyCatalog() {
  return { ...blankScope(), entryCode: "", previousId: null, majorName: "", directionName: "", plannedQuota: "", quotaOwnerId: "" };
}
const catalog = ref(emptyCatalog());
const qualifiers = ref([]);
const catalogs = ref([]);
const selected = ref(null);
const detailTitle = ref(null);
const qualificationPanel = ref(null);
const catalogPanel = ref(null);
const actions = ref([]);
const chosen = ref([]);
const evidence = ref("");
const quota = ref("OWN");

const cFields = computed(() => [
  { key: "entryCode", label: "目录条目编号", maxlength: 64 },
  { key: "majorName", label: "专业名称", maxlength: 100 },
  ...scopeFields,
  { key: "directionName", label: "方向名称", maxlength: 100, required: false },
  quota.value === "OWN" ? { key: "plannedQuota", label: "目录拟招人数", type: "number", min: 0 }
    : { key: "quotaOwnerId", label: "共享名额归属条目", emptyLabel: "选择已审定专业条目",
        options: catalogs.value.filter((item) => item.catalog_status === "APPROVED" && item.research_direction_code == null)
          .map((item) => [item.catalog_entry_id, item.major_name + " · " + item.entry_code + " 版本 " + item.version_no]) },
]);
const readyQualifiers = computed(() => {
  const c = selected.value;
  if (!c) return [];
  return qualifiers.value.filter((q) => q.current_version && q.qualification_status === "VALID"
    && ["training_unit_code","admission_year","major_code","research_direction_code","education_level","degree_type","study_mode"]
      .every((field) => q[field] === c[field]));
});
const actionLabels = { SUBMIT: "送审", PRECHECK: "登记初审通过", APPROVE: "登记校级审定", RETURN: "退回" };
const status = { DRAFT: "草拟", SUBMITTED: "已送审", PRECHECKED: "初审通过", APPROVED: "已审定", RETURNED: "已退回" };
const publication = { PUBLISHED: "现行发布", REPLACED: "被替代", WITHDRAWN: "已撤回" };
const allowed = computed(() => {
  const status = selected.value?.catalog_status;
  if (status === "DRAFT" && can("CATALOG_DRAFT")) return ["SUBMIT"];
  if (status === "SUBMITTED" && can("CATALOG_PRECHECK")) return ["PRECHECK", "RETURN"];
  if (status === "PRECHECKED" && can("CATALOG_APPROVE")) return ["APPROVE", "RETURN"];
  return [];
});

async function refreshLists() {
  [qualifiers.value, catalogs.value] = await Promise.all([api("/qualifications"), api("/catalogs")]);
}
function refresh() {
  return run(async () => {
    qualifiers.value = [];
    catalogs.value = [];
    selected.value = null;
    actions.value = [];
    chosen.value = [];
    catalog.value = emptyCatalog();
    if (await loadGrants("CATALOG_VIEW")) await refreshLists();
  });
}
async function openId(id) {
  selected.value = catalogs.value.find((item) => item.catalog_entry_id === id) ?? null;
  evidence.value = "";
  chosen.value = [];
  if (selected.value) actions.value = await api("/catalogs/" + id + "/actions");
}
function receive() {
  return run(async () => {
    await api("/qualifications/import", { method: "POST", json: qualification.value });
    await refreshLists();
    message.value = "已接收师资来源资格版本。";
  });
}
function nextQualification(item) {
  qualification.value = { sourceNo: item.source_qualification_no, sourceVersion: item.revision_no + 1,
    tutorId: item.tutor_id, academicTitle: item.academic_title, postGrade: item.post_grade, status: item.qualification_status,
    admissionYear: item.admission_year, majorCode: item.major_code, directionCode: item.research_direction_code ?? "",
    education: item.education_level, degree: item.degree_type, studyMode: item.study_mode };
  if (qualificationPanel.value) qualificationPanel.value.open = true;
  void focusM4Target(qualificationPanel, "summary");
}
function saveCatalog() {
  return run(async () => {
    const payload = { ...catalog.value, plannedQuota: quota.value === "OWN" ? catalog.value.plannedQuota : null,
      quotaOwnerId: quota.value === "SHARED" ? catalog.value.quotaOwnerId : null };
    const id = await api("/catalogs", { method: "POST", json: payload });
    await refreshLists();
    await openId(id);
    catalog.value = emptyCatalog();
    message.value = "已保存目录草稿。";
  });
}
function revise(item) {
  quota.value = item.quota_owner_entry_id == null ? "OWN" : "SHARED";
  catalog.value = { entryCode: item.entry_code, previousId: item.catalog_entry_id,
    admissionYear: item.admission_year, majorCode: item.major_code, majorName: item.major_name,
    directionCode: item.research_direction_code ?? "", directionName: item.research_direction_name ?? "",
    education: item.education_level, degree: item.degree_type, studyMode: item.study_mode,
    plannedQuota: item.planned_quota ?? "", quotaOwnerId: item.quota_owner_entry_id ?? "" };
  if (catalogPanel.value) catalogPanel.value.open = true;
  void focusM4Target(catalogPanel, "summary");
}
function action(action) {
  return run(async () => {
    const id = selected.value.catalog_entry_id;
    await api("/catalogs/" + id + "/actions", { method: "POST", json: { action, sourceRef: evidence.value } });
    await refreshLists();
    await openId(id);
    message.value = "已保存目录办理结果。";
  });
}
function release(publish) {
  return run(async () => {
    const id = selected.value.catalog_entry_id;
    await api("/catalogs/" + id + (publish ? "/publish" : "/withdraw"),
      { method: "POST", ...(publish ? { json: { qualificationIds: chosen.value } } : {}) });
    await refreshLists();
    await openId(id);
    message.value = publish ? "已发布此版本目录。" : "已撤回现行发布。";
  });
}
onMounted(refresh);
</script>

<template>
  <div class="m4-workspace">
    <M4ScopeBar v-model="scopeIndex" :scopes :busy :message :error @refresh="refresh">
      <h2>导师资格与招生目录</h2>
    </M4ScopeBar>
    <template v-if="can('CATALOG_VIEW')">
      <details v-if="can('QUALIFICATION_RECEIVE')" ref="qualificationPanel" class="m4-disclosure">
        <summary class="m4-focus-target">接收师资管理资格结果</summary>
        <form class="m4-form" @submit.prevent="receive">
          <M4Fields v-model="qualification" :fields="qFields" :disabled="busy" />
          <button type="submit" class="action-button action-button--primary" :disabled="busy">接收资格版本</button>
        </form>
      </details>
      <h3>导师资格记录</h3>
      <p v-if="!qualifiers.length && !busy && !error" class="m4-empty">当前范围没有导师资格记录。</p>
      <div v-if="qualifiers.length" class="m4-scroll" tabindex="0" role="region" aria-label="导师资格记录表格">
        <table class="m4-table">
          <thead><tr><th scope="col">导师</th><th scope="col">专业</th><th scope="col">来源编号</th><th scope="col">版本</th><th scope="col">资格状态</th><th scope="col">操作</th></tr></thead>
          <tbody><tr v-for="item in qualifiers" :key="item.qualification_id">
            <td>{{ item.tutor_id }}</td><td>{{ item.major_code }}</td><td>{{ item.source_qualification_no }}</td>
            <td>{{ item.revision_no }}{{ item.current_version ? "（现行）" : "（历史）" }}</td>
            <td><M4Status :code="item.qualification_status">{{ item.qualification_status === "VALID" ? "有效" : "已撤销" }}</M4Status></td>
            <td><ActionButton v-if="item.current_version && can('QUALIFICATION_RECEIVE')" :disabled="busy" @click="nextQualification(item)">接收后续版本</ActionButton></td>
          </tr></tbody>
        </table>
      </div>
      <details v-if="can('CATALOG_DRAFT')" ref="catalogPanel" class="m4-disclosure m4-panel">
        <summary class="m4-focus-target">{{ catalog.previousId ? "编制修订目录" : "编制招生专业目录" }}</summary>
        <form class="m4-form" @submit.prevent="saveCatalog">
          <label>名额表达<select v-model="quota" :disabled="busy">
            <option value="OWN">本条目记录拟招数</option><option value="SHARED">沿用专业共享名额</option>
          </select></label>
          <M4Fields v-model="catalog" :fields="cFields" :disabled="busy" />
          <button type="submit" class="action-button action-button--primary" :disabled="busy">保存草稿</button>
          <ActionButton v-if="catalog.previousId" :disabled="busy" @click="catalog = emptyCatalog()">取消修订</ActionButton>
        </form>
      </details>
      <h3>招生目录记录</h3>
      <p v-if="!catalogs.length && !busy && !error" class="m4-empty">当前范围没有招生目录记录。</p>
      <div v-if="catalogs.length" class="m4-scroll" tabindex="0" role="region" aria-label="招生目录记录表格">
        <table class="m4-table">
          <thead><tr><th scope="col">条目</th><th scope="col">专业及方向</th><th scope="col">版本</th><th scope="col">拟招数</th><th scope="col">办理状态</th><th scope="col">发布状态</th><th scope="col">操作</th></tr></thead>
          <tbody><tr v-for="item in catalogs" :key="item.catalog_entry_id">
            <td>{{ item.entry_code }}</td><td>{{ item.major_name }} {{ item.research_direction_name }}</td><td>{{ item.version_no }}</td>
            <td>{{ item.planned_quota ?? ("共享归属 " + item.quota_owner_entry_id) }}</td>
            <td><M4Status :code="item.catalog_status">{{ status[item.catalog_status] }}</M4Status></td>
            <td><M4Status v-if="publication[item.publication_status]" :code="item.publication_status">{{ publication[item.publication_status] }}</M4Status><span v-else>—</span></td>
            <td><ActionButton :disabled="busy" @click="run(async () => { await openId(item.catalog_entry_id); await focusM4Target(detailTitle); })">查看与办理</ActionButton></td>
          </tr></tbody>
        </table>
      </div>
      <section v-if="selected" class="m4-panel">
        <h3 ref="detailTitle" class="m4-focus-target" tabindex="-1">{{ selected.major_name }} · 版本 {{ selected.version_no }}</h3>
        <div v-if="selected.latest_version && allowed.length" class="m4-form">
          <label>办理依据或退回原因<input v-model.trim="evidence" maxlength="255" :disabled="busy" /></label>
          <div class="m4-actions">
            <ActionButton v-for="code in allowed" :key="code" :disabled="busy || !evidence" @click="action(code)">{{ actionLabels[code] }}</ActionButton>
          </div>
        </div>
        <div class="m4-actions">
          <ActionButton v-if="can('CATALOG_DRAFT') && selected.latest_version && ['RETURNED','APPROVED'].includes(selected.catalog_status)"
            :disabled="busy" @click="revise(selected)">编制修订版本</ActionButton>
          <ActionButton v-if="can('CATALOG_PUBLISH') && selected.publication_status === 'PUBLISHED'" :disabled="busy" @click="release(false)">撤回发布</ActionButton>
        </div>
        <template v-if="can('CATALOG_PUBLISH') && selected.latest_version && selected.catalog_status === 'APPROVED'">
          <p v-if="!readyQualifiers.length">该范围暂无有效师资资格。</p>
          <div v-else class="m4-actions">
            <label v-for="item in readyQualifiers" :key="item.qualification_id">
              <input v-model="chosen" type="checkbox" :value="item.qualification_id" :disabled="busy" />
              {{ item.tutor_id }} · {{ item.source_qualification_no }}
            </label>
          </div>
          <div><ActionButton variant="primary" :disabled="busy || !chosen.length" @click="release(true)">发布目录</ActionButton></div>
        </template>
        <details v-if="actions.length">
          <summary>办理依据与历史</summary>
          <ul><li v-for="item in actions" :key="item.action_no">
            {{ actionLabels[item.action_type] }} · {{ item.document_ref || item.action_note }} · {{ item.acted_at }}
          </li></ul>
        </details>
      </section>
    </template>
  </div>
</template>
