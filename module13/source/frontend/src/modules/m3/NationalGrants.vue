<script setup>
import { computed, onMounted, onBeforeUnmount, ref } from 'vue';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import M3Form from './M3Form.vue';
import { businessText } from './businessCopy.js';
import ResourceHistory from './ResourceHistory.vue';
import CaseRecordHeader from './CaseRecordHeader.vue';
import { get, post, put, eligible, options, text, date, money } from './api.js';
const props = defineProps({
  context: Object,
  recordId: String,
  startNew: Boolean,
});
const emit = defineEmits(['back', 'changed', 'opened']);
const admin = computed(() => session.user?.role === 'ADMIN');
const selected = ref(null),
  mode = ref(props.startNew ? 'new' : ''),
  error = ref(''),
  notice = ref(''),
  busy = ref(false);
const fields = computed(() => [
  {
    name: 'studentId',
    label: '学生',
    options: (props.context?.students || []).map((s) => ({
      value: s.studentId,
      label: `${s.studentName} · ${s.studentId}`,
    })),
    readonly: mode.value === 'edit',
  },
  text('period', '资助期间名称', 80, { readonly: mode.value === 'edit' }),
  date('startsOn', '资助开始日期'),
  date('endsOn', '资助截止日期'),
  { name: 'eligibility', label: '本期资格结论', options: options(eligible) },
  {
    ...money,
    required: false,
    help: '未知金额留空；符合资格时必须填写有依据的金额。',
  },
  text('evidenceRef', '本期资格、期间与金额依据'),
  text('reason', '核定说明／资格变化原因', 2000, { type: 'textarea' }),
]);
let alive = true;
const abort = new AbortController();
onBeforeUnmount(() => {
  alive = false;
  abort.abort();
});
async function load() {
  emit('changed');
}
onMounted(() => {
  if (props.recordId) detail(props.recordId);
});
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
async function detail(id) {
  await act(async () => {
    const data = await get(`/grants/${id}`, abort.signal);
    if (!alive) return;
    selected.value = data;
    mode.value = '';
  });
}
async function save(v) {
  await act(async () => {
    const result =
      mode.value === 'edit'
        ? await put(`/grants/${selected.value.record.id}`, {
            ...v,
            expectedRevision: selected.value.record.revision,
          })
        : await post('/grants', { ...v, expectedRevision: 1 });
    selected.value = await get(`/grants/${result.id}`);
    mode.value = '';
    await load();
    if (props.startNew) emit('opened', selected.value.record.id);
  }, '已保存待核定记录，未确认或交接。');
}
async function confirm() {
  await act(async () => {
    await post(`/grants/${selected.value.record.id}/confirm`);
    selected.value = await get(`/grants/${selected.value.record.id}`);
    await load();
  }, '本期核定已确认。名单交接另行登记。');
}
</script>
<template>
  <div class="m3-module">
    <div class="m3-toolbar">
      <ActionButton v-if="!selected" :disabled="busy" @click="emit('back')"
        >返回事项列表</ActionButton
      >
      <ActionButton
        v-if="recordId"
        :disabled="busy || !!mode"
        @click="detail(recordId)"
        >刷新详情</ActionButton
      >
    </div>
    <p v-if="error" class="m3-error" role="alert">{{ error }}</p>
    <p v-if="notice" class="m3-notice" role="status">{{ notice }}</p>
    <M3Form
      v-if="mode"
      :key="mode + (selected?.record.id || '')"
      :title="mode === 'edit' ? '登记本期资格／金额变更' : '新增国家助学金核定'"
      :fields="fields"
      :initial="selected?.record || {}"
      :busy="busy"
      submit-label="保存待核定记录"
      @submit="save"
      @cancel="mode === 'new' ? emit('back') : (mode = '')"
    />
    <section v-else-if="selected">
      <CaseRecordHeader
        service="stipend"
        :record="selected.record"
        :student-name="
          context?.students?.find(
            (s) => s.studentId === selected.record.studentId,
          )?.studentName
        "
        :busy="busy"
        @back="emit('back')"
      />
      <dl class="m3-facts">
        <div>
          <dt>资助期间</dt>
          <dd>
            {{ selected.record.startsOn }} 至 {{ selected.record.endsOn }}
          </dd>
        </div>
        <div>
          <dt>资格结论</dt>
          <dd>{{ eligible[selected.record.eligibility] }}</dd>
        </div>
        <div>
          <dt>核定金额</dt>
          <dd>
            {{
              selected.record.amount === null
                ? '待核实'
                : `¥${Number(selected.record.amount).toFixed(2)}`
            }}
          </dd>
        </div>
        <div>
          <dt>核定依据</dt>
          <dd>{{ selected.record.evidenceRef }}</dd>
        </div>
      </dl>
      <p class="m3-statement">{{ businessText(selected.record.reason) }}</p>
      <div v-if="admin" class="m3-actions">
        <ActionButton
          v-if="selected.record.status === 'DRAFT'"
          variant="primary"
          :loading="busy"
          @click="confirm"
          >确认本期核定</ActionButton
        ><ActionButton :disabled="busy" @click="mode = 'edit'"
          >登记变更（保留原版）</ActionButton
        >
      </div>
      <section v-if="selected.changes.length" class="m3-history">
        <h4>历次资格与金额</h4>
        <details v-for="c in selected.changes" :key="c.revision">
          <summary>第 {{ c.revision }} 版 · {{ c.actorId }}</summary>
          <p>{{ businessText(JSON.parse(c.snapshot).reason) }}</p>
          <p>
            资格：{{ eligible[JSON.parse(c.snapshot).eligibility] }} · 金额：{{
              JSON.parse(c.snapshot).amount ?? '待核实'
            }}
          </p>
          <p>依据：{{ JSON.parse(c.snapshot).evidenceRef }}</p>
        </details>
      </section>
      <ResourceHistory
        v-if="
          selected.record.status !== 'DRAFT' &&
          selected.record.eligibility === 'ELIGIBLE'
        "
        :key="selected.record.id + ':' + selected.record.revision"
        type="GRANT"
        :id="selected.record.id"
        :can-manage="admin"
        @changed="load"
      />
    </section>
    <p v-else-if="busy" role="status">正在读取核定记录…</p>
  </div>
</template>
