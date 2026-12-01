<script setup>
import { computed, onMounted, ref } from "vue";
import ActionButton from "../../components/ActionButton.vue";
import M4Status from "./M4Status.vue";
import { focusM4Target } from "./focusTarget.js";
import M4ScopeBar from "./M4ScopeBar.vue";
import { useM4Workspace } from "./useM4Workspace.js";
import "./workflow.css";

const props = defineProps({ area: { type: String, required: true } });
const { scopes, scopeIndex, busy, message, error, run, api, can, loadGrants } = useM4Workspace();
const records = ref([]);
const query = ref("");
const detailTitle = ref(null);
const importPanel = ref(null);
const batchTitle = ref(null);
const visibleRecords = computed(() => {
  const term = query.value.trim().toLowerCase();
  return term ? records.value.filter((item) => [item.candidate_name, item.candidate_id, item.admission_notice_no]
    .some((value) => String(value ?? "").toLowerCase().includes(term))) : records.value;
});
const selected = ref(null);
const history = ref(null);
const nominations = ref([]);
const entry = ref({ identityMatches: false, noticeMatches: false, result: "", evidence: "", reason: "" });
const code = ref("");
const form = ref(emptyResult());
const batches = ref([]);
const batch = ref(null);
const members = ref([]);
const excluded = ref([]);
const batchActions = ref([]);
const isConfirmed = computed(() => selected.value?.confirmation_status === "CONFIRMED");

function emptyResult() {
  return { level: "MASTER", nominationId: "", sourceAdmissionNo: "", listBatchNo: "",
    version: 1, status: "CONFIRMED", candidateName: "", noticeNo: "", sourceRef: "", sourceConfirmedAt: "" };
}

async function fetchNominations() {
  nominations.value = await api("/nominations/" + form.value.level);
}

function eligibleNomination(item) {
  return item.current_nomination && item.basis_ready && item.assessment_ready && item.decision === "NOMINATED"
    && item.prechecked && item.review_result === "PASSED" && item.publication_ref && item.upstream_ready;
}

function reload() {
  return run(async () => {
    selected.value = null;
    history.value = null;
    batch.value = null;
    members.value = [];
    excluded.value = [];
    batchActions.value = [];
    records.value = [];
    nominations.value = [];
    batches.value = [];
    if (props.area === "handover") {
      if (!await loadGrants("HANDOFF_VIEW")) return;
      batches.value = await api("/handoff-batches");
    } else {
      if (!await loadGrants("ENTRY_VIEW")) return;
      records.value = await api("/admissions");
      if (props.area === "results" && can("ENTRY_RECEIVE")) {
        form.value = emptyResult();
        await fetchNominations();
      }
    }
  });
}

function choose(item) {
  return run(async () => {
    selected.value = item;
    history.value = null;
    entry.value = {
      identityMatches: item.identity_check_result === "MATCHED",
      noticeMatches: item.notice_check_result === "MATCHED",
      result: item.preliminary_result === "PENDING" ? "" : item.preliminary_result ?? "",
      evidence: item.check_ref ?? "",
      reason: item.review_note ?? "",
    };
    code.value = "";
    history.value = await api("/admissions/" + item.record_id + "/history");
    await focusM4Target(detailTitle);
  });
}

function setCurrent(item) {
  selected.value = item;
  const index = records.value.findIndex((row) => row.record_id === item.record_id);
  if (index >= 0) records.value[index] = item;
  else records.value.push(item);
}

function editResult() {
  return run(async () => {
    const r = selected.value;
    form.value = { level: r.nomination_level, nominationId: r.master_nomination_id ?? r.doctoral_nomination_id,
      sourceAdmissionNo: r.source_admission_no, listBatchNo: r.list_batch_no, version: r.list_version + 1,
      status: "CONFIRMED", candidateName: r.candidate_name, noticeNo: r.admission_notice_no ?? "",
      sourceRef: "", sourceConfirmedAt: "" };
    await fetchNominations();
    if (importPanel.value) importPanel.value.open = true;
    await focusM4Target(importPanel, "summary");
  });
}

function importResult() {
  return run(async () => {
    const item = await api("/admissions/import", { method: "POST", json: form.value });
    setCurrent(item);
    history.value = await api("/admissions/" + item.record_id + "/history");
    form.value = emptyResult();
    await fetchNominations();
    message.value = "已保存来源名单版本。";
  });
}

function recordArrival() {
  return run(async () => {
    const r = selected.value;
    setCurrent(await api("/admissions/" + r.record_id + "/arrival", { method: "POST",
      json: { admissionId: r.admission_id, expectedVerificationVersion: r.verification_version } }));
    history.value = await api("/admissions/" + r.record_id + "/history");
    message.value = "已登记报到。";
  });
}

function recordPreliminary() {
  return run(async () => {
    const r = selected.value;
    setCurrent(await api("/admissions/" + r.record_id + "/preliminary", { method: "POST",
      json: { ...entry.value, admissionId: r.admission_id, expectedVerificationVersion: r.verification_version } }));
    history.value = await api("/admissions/" + r.record_id + "/history");
    message.value = "已保存入学资格初审版本。";
  });
}

function saveCode() {
  return run(async () => {
    await api("/admissions/" + selected.value.record_id + "/online-checkin-code", { method: "PUT", json: { code: code.value } });
    message.value = "已登记网上报到登录码。";
  });
}

function preview() {
  return run(async () => {
    const result = await api("/handoff-batches", { method: "POST" });
    batch.value = result.batch;
    members.value = result.members;
    excluded.value = result.exclusions;
    batches.value = await api("/handoff-batches");
    batchActions.value = result.batch ? await api("/handoff-batches/" + result.batch.handoff_id + "/history") : [];
    message.value = result.batch ? "已生成预览，请复核名单后冻结。" : "当前范围没有符合条件的新生。";
    if (result.batch) await focusM4Target(batchTitle);
  });
}

function openBatch(row) {
  return run(async () => {
    members.value = await api("/handoff-batches/" + row.handoff_id);
    batch.value = row;
    excluded.value = [];
    batchActions.value = await api("/handoff-batches/" + row.handoff_id + "/history");
    await focusM4Target(batchTitle);
  });
}

function updateBatch(action) {
  return run(async () => {
    const id = batch.value.handoff_id;
    try {
      await api("/handoff-batches/" + id + "/" + action, { method: "POST" });
      message.value = action === "freeze" ? "已冻结移交名单。" : "已登记批次作废或待更正。";
    } finally {
      batches.value = await api("/handoff-batches");
      batch.value = batches.value.find((item) => item.handoff_id === id);
      batchActions.value = await api("/handoff-batches/" + id + "/history");
    }
  });
}

function download() {
  return run(async () => {
    const id = batch.value.handoff_id;
    try {
      const file = await api("/handoff-batches/" + id + "/file", { method: "POST" });
      const data = Uint8Array.from(atob(file.base64), (item) => item.charCodeAt(0));
      const url = URL.createObjectURL(new Blob([data], { type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }));
      const link = document.createElement("a");
      link.href = url;
      link.download = file.fileName;
      link.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      message.value = "已生成下载文件，接收状态由交接双方另行确认。";
    } finally {
      batches.value = await api("/handoff-batches");
      batch.value = batches.value.find((item) => item.handoff_id === id);
      batchActions.value = await api("/handoff-batches/" + id + "/history");
    }
  });
}

const admissionLabel = (status) => status === "CONFIRMED" ? "已确认" : "已撤销";
const reviewLabels = { PENDING: "待初审", PASSED: "通过", FAILED: "不通过" };
const batchLabels = { PREVIEW: "待复核", FROZEN: "已冻结", VOID: "已作废", NEEDS_CORRECTION: "待更正" };
const batchActionLabels = { PREVIEW: "生成预览", FREEZE: "复核冻结", DOWNLOAD: "生成下载文件",
  VOID: "人工标记作废或待更正", SOURCE_CHANGED: "来源变化，按原批次状态处理",
  FORMAT_UPDATED: "名单缺少网上报到登录码，需重新生成",
  MAJOR_FIELD_ADDED: "交接字段增加录取专业，需重新生成名单" };
onMounted(reload);
</script>

<template>
  <div class="m4-workspace">
    <M4ScopeBar v-model="scopeIndex" :scopes :busy :message :error @refresh="reload">
      <h2>{{ { results: "录取名单", registration: "报到与初审名单", handover: "名单移交批次" }[area] }}</h2>
    </M4ScopeBar>
    <template v-if="area !== 'handover' && can('ENTRY_VIEW')">
      <details v-if="area === 'results' && can('ENTRY_RECEIVE')" ref="importPanel" class="m4-disclosure m4-panel">
        <summary class="m4-focus-target">接收招生办来源名单</summary>
        <form class="m4-form" @submit.prevent="importResult">
          <label>培养层次<select v-model="form.level" :disabled="busy" @change="form.nominationId = ''; run(fetchNominations)">
            <option value="MASTER">硕士</option><option value="DOCTOR">博士</option>
          </select></label>
          <label>对应拟录取评定
            <select v-model.number="form.nominationId" required :disabled="busy">
              <option value="" disabled>选择评定</option>
              <option v-for="item in nominations.filter(item => eligibleNomination(item) || item.nomination_id === form.nominationId)"
                :key="item.nomination_id" :value="item.nomination_id">{{ item.candidate_id }} / 评定版本 {{ item.evaluation_version }}</option>
            </select>
          </label>
          <label>来源录取编号<input v-model="form.sourceAdmissionNo" maxlength="64" required :disabled="busy" /></label>
          <label>来源名单批次<input v-model="form.listBatchNo" maxlength="64" required :disabled="busy" /></label>
          <label>名单版本<input v-model.number="form.version" type="number" min="1" required :disabled="busy" /></label>
          <label>录取状态<select v-model="form.status" :disabled="busy">
            <option value="CONFIRMED">已确认</option><option value="REVOKED">已撤销</option>
          </select></label>
          <label>录取姓名<input v-model="form.candidateName" maxlength="100" required :disabled="busy" /></label>
          <label>录取通知书编号<input v-model="form.noticeNo" maxlength="64" :disabled="busy" /></label>
          <label>来源确认时间<input v-model="form.sourceConfirmedAt" type="datetime-local" required :disabled="busy" /></label>
          <label>来源名单及依据<input v-model="form.sourceRef" maxlength="255" required :disabled="busy" /></label>
          <button type="submit" class="action-button action-button--primary" :disabled="busy">接收来源版本</button>
        </form>
      </details>
      <section class="m4-list">
        <div v-if="records.length" class="m4-list-tools">
          <label class="m4-inline">查找考生<input v-model="query" type="search" placeholder="姓名、考生标识或通知书编号" /></label>
          <p class="m4-muted" aria-live="polite">显示 {{ visibleRecords.length }} / {{ records.length }} 条</p>
        </div>
        <p v-if="!records.length && !busy && !error" class="m4-empty">当前范围没有录取记录。可切换办理范围，或到「录取结果」核对来源名单。</p>
        <p v-else-if="records.length && !visibleRecords.length" class="m4-empty">没有匹配的考生。可试试其他姓名或编号。</p>
        <p v-if="visibleRecords.length" class="m4-narrow-hint m4-muted">左右滑动表格，可查看完整名单和办理操作。</p>
        <div v-if="visibleRecords.length" class="m4-scroll" tabindex="0" role="region" aria-label="录取与报到名单表格">
          <table class="m4-table">
            <thead><tr><th scope="col">录取姓名</th><th scope="col">考生标识</th><th scope="col">录取版本</th><th scope="col">录取状态</th><th scope="col">报到</th><th scope="col">初审</th><th scope="col">操作</th></tr></thead>
            <tbody><tr v-for="row in visibleRecords" :key="row.record_id">
              <td>{{ row.candidate_name }}</td><td class="m4-identifier">{{ row.candidate_id }}</td><td>{{ row.list_version }}</td>
              <td><M4Status :code="row.confirmation_status">{{ admissionLabel(row.confirmation_status) }}</M4Status></td>
              <td><M4Status :code="row.arrival_status || 'NOT_ARRIVED'">{{ row.arrival_status === "ARRIVED" ? "已报到" : "未报到" }}</M4Status></td>
              <td><M4Status :code="row.preliminary_result || 'PENDING'">{{ reviewLabels[row.preliminary_result] ?? "待初审" }}</M4Status></td>
              <td><ActionButton :disabled="busy" @click="choose(row)">查看与办理</ActionButton></td>
            </tr></tbody>
          </table>
        </div>
      </section>
      <section v-if="selected" class="m4-panel">
        <h3 ref="detailTitle" class="m4-focus-target" tabindex="-1">{{ selected.candidate_name }}的{{ area === "results" ? "录取记录" : "报到记录" }}</h3>
        <dl class="m4-facts">
          <div><dt>录取专业</dt><dd>{{ selected.admission_major || "待核对" }}</dd></div>
          <div><dt>录取通知书编号</dt><dd>{{ selected.admission_notice_no || "待补" }}</dd></div>
          <div><dt>录取专业</dt><dd>{{ selected.admission_major || "待核对" }}</dd></div>
          <div><dt>录取状态</dt><dd><M4Status :code="selected.confirmation_status">{{ admissionLabel(selected.confirmation_status) }}</M4Status></dd></div>
          <template v-if="area === 'registration'">
            <div><dt>报到状态</dt><dd><M4Status :code="selected.arrival_status || 'NOT_ARRIVED'">{{ selected.arrival_status === "ARRIVED" ? "已报到" : "未报到" }}</M4Status></dd></div>
            <div><dt>初审结论</dt><dd><M4Status :code="selected.preliminary_result || 'PENDING'">{{ reviewLabels[selected.preliminary_result] ?? "待初审" }}</M4Status></dd></div>
          </template>
        </dl>
        <div v-if="area === 'results'" class="m4-actions">
          <ActionButton v-if="can('ENTRY_RECEIVE')" :disabled="busy" @click="editResult">接收更正或撤销</ActionButton>
        </div>
        <template v-else-if="isConfirmed">
          <div v-if="can('ENTRY_ARRIVE') && selected.arrival_status !== 'ARRIVED'" class="m4-actions">
            <ActionButton variant="primary" :disabled="busy" @click="recordArrival">登记到校报到</ActionButton>
          </div>
          <form v-if="can('ENTRY_PRELIMINARY') && selected.arrival_status === 'ARRIVED'" class="m4-form" @submit.prevent="recordPreliminary">
            <label>证件核验相符<input v-model="entry.identityMatches" type="checkbox" :disabled="busy" /></label>
            <label>通知书核验相符<input v-model="entry.noticeMatches" type="checkbox" :disabled="busy" /></label>
            <label>初审结论<select v-model="entry.result" required :disabled="busy">
              <option value="" disabled>选择结论</option><option value="PASSED">通过</option><option value="FAILED">不通过</option>
            </select></label>
            <label>核验依据<input v-model="entry.evidence" maxlength="255" required :disabled="busy" /></label>
            <label v-if="entry.result === 'FAILED'">不通过原因<input v-model="entry.reason" maxlength="255" required :disabled="busy" /></label>
            <button type="submit" class="action-button action-button--primary" :disabled="busy">保存初审版本</button>
          </form>
          <form v-if="can('ONLINE_CODE_RECEIVE')" class="m4-form" @submit.prevent="saveCode">
            <label>网上报到登录码<input v-model="code" pattern="[A-Z][0-9]{5}" maxlength="6" required :disabled="busy" /></label>
            <button type="submit" class="action-button action-button--secondary" :disabled="busy">登记登录码</button>
          </form>
        </template>
        <p v-else class="m4-empty">该录取记录已撤销，不能办理报到或初审。</p>
        <details v-if="history">
          <summary>查看历史版本</summary>
          <div class="m4-scroll" tabindex="0" role="region" aria-label="考生历史版本表格">
            <table v-if="area === 'results'" class="m4-table">
              <thead><tr><th scope="col">版本</th><th scope="col">来源名单批次</th><th scope="col">状态</th><th scope="col">来源确认时间</th><th scope="col">来源依据</th></tr></thead>
              <tbody><tr v-for="item in history.admissions" :key="item.admission_id">
                <td>{{ item.list_version }}</td><td>{{ item.list_batch_no }}</td><td>{{ admissionLabel(item.confirmation_status) }}</td>
                <td>{{ item.confirmed_at }}</td><td>{{ item.source_ref }}</td>
              </tr></tbody>
            </table>
            <table v-else class="m4-table">
              <thead><tr><th scope="col">录取版本</th><th scope="col">初审版本</th><th scope="col">初审结论</th><th scope="col">核验依据</th><th scope="col">未通过原因</th></tr></thead>
              <tbody><tr v-for="item in history.verifications" :key="item.verification_id">
                <td>{{ item.list_version }}</td><td>{{ item.verification_version }}</td><td>{{ reviewLabels[item.preliminary_result] }}</td>
                <td>{{ item.check_ref || "—" }}</td><td>{{ item.review_note || "—" }}</td>
              </tr></tbody>
            </table>
          </div>
        </details>
      </section>
    </template>

    <template v-else-if="area === 'handover' && can('HANDOFF_VIEW')">
      <form v-if="can('HANDOFF_PREVIEW')" class="m4-form" @submit.prevent="preview">
        <button type="submit" class="action-button action-button--primary" :disabled="busy">生成预览</button>
      </form>
      <p v-if="!batches.length && !busy && !error" class="m4-empty">当前范围没有移交批次。具备权限时可生成预览。</p>
      <div v-if="batches.length" class="m4-scroll" tabindex="0" role="region" aria-label="移交批次表格">
        <table class="m4-table">
          <thead><tr><th scope="col">移交批次</th><th scope="col">状态</th><th scope="col">下载记录</th><th scope="col">操作</th></tr></thead>
          <tbody><tr v-for="row in batches" :key="row.handoff_id">
            <td>{{ row.handoff_id }}</td>
            <td><M4Status :code="row.handoff_status">{{ batchLabels[row.handoff_status] }}</M4Status></td><td>{{ row.downloaded_at || "—" }}</td>
            <td><ActionButton :disabled="busy" @click="openBatch(row)">查看批次</ActionButton></td>
          </tr></tbody>
        </table>
      </div>
      <section v-if="batch" class="m4-panel">
        <h3 ref="batchTitle" class="m4-focus-target" tabindex="-1">移交名单 {{ batch.handoff_id }}</h3>
        <p v-if="['VOID', 'NEEDS_CORRECTION'].includes(batch.handoff_status)" class="m4-empty">
          此批次仅保留历史记录。请重新生成并复核名单，不能继续下载旧批次。
        </p>
        <div v-if="members.length" class="m4-scroll" tabindex="0" role="region" aria-label="移交人员名单表格"><table class="m4-table">
          <thead><tr><th scope="col">录取证书编号</th><th scope="col">姓名</th><th scope="col">录取专业</th><th scope="col">网上报道登录码</th></tr></thead>
          <tbody><tr v-for="(row, i) in members" :key="i">
            <td class="m4-identifier">{{ row.notice_no }}</td><td>{{ row.candidate_name }}</td>
            <td>{{ row.admission_major || "旧批次未留存" }}</td><td class="m4-identifier">{{ row.online_code }}</td>
          </tr></tbody>
        </table></div>
        <p v-else class="m4-empty">此批次没有完整的移交记录，请查看办理记录。</p>
        <div class="m4-actions">
          <ActionButton v-if="can('HANDOFF_FREEZE')" variant="primary" :disabled="busy || batch.handoff_status !== 'PREVIEW'" @click="updateBatch('freeze')">复核并冻结</ActionButton>
          <ActionButton v-if="can('HANDOFF_FILE')" :disabled="busy || batch.handoff_status !== 'FROZEN'" @click="download">下载 XLSX</ActionButton>
          <ActionButton v-if="can('HANDOFF_FREEZE')" :disabled="busy || !['PREVIEW','FROZEN'].includes(batch.handoff_status)" @click="updateBatch('void')">作废批次</ActionButton>
        </div>
        <details v-if="batchActions.length">
          <summary>移交批次办理记录</summary>
          <ul><li v-for="(item, index) in batchActions" :key="index">
            {{ batchActionLabels[item.action_code] }} · {{ item.actor_id }} · {{ item.acted_at }}
          </li></ul>
        </details>
      </section>
      <section v-if="excluded.length" class="m4-panel">
        <h3>本次未纳入的人员</h3>
        <ul><li v-for="row in excluded" :key="row.recordId">{{ row.candidateName }}：{{ row.reason }}</li></ul>
      </section>
    </template>
  </div>
</template>
