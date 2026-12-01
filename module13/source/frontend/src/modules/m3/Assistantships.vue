<script setup>
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import M3Form from './M3Form.vue';
import { businessText } from './businessCopy.js';
import { notifyInboxChanged } from './inbox.js';
import ResourceHistory from './ResourceHistory.vue';
import {
  get,
  post,
  put,
  text,
  date,
  money,
  kinds,
  statuses,
  options,
  decisionFields,
  scopeFields,
  hasActiveJobApplication,
  jobApplicationLabel,
} from './api.js';
const props = defineProps({ context: Object, inboxRevision: Number });
const route = useRoute(),
  router = useRouter();
const role = computed(() => session.user?.role),
  student = computed(() => role.value === 'STUDENT');
const jobs = ref([]),
  appointments = ref([]),
  selected = ref(null),
  applying = ref(null),
  teacherJob = ref(null),
  assessment = ref(null),
  tab = ref('jobs'),
  mode = ref(''),
  error = ref(''),
  notice = ref(''),
  busy = ref(false),
  loading = ref(false);
const jobFields = computed(() => [
  {
    name: 'kind',
    label: '岗位类别',
    options: options(
      role.value === 'TEACHER'
        ? { RESEARCH: kinds.RESEARCH }
        : { TEACHING: kinds.TEACHING, ADMIN: kinds.ADMIN },
    ),
  },
  text('title', '岗位名称', 160),
  ...scopeFields(props.context),
  ...(role.value === 'ADMIN'
    ? [
        {
          name: 'responsibleTeacherId',
          label: '岗位负责老师',
          options: (props.context?.teachers || []).map((t) => ({
            value: t.teacherId,
            label: `${t.teacherName} · ${t.teacherId}`,
          })),
        },
      ]
    : []),
  date('startsOn', '聘任开始日期'),
  date('endsOn', '聘任截止日期'),
  {
    name: 'capacity',
    label: '聘任名额',
    type: 'number',
    min: 1,
    max: 999,
    step: 1,
  },
  text('requirements', '申请条件与岗位职责', 2000, { type: 'textarea' }),
  text('sourceRef', '设岗通知与实际岗位依据'),
]);
const assessmentFields = [
  text('period', '考评期间名称', 80),
  date('startsOn', '本期履职开始日期'),
  date('endsOn', '本期履职截止日期'),
  { name: 'passed', label: '根据实际履职依据考评通过', type: 'checkbox' },
  text('opinion', '实际履职考评意见', 2000, { type: 'textarea' }),
  text('evidenceRef', '履职与考评依据文号／链接'),
];
function manages(job) {
  return (
    (role.value === 'TEACHER' &&
      job.kind === 'RESEARCH' &&
      job.ownerId === session.user?.businessId) ||
    (role.value === 'ADMIN' && job.kind !== 'RESEARCH')
  );
}
let alive = true;
const abort = new AbortController();
onBeforeUnmount(() => {
  alive = false;
  abort.abort();
});
async function load() {
  loading.value = true;
  try {
    const [j, a] = await Promise.all([
      get('/jobs', abort.signal),
      get('/appointments', abort.signal),
    ]);
    if (alive) {
      jobs.value = j;
      appointments.value = a;
      if (selected.value)
        selected.value =
          a.find((x) => x.record.id === selected.value.record.id) || null;
    }
  } catch (e) {
    if (alive) error.value = e.message;
  } finally {
    if (alive) loading.value = false;
  }
}
async function openRequest(id) {
  await load();
  const item = appointments.value.find((a) => a.record.id === id);
  if (item) {
    tab.value = 'appointments';
    select(item);
  } else error.value = '该申请已变化或不在你的办理范围，请刷新待办。';
}
onMounted(() =>
  typeof route.query.request === 'string'
    ? openRequest(route.query.request)
    : load(),
);
watch(
  () => route.query.request,
  (id) => {
    if (typeof id === 'string' && !busy.value && !mode.value) openRequest(id);
  },
);
watch(
  () => props.inboxRevision,
  () => {
    if (
      role.value === 'TEACHER' &&
      !busy.value &&
      !mode.value &&
      !selected.value
    )
      load();
  },
);
async function act(fn, message = '') {
  busy.value = true;
  error.value = '';
  notice.value = '';
  try {
    await fn();
    notice.value = message;
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function saveJob(v) {
  await act(async () => {
    await post('/jobs', v);
    mode.value = '';
    await load();
  }, '岗位已登记并开放申请。');
}
async function toggleJob(j) {
  await act(async () => {
    await put(`/jobs/${j.id}/state`, { open: !j.open });
    await load();
  }, '岗位开放状态已更新。');
}
async function apply(v) {
  await act(async () => {
    selected.value = await post(`/jobs/${applying.value.id}/apply`, v);
    applying.value = null;
    mode.value = '';
    tab.value = 'appointments';
    await load();
  }, '岗位申请已提交至岗位负责老师审批。');
}
async function assignTeacher(v) {
  await act(async () => {
    await put(`/jobs/${teacherJob.value.id}/teacher`, v);
    mode.value = '';
    await load();
    notifyInboxChanged();
  }, '岗位负责老师已指定，申请将由该老师审批。');
}
async function decision(v) {
  await act(async () => {
    await post(`/appointments/${selected.value.record.id}/decision`, {
      ...v,
      action: mode.value,
    });
    mode.value = '';
    await load();
    notifyInboxChanged();
  }, '申请审批结果已保存。');
}
async function withdraw() {
  await act(async () => {
    await post(`/appointments/${selected.value.record.id}/withdraw`);
    mode.value = '';
    await load();
    notifyInboxChanged();
  }, '申请已撤销；岗位仍开放时可再次申请，原记录保留。');
}
async function assess(v) {
  await act(async () => {
    await post(`/appointments/${selected.value.record.id}/assessments`, v);
    mode.value = '';
    await load();
  }, '本期履职考评已登记。');
}
async function allowance(v) {
  await act(async () => {
    await post(`/assessments/${assessment.value.id}/allowance`, v);
    mode.value = '';
    await load();
  }, '津贴已核定；付款仍以实际来源回执为准。');
}
function select(a) {
  selected.value = a;
  mode.value = '';
  error.value = '';
  notice.value = '';
}
function changeTab(value) {
  tab.value = value;
  selected.value = null;
  mode.value = '';
  error.value = '';
  if (route.query.request)
    router.replace({ query: { ...route.query, request: undefined } });
}
</script>
<template>
  <div class="m3-module">
    <div class="m3-toolbar">
      <ActionButton :disabled="busy || loading" @click="load"
        >刷新</ActionButton
      >
    </div>
    <div class="m3-tabs">
      <button
        :class="{ active: tab === 'jobs' }"
        :disabled="busy"
        @click="changeTab('jobs')"
      >
        {{ student ? '可申请岗位' : '岗位管理' }}</button
      ><button
        :class="{ active: tab === 'appointments' }"
        :disabled="busy"
        @click="changeTab('appointments')"
      >
        {{ student ? '我的申请与聘任' : '选聘、考评与津贴' }}
      </button>
    </div>
    <p v-if="error" class="m3-error" role="alert">{{ error }}</p>
    <p v-if="notice" class="m3-notice" role="status">{{ notice }}</p>
    <M3Form
      v-if="mode === 'job'"
      title="登记实际岗位"
      :fields="jobFields"
      :initial="{
        kind: role === 'TEACHER' ? 'RESEARCH' : 'TEACHING',
        unitId: context?.scopes?.[0]?.unitId,
        batchId: context?.scopes?.[0]?.batchId,
      }"
      :busy="busy"
      @submit="saveJob"
      @cancel="mode = ''"
    />
    <M3Form
      v-else-if="mode === 'teacher'"
      :title="`指定负责老师：${businessText(teacherJob.title)}`"
      :fields="[
        {
          name: 'responsibleTeacherId',
          label: '岗位负责老师',
          options: (context?.teachers || []).map((t) => ({
            value: t.teacherId,
            label: `${t.teacherName} · ${t.teacherId}`,
          })),
        },
      ]"
      :initial="{
        responsibleTeacherId: teacherJob.teacherAssigned
          ? teacherJob.ownerId
          : '',
      }"
      :busy="busy"
      @submit="assignTeacher"
      @cancel="mode = ''"
    />
    <section v-else-if="mode === 'apply'">
      <p class="m3-callout">
        岗位负责老师：{{ applying.responsibleTeacherName }} ·
        {{ applying.ownerId }}。申请将交给该老师审批。
      </p>
      <M3Form
        :title="`申请：${businessText(applying.title)}`"
        :fields="[
          text('statement', '本人申请陈述与条件说明', 2000, {
            type: 'textarea',
          }),
        ]"
        :busy="busy"
        submit-label="提交本人申请"
        @submit="apply"
        @cancel="mode = ''"
      />
    </section>
    <section v-else-if="selected">
      <div class="m3-toolbar">
        <div>
          <p class="m3-muted">
            {{ selected.studentName }} · {{ selected.record.studentId }} ·
            {{ kinds[selected.job.kind] }}
          </p>
          <h3>{{ businessText(selected.job.title) }}</h3>
          <span class="m3-status">{{ statuses[selected.record.status] }}</span>
        </div>
        <ActionButton :disabled="busy" @click="changeTab('appointments')"
          >返回列表</ActionButton
        >
      </div>
      <dl class="m3-facts">
        <div>
          <dt>申请次数</dt>
          <dd>第 {{ selected.record.attemptNo || 1 }} 次申请</dd>
        </div>
        <div>
          <dt>聘任期间</dt>
          <dd>{{ selected.job.startsOn }} 至 {{ selected.job.endsOn }}</dd>
        </div>
        <div>
          <dt>岗位负责老师</dt>
          <dd>
            {{
              selected.job.teacherAssigned
                ? `${selected.job.responsibleTeacherName} · ${selected.job.ownerId}`
                : '待指定负责老师'
            }}
          </dd>
        </div>
        <div>
          <dt>选聘意见</dt>
          <dd>{{ selected.record.decisionOpinion || '尚未办理' }}</dd>
        </div>
        <div>
          <dt>选聘依据</dt>
          <dd>{{ selected.record.decisionRef || '尚未登记' }}</dd>
        </div>
      </dl>
      <h4>本人申请</h4>
      <p class="m3-statement">{{ businessText(selected.record.statement) }}</p>
      <ActionButton
        v-if="student && selected.record.status === 'APPLIED' && !mode"
        :disabled="busy"
        @click="mode = 'withdraw'"
        >撤销申请</ActionButton
      >
      <section v-if="mode === 'withdraw'" class="m3-callout">
        <p>
          确认撤销这次申请？撤销后老师不再审批此记录，岗位仍开放时可以再次申请。
        </p>
        <div class="m3-actions">
          <ActionButton variant="primary" :disabled="busy" @click="withdraw"
            >确认撤销</ActionButton
          >
          <ActionButton :disabled="busy" @click="mode = ''"
            >保留申请</ActionButton
          >
        </div>
      </section>
      <div
        v-if="
          selected.canApprove && selected.record.status === 'APPLIED' && !mode
        "
        class="m3-actions"
      >
        <ActionButton variant="primary" @click="mode = 'APPROVE'"
          >批准申请并聘任</ActionButton
        ><ActionButton @click="mode = 'REJECT'">不予聘任</ActionButton>
      </div>
      <M3Form
        v-if="['APPROVE', 'REJECT'].includes(mode)"
        :key="mode"
        :title="
          mode === 'APPROVE' ? '审批三助申请并确认聘任' : '不予批准三助申请'
        "
        :fields="decisionFields"
        :busy="busy"
        @submit="decision"
        @cancel="mode = ''"
      />
      <section v-if="selected.record.status === 'HIRED'" class="m3-history">
        <h4>履职考评与津贴</h4>
        <p v-if="!selected.assessments.length" class="m3-muted">
          暂无考评记录。
        </p>
        <article
          v-for="s in selected.assessments"
          :key="s.id"
          class="m3-assessment"
        >
          <h4>{{ s.period }} · {{ s.passed ? '考评通过' : '未通过' }}</h4>
          <p>{{ s.startsOn }} 至 {{ s.endsOn }}</p>
          <p>{{ s.opinion }}</p>
          <p class="m3-muted">考评依据：{{ s.evidenceRef }}</p>
          <template
            v-if="selected.allowances.some((l) => l.assessmentId === s.id)"
            ><div
              v-for="l in selected.allowances.filter(
                (l) => l.assessmentId === s.id,
              )"
              :key="l.id"
            >
              <p>
                核定津贴：¥{{ Number(l.amount).toFixed(2) }} ·
                {{ statuses[l.status] }}
              </p>
              <p class="m3-muted">金额依据：{{ l.evidenceRef }}</p>
              <ResourceHistory
                type="ALLOWANCE"
                :id="l.id"
                :can-manage="manages(selected.job)"
                @changed="load"
              /></div></template
          ><ActionButton
            v-else-if="s.passed && manages(selected.job) && !mode"
            @click="
              assessment = s;
              mode = 'allowance';
            "
            >核定本期津贴</ActionButton
          >
        </article>
        <ActionButton
          v-if="manages(selected.job) && !mode"
          variant="primary"
          @click="mode = 'assessment'"
          >登记本期考评</ActionButton
        >
        <M3Form
          v-if="mode === 'assessment'"
          title="登记实际履职考评"
          :fields="assessmentFields"
          :busy="busy"
          @submit="assess"
          @cancel="mode = ''"
        />
        <M3Form
          v-if="mode === 'allowance'"
          title="依据实际标准核定津贴"
          :fields="[money, text('evidenceRef', '本期金额标准与核定依据')]"
          :busy="busy"
          @submit="allowance"
          @cancel="mode = ''"
        />
      </section>
    </section>
    <section v-else-if="tab === 'jobs'">
      <ActionButton v-if="!student" variant="primary" @click="mode = 'job'">{{
        role === 'TEACHER' ? '新增本人助研岗位' : '新增助教／助管岗位'
      }}</ActionButton>
      <p v-if="loading" role="status">正在加载…</p>
      <p v-else-if="!jobs.length" class="m3-empty">
        {{ error ? '暂时无法读取岗位。' : '暂无可查看的岗位。' }}
      </p>
      <article v-for="j in jobs" :key="j.id" class="m3-job">
        <div class="m3-toolbar">
          <div>
            <p class="m3-muted">
              {{ kinds[j.kind] }} · {{ j.unitId }} · {{ j.batchId }}批次
            </p>
            <h3>{{ businessText(j.title) }}</h3>
          </div>
          <span class="m3-status">{{
            j.open ? '开放申请' : '已关闭申请'
          }}</span>
        </div>
        <p>{{ j.startsOn }} 至 {{ j.endsOn }} · 名额 {{ j.capacity }}</p>
        <p>
          岗位负责老师：{{
            j.teacherAssigned
              ? `${j.responsibleTeacherName} · ${j.ownerId}`
              : '待指定负责老师（暂不能申请）'
          }}
        </p>
        <p class="m3-statement">{{ businessText(j.requirements) }}</p>
        <p class="m3-muted">
          设岗依据：{{ j.sourceRef }}
        </p>
        <div class="m3-actions">
          <ActionButton
            v-if="student"
            variant="primary"
            :disabled="
              busy ||
              !j.teacherAssigned ||
              hasActiveJobApplication(appointments, j.id)
            "
            @click="
              applying = j;
              mode = 'apply';
            "
            >{{ jobApplicationLabel(appointments, j.id) }}</ActionButton
          ><ActionButton
            v-if="role === 'ADMIN' && j.kind !== 'RESEARCH'"
            :disabled="busy"
            @click="
              teacherJob = j;
              mode = 'teacher';
            "
            >{{
              j.teacherAssigned ? '调整负责老师' : '指定负责老师'
            }}</ActionButton
          >
          <ActionButton
            v-if="!student && manages(j)"
            :disabled="busy"
            @click="toggleJob(j)"
            >{{ j.open ? '关闭申请' : '开放申请' }}</ActionButton
          >
        </div>
      </article>
    </section>
    <section v-else>
      <p v-if="loading" role="status">正在加载…</p>
      <p v-else-if="!appointments.length" class="m3-empty">
        暂无可查看的申请或聘任。
      </p>
      <article v-for="a in appointments" :key="a.record.id" class="m3-card">
        <div>
          <p class="m3-muted">
            {{ kinds[a.job.kind] }} · {{ a.studentName }} ·
            {{ a.record.studentId }}
            · 第 {{ a.record.attemptNo || 1 }} 次申请
          </p>
          <h3>{{ businessText(a.job.title) }}</h3>
          <span class="m3-status">{{ statuses[a.record.status] }}</span>
        </div>
        <ActionButton :disabled="busy" @click="select(a)"
          >查看／办理</ActionButton
        >
      </article>
    </section>
  </div>
</template>
