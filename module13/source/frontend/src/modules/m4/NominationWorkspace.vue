<script setup>
import { computed, onMounted, ref } from "vue";
import ActionButton from "../../components/ActionButton.vue";
import M4Status from "./M4Status.vue";
import { focusM4Target } from "./focusTarget.js";
import M4Fields from "./M4Fields.vue";
import M4ScopeBar from "./M4ScopeBar.vue";
import { useM4Workspace } from "./useM4Workspace.js";
import "./workflow.css";

const props = defineProps({ level: { type: String, required: true } });
const { scopes, scopeIndex, busy, message, error, api, run, can, loadGrants } = useM4Workspace();
const viewOperation = props.level === "MASTER" ? "MASTER_VIEW" : "DOCTOR_VIEW";
const labels = { MASTER_FIRST: "一志愿", MASTER_EXEMPT: "推免", MASTER_TRANSFER: "调剂", DOCTORAL_GENERAL: "博士普通招考" };
const category = ref(props.level === "MASTER" ? "MASTER_FIRST" : "DOCTORAL_GENERAL");
const catalogId = ref("");
const catalogs = ref([]);
const rules = ref([]);
const plans = ref([]);
const nominations = ref([]);
const selected = ref(null);
const detailTitle = ref(null);
const decisions = ref([]);
const notices = ref([]);
const evidence = ref("");
const form = ref({ initialWeight: 0.5, maxInitial: 500, maxAssessment: 100, minimumAssessment: 60,
  tieBreak: "RETEST", maxBonus: 0, bonusCodes: "", sourceRef: "" });
const plan = ref({ planGroup: props.level === "MASTER" ? "MASTER" : "", capacity: "", sourceRef: "" });
const group = ref(props.level === "MASTER" ? "MASTER" : "");
const offer = ref({ noticeNo: "", sentAt: "", deadline: "", response: "PENDING", respondedAt: "", sourceRef: "" });
const requiresInitial = computed(() => ["MASTER_FIRST", "MASTER_TRANSFER"].includes(category.value));
const offerRequired = computed(() => ["MASTER_EXEMPT", "MASTER_TRANSFER"].includes(selected.value?.selection_category));
const ruleFields = computed(() => [
  ...(requiresInitial.value ? [
    { key: "initialWeight", label: "初试权重（0 至 1）", type: "number", min: 0, max: 1, step: "0.01" },
    { key: "maxInitial", label: "初试满分", type: "number", min: 1, max: 500, step: "0.01" },
  ] : []),
  { key: "maxAssessment", label: "复试或综合考核满分", type: "number", min: 1, max: 100, step: "0.01" },
  { key: "minimumAssessment", label: "复试或考核最低分", type: "number", min: 0, max: 100, step: "0.01" },
  { key: "tieBreak", label: "同分规则", options: [["NONE", "同分不强行排序"], ["RETEST", "考核分优先"],
      ...(requiresInitial.value ? [["INITIAL", "初试分优先"]] : [])] },
  ...(props.level === "MASTER" ? [
    { key: "maxBonus", label: "政策加分上限（百分制）", type: "number", min: 0, max: 100, step: "0.01" },
    { key: "bonusCodes", label: "适用加分项编号（逗号分隔）", required: false, maxlength: 660 },
  ] : []),
  { key: "sourceRef", label: "已确认规则依据", maxlength: 255 },
]);
const offerFields = [
  { key: "noticeNo", label: "服务系统通知编号", maxlength: 64 },
  { key: "sentAt", label: "发出时间", type: "datetime-local" },
  { key: "deadline", label: "确认截止时间", type: "datetime-local", required: false },
  { key: "response", label: "服务系统响应", options: [["PENDING", "待确认"], ["ACCEPTED", "已接受"], ["REFUSED", "已拒绝"],
      ["EXPIRED", "已过期"], ["REVOKED", "已撤销"]] },
  { key: "respondedAt", label: "响应时间", type: "datetime-local", required: false },
  { key: "sourceRef", label: "通知及响应来源依据", maxlength: 255 },
];
const initialReviewer = props.level === "MASTER" ? "招生办" : "培养单位";
const finalReview = props.level === "MASTER" ? "校级审议" : "校级核定";
const statuses = { PASSED: finalReview + "通过", RETURNED: "已退回" };
const actionNames = { PRECHECK: initialReviewer + "审核通过", APPROVE: finalReview + "通过", RETURN: "退回评定",
  PUBLISH: "登记公示", UPSTREAM_REVIEW: "登记报审通过" };
const offerLabels = { PENDING: "待确认", ACCEPTED: "已接受", REFUSED: "已拒绝", EXPIRED: "已过期", REVOKED: "已撤销" };
const reviewStatus = (item) => item.review_result === "PENDING"
  ? (item.prechecked ? "待" + finalReview : "待" + initialReviewer + "审核") : statuses[item.review_result];
const canAct = computed(() => selected.value?.current_nomination && selected.value?.basis_ready && selected.value?.assessment_ready
  && selected.value?.decision === "NOMINATED");
const actions = computed(() => {
  const item = selected.value;
  if (!canAct.value) return [];
  if (item.review_result === "PENDING") {
    if (item.prechecked) return can("NOMINATION_REVIEW") ? ["APPROVE", "RETURN"] : [];
    return can("NOMINATION_PRECHECK") ? ["PRECHECK", "RETURN"] : [];
  }
  if (item.review_result !== "PASSED") return [];
  if (!item.prechecked) return can("NOMINATION_PRECHECK") ? ["PRECHECK"] : [];
  if (item.upstream_ready) return [];
  if (item.publication_ref) return can("NOMINATION_UPSTREAM") ? ["UPSTREAM_REVIEW"] : [];
  return can("NOMINATION_PUBLISH") ? ["PUBLISH"] : [];
});
const filtered = computed(() => nominations.value.filter((item) => item.selection_category === category.value));
const planOptions = computed(() => [...new Set(plans.value.map((p) => p.plan_group))]);

async function listNominations() {
  nominations.value = await api("/nominations/" + props.level);
}
async function catalogData() {
  if (!catalogId.value) { rules.value = []; plans.value = []; return; }
  const params = { catalogEntryId: catalogId.value };
  [rules.value, plans.value] = await Promise.all([api("/admission-rules", { params }), api("/admission-plans", { params })]);
  if (!planOptions.value.includes(group.value)) group.value = planOptions.value[0] ?? (props.level === "MASTER" ? "MASTER" : "");
}
function reload() {
  return run(async () => {
    selected.value = null;
    decisions.value = [];
    notices.value = [];
    catalogs.value = [];
    catalogId.value = "";
    nominations.value = [];
    rules.value = [];
    plans.value = [];
    if (!await loadGrants(viewOperation)) return;
    [catalogs.value] = await Promise.all([api("/published-catalog", { params: { level: props.level } }), listNominations()]);
    catalogId.value = catalogs.value[0]?.catalog_entry_id ?? "";
    await catalogData();
  });
}
function selectCategory() {
  selected.value = null;
  decisions.value = [];
  notices.value = [];
  if (!requiresInitial.value && form.value.tieBreak === "INITIAL") form.value.tieBreak = "RETEST";
}
function createRule() {
  return run(async () => {
    const { sourceRef, bonusCodes, ...params } = form.value;
    params.allowedBonusCodes = bonusCodes.split(/[,，]/).map(item => item.trim()).filter(Boolean);
    if (!requiresInitial.value) { params.initialWeight = 0; params.maxInitial = null; }
    await api("/admission-rules", { method: "POST", json: { catalogEntryId: catalogId.value,
      category: category.value, parameters: params, sourceRef } });
    await catalogData();
    message.value = "已保存规则草稿。";
  });
}
function changeRule(item, action) {
  return run(async () => {
    await api("/admission-rules/" + item.rule_id + "/" + action, { method: "POST" });
    await catalogData();
    await listNominations();
    message.value = "已更新规则状态。";
  });
}
function createPlan() {
  return run(async () => {
    await api("/admission-plans", { method: "POST", json: { ...plan.value, catalogEntryId: catalogId.value } });
    await catalogData();
    await listNominations();
    message.value = "已接收实际计划版本。";
  });
}
function evaluate() {
  return run(async () => {
    const result = await api("/nomination-runs", { method: "POST",
      json: { catalogEntryId: catalogId.value, category: category.value, planGroup: group.value } });
    selected.value = null;
    decisions.value = [];
    notices.value = [];
    await listNominations();
    message.value = "本次评定 " + result.candidates + " 人，拟录取 " + result.nominated + " 人，可用名额 " + result.availableSeats + "。";
  });
}
async function inspect(item) {
  selected.value = item;
  evidence.value = "";
  decisions.value = [];
  notices.value = [];
  const path = "/nominations/" + props.level + "/" + item.nomination_id;
  [decisions.value, notices.value] = await Promise.all([
    api(path + "/actions"),
    offerRequired.value ? api(path + "/confirmations") : [],
  ]);
}
function act(decision) {
  return run(async () => {
    const result = await api("/nominations/" + props.level + "/" + selected.value.nomination_id + "/actions",
      { method: "POST", json: { decision, sourceRef: evidence.value } });
    await listNominations();
    await inspect(result);
    message.value = "已保存办理依据。";
  });
}
function receiveOffer() {
  return run(async () => {
    const id = selected.value.nomination_id;
    await api("/nominations/MASTER/" + id + "/confirmations",
      { method: "POST", json: { ...offer.value, deadline: offer.value.deadline || null, respondedAt: offer.value.respondedAt || null } });
    notices.value = await api("/nominations/MASTER/" + id + "/confirmations");
    message.value = "已登记服务系统通知及响应。";
  });
}
function reuseOffer(item) {
  const localTime = (value) => value ? String(value).slice(0, 19).replace(" ", "T") : "";
  offer.value = { noticeNo: item.external_notice_no, sentAt: localTime(item.sent_at), deadline: localTime(item.confirm_deadline),
    response: item.response_status, respondedAt: localTime(item.responded_at), sourceRef: item.source_ref };
}
onMounted(reload);
</script>

<template>
  <section class="m4-workspace">
    <M4ScopeBar v-model="scopeIndex" :scopes :busy :message :error @refresh="reload">
      <h2>拟录取评定</h2>
    </M4ScopeBar>
    <template v-if="can(viewOperation)">
      <div class="m4-form">
        <label v-if="level === 'MASTER'">选拔类别<select v-model="category" :disabled="busy" @change="selectCategory">
          <option value="MASTER_FIRST">一志愿</option><option value="MASTER_EXEMPT">推免</option><option value="MASTER_TRANSFER">调剂</option>
        </select></label>
        <label>现行目录<select v-model.number="catalogId" :disabled="busy" @change="run(catalogData)">
          <option value="">选择目录</option><option v-for="item in catalogs" :key="item.catalog_entry_id" :value="item.catalog_entry_id">
            {{ item.major_name }} {{ item.research_direction_name }} · 版本 {{ item.version_no }}
          </option>
        </select></label>
        <label>实际计划分组<select v-model="group" :disabled="busy">
          <option value="">选择计划</option><option v-for="item in planOptions" :key="item">{{ item }}</option>
        </select></label>
        <ActionButton v-if="can('NOMINATION_RUN')" variant="primary" :disabled="busy || !catalogId || !group" @click="evaluate">按现行规则评定</ActionButton>
      </div>

      <details v-if="catalogId" class="m4-panel">
        <summary>录取规则与实际计划</summary>
        <form v-if="can('RULE_DRAFT')" class="m4-form" @submit.prevent="createRule">
          <M4Fields v-model="form" :fields="ruleFields" :disabled="busy" />
          <button type="submit" class="action-button action-button--primary" :disabled="busy">保存规则草稿</button>
        </form>
        <div v-if="rules.length" class="m4-scroll" tabindex="0" role="region" aria-label="录取规则表格"><table class="m4-table">
          <thead><tr><th scope="col">选拔类别</th><th scope="col">规则版本</th><th scope="col">状态</th><th scope="col">依据</th><th scope="col">操作</th></tr></thead>
          <tbody><tr v-for="item in rules" :key="item.rule_id">
            <td>{{ labels[item.selection_category] }}</td><td>{{ item.version_no }}</td>
            <td>{{ { DRAFT: "草拟", APPROVED: "已批准", DISABLED: "已停用" }[item.rule_status] }}</td><td>{{ item.rule_document_ref }}</td>
            <td>
              <ActionButton v-if="can('RULE_APPROVE') && item.rule_status === 'DRAFT'" :disabled="busy" @click="changeRule(item, 'approve')">批准规则</ActionButton>
              <ActionButton v-if="can('RULE_APPROVE') && item.rule_status === 'APPROVED'" :disabled="busy" @click="changeRule(item, 'disable')">停用</ActionButton>
            </td>
          </tr></tbody>
        </table></div>
        <form v-if="can('PLAN_RECEIVE')" class="m4-form" @submit.prevent="createPlan">
          <label>实际计划分组<input v-model.trim="plan.planGroup" maxlength="64" required :readonly="level === 'MASTER'" :disabled="busy" /></label>
          <label>实际计划名额<input v-model.number="plan.capacity" type="number" min="0" required :disabled="busy" /></label>
          <label>计划来源依据<input v-model.trim="plan.sourceRef" maxlength="255" required :disabled="busy" /></label>
          <button type="submit" class="action-button action-button--secondary" :disabled="busy">接收计划版本</button>
        </form>
        <ul v-if="plans.length"><li v-for="item in plans" :key="item.plan_id">
          {{ item.plan_group }} · 版本 {{ item.version_no }} · {{ item.capacity }} 人 · {{ item.source_ref }}
        </li></ul>
      </details>

      <p v-if="!filtered.length && !busy && !error" class="m4-empty">当前类别没有拟录取评定。可核对现行目录与实际计划，再按权限发起评定。</p>
      <div v-else-if="filtered.length" class="m4-scroll" tabindex="0" role="region" aria-label="拟录取评定名单表格"><table class="m4-table">
        <thead><tr><th scope="col">考生标识</th><th scope="col">专业</th><th scope="col">评定版本</th><th scope="col">分数</th><th scope="col">名次</th><th scope="col">结果</th><th scope="col">审核</th><th scope="col">操作</th></tr></thead>
        <tbody><tr v-for="item in filtered" :key="item.nomination_id">
          <td>{{ item.candidate_id }}</td><td>{{ item.major_name }}</td>
          <td>{{ item.evaluation_version }}{{ item.current_nomination ? "" : "（历史）" }}</td>
          <td>{{ item.evaluation_score }}</td><td>{{ item.rank_no }}</td><td><M4Status :code="item.decision">{{ item.decision === "NOMINATED" ? "拟录取" : "未入选" }}</M4Status></td>
          <td>{{ reviewStatus(item) }}</td><td><ActionButton :disabled="busy" @click="run(async () => { await inspect(item); await focusM4Target(detailTitle); })">查看与办理</ActionButton></td>
        </tr></tbody>
      </table></div>

      <section v-if="selected" class="m4-panel">
        <h3 ref="detailTitle" class="m4-focus-target" tabindex="-1">{{ selected.candidate_id }} · 评定版本 {{ selected.evaluation_version }}</h3>
        <p>审核状态 {{ reviewStatus(selected) }}</p>
        <p v-if="!selected.basis_ready || !selected.assessment_ready">评定依据已变化，需复核后重新评定。</p>
        <p v-if="selected.publication_ref">公示依据 {{ selected.publication_ref }}</p>
        <p v-if="selected.upstream_ready && selected.prechecked">已登记报审通过，招生办名单可在「录取结果」办理接收。</p>
        <p v-if="selected.review_result === 'PASSED' && !selected.prechecked">历史评定需补录{{ initialReviewer }}审核依据。</p>
        <template v-if="offerRequired">
          <p>待录取来源 {{ selected.selection_category === "MASTER_EXEMPT" ? "推免服务系统" : "调剂服务系统" }}</p>
          <form v-if="canAct && can('CONFIRMATION_RECEIVE')" class="m4-form" @submit.prevent="receiveOffer">
            <M4Fields v-model="offer" :fields="offerFields" :disabled="busy" />
            <button type="submit" class="action-button action-button--secondary" :disabled="busy">接收通知及响应</button>
          </form>
          <ul v-if="notices.length"><li v-for="item in notices" :key="item.confirmation_id">
            {{ item.external_notice_no }} · {{ offerLabels[item.response_status] }} · {{ item.source_ref }}
            <ActionButton v-if="canAct && can('CONFIRMATION_RECEIVE')" :disabled="busy" @click="reuseOffer(item)">载入通知</ActionButton>
          </li></ul>
        </template>
        <div v-if="actions.length" class="m4-form">
          <label>办理依据或退回原因<input v-model.trim="evidence" maxlength="255" :disabled="busy" /></label>
          <div class="m4-actions">
            <ActionButton v-for="code in actions" :key="code" :disabled="busy || !evidence" @click="act(code)">{{ actionNames[code] }}</ActionButton>
          </div>
        </div>
        <details v-if="decisions.length">
          <summary>办理依据与记录</summary>
          <ul><li v-for="item in decisions" :key="item.action_code">
            {{ actionNames[item.action_code] }} · {{ item.source_ref }} · {{ item.actor_id }} · {{ item.acted_at }}
          </li></ul>
        </details>
      </section>
    </template>
  </section>
</template>
