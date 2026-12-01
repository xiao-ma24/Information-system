<script setup>
import { computed, onMounted, ref, watch } from "vue";
import ActionButton from "../../components/ActionButton.vue";
import M4ScopeBar from "./M4ScopeBar.vue";
import M4Status from "./M4Status.vue";
import { focusM4Target } from "./focusTarget.js";
import MasterSubmittedMaterials from "./MasterSubmittedMaterials.vue";
import { applicationDetails, intakeHistory, listApplications, registerScore, reviewEligibility } from "./api.js";
import { useM4Workspace } from "./useM4Workspace.js";

const props = defineProps({ reloadToken: Number });
const { scopes, scopeIndex, scope, busy, error, message: success, run, can, loadGrants } = useM4Workspace();
const applications = ref([]);
const selected = ref(null);
const intake = ref(null);
const filter = ref("");
const query = ref("");
const detailTitle = ref(null);
const visibleApplications = computed(() => {
  const term = query.value.trim().toLowerCase();
  return applications.value.filter((item) => (!filter.value || item.selectionCategory === filter.value)
    && (!term || [item.candidateId, item.sourceApplicationNo, item.majorName]
      .some((value) => String(value ?? "").toLowerCase().includes(term))));
});
const review = ref({ status: "", note: "" });
const emptyScore = () => ({ initialScore: "", initialScoreRef: "", retestScore: "", result: "", bonuses: [] });
const score = ref(emptyScore());
const latestScore = computed(() => selected.value?.scores[0]);
const exempt = computed(() => selected.value?.application.selectionCategory === "MASTER_EXEMPT");
const hasConfirmedRetest = computed(() => selected.value?.application.selectionCategory === "MASTER_FIRST"
  || !!selected.value?.application.retestConfirmedAt);
const categoryLabels = { MASTER_FIRST: "一志愿", MASTER_EXEMPT: "推免", MASTER_TRANSFER: "调剂" };
const reviewLabels = { PENDING: "待核验", PASSED: "通过", FAILED: "不通过" };
const scoreLabels = { QUALIFIED: "合格", NOT_QUALIFIED: "不合格", ABSENT: "缺考" };

function submittedForVersion(version) {
  return intake.value?.submittedMaterialVersions?.filter((item) => item.version_no === version) ?? [];
}

function updateDetails(details) {
  selected.value = details;
  const index = applications.value.findIndex((item) => item.applicationId === details.application.applicationId);
  if (index >= 0) applications.value[index] = details.application;
  review.value = { status: "", note: "" };
  const current = details.scores[0];
  score.value = current
    ? { initialScore: current.initialScore, initialScoreRef: current.initialScoreRef,
        retestScore: current.retestScore ?? "", result: current.result, bonuses: (current.bonuses ?? []).map(item => ({ ...item })) }
    : emptyScore();
}

function load() {
  return run(async () => {
    selected.value = null;
    intake.value = null;
    applications.value = [];
    if (await loadGrants("MASTER_VIEW")) applications.value = await listApplications(scope.value);
  });
}

function open(id) {
  return run(async () => {
    const [details, history] = await Promise.all([applicationDetails(scope.value, id), intakeHistory(scope.value, id)]);
    intake.value = history;
    updateDetails(details);
    await focusM4Target(detailTitle);
  });
}

function saveReview() {
  return run(async () => {
    const id = selected.value.application.applicationId;
    updateDetails(await reviewEligibility(scope.value, id, review.value));
    intake.value = await intakeHistory(scope.value, id);
    success.value = "资格核验结论已保存。";
  });
}

function saveScore() {
  return run(async () => {
    const id = selected.value.application.applicationId;
    const input = {
      ...score.value,
      initialScore: exempt.value ? null : score.value.initialScore,
      initialScoreRef: exempt.value ? null : score.value.initialScoreRef,
      retestScore: score.value.result === "ABSENT" ? null : score.value.retestScore,
      bonuses: score.value.result === "ABSENT" ? [] : score.value.bonuses,
      expectedVersion: latestScore.value?.version ?? 0,
    };
    updateDetails(await registerScore(scope.value, id, input));
    success.value = "成绩版本已保存。";
  });
}

onMounted(load);
watch(() => props.reloadToken, load);
</script>

<template>
  <section class="m4-workspace" aria-labelledby="m4-retest-title">
    <M4ScopeBar v-model="scopeIndex" :scopes :busy :message="success" :error @refresh="load">
      <h2 id="m4-retest-title">硕士复试名单</h2>
    </M4ScopeBar>
    <slot />
    <p v-if="can('MASTER_VIEW') && !busy && !error && !applications.length" class="m4-empty">当前范围暂无复试记录。可切换办理范围，或展开「接收名单与资格材料」。</p>
    <div v-if="applications.length" class="m4-list-tools">
      <div class="m4-scope-controls">
        <label class="m4-inline">选拔类别
          <select v-model="filter" :disabled="busy" @change="selected = null; intake = null">
            <option value="">全部类别</option>
            <option v-for="(label, value) in categoryLabels" :key="value" :value="value">{{ label }}</option>
          </select>
        </label>
        <label class="m4-inline">查找考生
          <input v-model="query" type="search" placeholder="考生标识、志愿编号或专业" />
        </label>
      </div>
      <p class="m4-muted" aria-live="polite">显示 {{ visibleApplications.length }} / {{ applications.length }} 条</p>
    </div>
    <p v-if="applications.length && !visibleApplications.length" class="m4-empty">没有匹配的考生。可更换关键词或选拔类别。</p>
    <p v-if="visibleApplications.length" class="m4-narrow-hint m4-muted">左右滑动表格，可查看完整名单和办理操作。</p>
    <div v-if="visibleApplications.length" class="m4-scroll" tabindex="0" role="region" aria-label="硕士复试名单表格">
      <table class="m4-table">
        <thead>
          <tr><th scope="col">考生标识</th><th scope="col">选拔类别</th><th scope="col">志愿编号</th><th scope="col">报考专业</th>
            <th scope="col">复试资格</th><th scope="col">操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="item in visibleApplications" :key="item.applicationId">
            <td>{{ item.candidateId }}</td><td>{{ categoryLabels[item.selectionCategory] }}</td>
            <td>{{ item.sourceApplicationNo }}</td><td>{{ item.majorName }}</td>
            <td><M4Status :code="item.reviewStatus">{{ reviewLabels[item.reviewStatus] }}</M4Status></td>
            <td><ActionButton :disabled="busy" @click="open(item.applicationId)">查看与办理</ActionButton></td>
          </tr>
        </tbody>
      </table>
    </div>

    <section v-if="selected" class="m4-panel">
      <h3 ref="detailTitle" class="m4-focus-target" tabindex="-1">{{ selected.application.candidateId }} · {{ selected.application.majorName }}</h3>
      <dl class="m4-facts">
        <div><dt>目录与导师资格</dt><dd>{{ selected.application.catalogReady ? "已核对可用" : "需核对来源记录" }}</dd></div>
        <div><dt>复试资格</dt><dd><M4Status :code="selected.application.reviewStatus">{{ reviewLabels[selected.application.reviewStatus] }}</M4Status></dd></div>
        <div v-if="selected.application.selectionCategory !== 'MASTER_FIRST'"><dt>复试确认</dt>
          <dd>{{ selected.application.retestConfirmedAt?.replace("T", " ") || "缺少复试确认" }}</dd>
        </div>
        <div v-if="selected.application.reviewNote"><dt>核验依据或原因</dt><dd>{{ selected.application.reviewNote }}</dd></div>
      </dl>

      <MasterSubmittedMaterials :materials="submittedForVersion(intake?.materials[0]?.version_no)" />

      <form v-if="can('MASTER_REVIEW') && selected.application.reviewStatus === 'PENDING'" class="m4-form" @submit.prevent="saveReview">
        <label>核验结论
          <select v-model="review.status" required :disabled="busy">
            <option value="" disabled>选择核验结论</option>
            <option value="PASSED" :disabled="!selected.application.catalogReady || !hasConfirmedRetest || !intake?.materials.length">通过</option>
            <option value="FAILED">不通过</option>
          </select>
        </label>
        <label class="m4-span">核验依据或原因
          <textarea v-model.trim="review.note" maxlength="255" rows="2" required :disabled="busy" />
        </label>
        <button class="action-button action-button--primary" type="submit" :disabled="busy">保存核验结论</button>
      </form>

      <form v-if="can('MASTER_SCORE') && selected.application.reviewStatus === 'PASSED' && selected.application.catalogReady"
        class="m4-form" @submit.prevent="saveScore">
        <h4 class="m4-span">{{ latestScore ? "更正复试成绩" : "登记复试成绩" }}</h4>
        <label v-if="!exempt">初试成绩（模拟满分 500）
          <input v-model.number="score.initialScore" type="number" min="0" max="500" step="0.01" required :disabled="busy" />
        </label>
        <label v-if="!exempt">初试成绩依据
          <input v-model.trim="score.initialScoreRef" maxlength="255" required :disabled="busy" />
        </label>
        <label>复试结论
          <select v-model="score.result" required :disabled="busy">
            <option value="" disabled>选择复试结论</option>
            <option v-for="(label, value) in scoreLabels" :key="value" :value="value">{{ label }}</option>
          </select>
        </label>
        <label v-if="score.result !== 'ABSENT'">复试成绩（模拟满分 100）
          <input v-model.number="score.retestScore" type="number" min="0" max="100" step="0.01" required :disabled="busy" />
        </label>
        <details v-if="score.result !== 'ABSENT'" class="m4-span">
          <summary>政策加分（有依据时登记）</summary>
          <fieldset v-for="(item, index) in score.bonuses" :key="index" class="m4-form">
            <legend>加分项 {{ index + 1 }}</legend>
            <label>加分项编号<input v-model.trim="item.code" maxlength="32" pattern="[A-Z0-9_\-]{1,32}" required :disabled="busy" /></label>
            <label>分数<input v-model.number="item.score" type="number" min="0.01" max="100" step="0.01" required :disabled="busy" /></label>
            <label>加分依据<input v-model.trim="item.sourceRef" maxlength="255" required :disabled="busy" /></label>
            <ActionButton :disabled="busy" @click="score.bonuses.splice(index, 1)">移除加分项</ActionButton>
          </fieldset>
          <ActionButton :disabled="busy || score.bonuses.length >= 20"
            @click="score.bonuses.push({ code: '', score: '', sourceRef: '' })">添加加分项</ActionButton>
        </details>
        <button class="action-button action-button--primary" type="submit" :disabled="busy">保存成绩版本</button>
      </form>

      <section v-if="selected.scores.length" class="m4-panel">
        <h4>成绩版本记录</h4>
        <div class="m4-scroll" tabindex="0" role="region" aria-label="成绩版本记录表格">
          <table class="m4-table">
            <thead>
              <tr><th scope="col">版本</th><th scope="col">初试成绩</th><th scope="col">初试依据</th>
                <th scope="col">复试成绩</th><th scope="col">复试结论</th><th scope="col">登记时间</th></tr>
            </thead>
            <tbody>
              <tr v-for="item in selected.scores" :key="item.version">
                <td>{{ item.version }}</td><td>{{ item.initialScore ?? "—" }}</td><td>{{ item.initialScoreRef ?? "—" }}</td>
                <td>{{ item.retestScore ?? "—" }}</td><td><M4Status :code="item.result">{{ scoreLabels[item.result] }}</M4Status></td>
                <td>{{ item.verifiedAt?.replace("T", " ") || "—" }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
      <details v-if="intake">
        <summary>复试资格材料与核验记录</summary>
        <ul><li v-for="(item, index) in intake.materials" :key="item.version_no">
          版本 {{ item.version_no }} · {{ item.material_ref }} · {{ reviewLabels[item.check_result] }}
          <MasterSubmittedMaterials v-if="index > 0" :materials="submittedForVersion(item.version_no)" />
        </li></ul>
        <ul><li v-for="(item, index) in intake.reviews" :key="index">
          {{ reviewLabels[item.review_status] }} · {{ item.review_note }} · {{ item.reviewed_at }}
        </li></ul>
      </details>
    </section>
  </section>
</template>
