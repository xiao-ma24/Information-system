<script setup>
import { computed, onMounted, onBeforeUnmount, ref } from 'vue';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import M3Form from './M3Form.vue';
import { businessText } from './businessCopy.js';
import { notifyInboxChanged } from './inbox.js';
import ResourceHistory from './ResourceHistory.vue';
import CaseRecordHeader from './CaseRecordHeader.vue';
import {
  get,
  post,
  put,
  remove,
  upload,
  materialUrl,
  projects,
  options,
  text,
  date,
  decisionFields,
  editable,
  canDecide,
  parseDates,
} from './api.js';
const props = defineProps({
  category: String,
  recordId: String,
  startNew: Boolean,
});
const emit = defineEmits(['back', 'changed', 'opened']);
const service = computed(() =>
  props.category === 'SCHOLARSHIP' ? 'scholarship' : 'honors',
);
const role = computed(() => session.user?.role),
  student = computed(() => role.value === 'STUDENT');
const selected = ref(null),
  busy = ref(false),
  error = ref(''),
  notice = ref(''),
  mode = ref(props.startNew ? 'new' : ''),
  deleting = ref(false);
const formFields = computed(() => [
  {
    name: 'project',
    label: '具体项目',
    options: options(
      props.category === 'SCHOLARSHIP'
        ? { NATIONAL: projects.NATIONAL }
        : Object.fromEntries(
            Object.entries(projects).filter(([k]) => k !== 'NATIONAL'),
          ),
    ),
    readonly: mode.value === 'edit',
  },
  text('period', '评选批次', 80, { readonly: mode.value === 'edit' }),
  text('ruleRef', '适用通知与规则版本文号／链接'),
  text('statement', '申请陈述与资格、成果说明', 10000, { type: 'textarea' }),
]);
const publicityFields = computed(() => [
  date('startsOn', '公示开始日期'),
  date('endsOn', '公示截止日期'),
  {
    name: 'requiredDays',
    label: '通知要求的工作日数',
    type: 'number',
    min: props.category === 'SCHOLARSHIP' ? 5 : 1,
    max: 366,
    step: 1,
    default: props.category === 'SCHOLARSHIP' ? 5 : 1,
  },
  text('calendarRef', '采用的工作日历依据'),
  text('noticeRef', '公示通知文号／链接'),
  text('holidaysText', '期间内休假日期', 4000, {
    required: false,
    help: 'YYYY-MM-DD，多个日期用空格分隔；不含普通周末。',
  }),
  text('makeupText', '期间内补班日期', 4000, { required: false }),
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
async function detail(id) {
  await act(async () => {
    const data = await get(`/applications/${id}`, abort.signal);
    if (!alive) return;
    if (data.record.category !== props.category)
      throw new Error('这条申请属于其他业务，请返回事项列表选择。');
    selected.value = data;
    mode.value = '';
    deleting.value = false;
  });
}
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
async function save(input) {
  await act(async () => {
    selected.value =
      mode.value === 'edit'
        ? await put(`/applications/${selected.value.record.id}`, {
            ...input,
            category: props.category,
          })
        : await post('/applications', { ...input, category: props.category });
    mode.value = '';
    await load();
    if (props.startNew) emit('opened', selected.value.record.id);
  }, '已保存草稿，请上传材料后提交。');
}
async function submit() {
  await act(
    async () => {
      selected.value = await post(
        `/applications/${selected.value.record.id}/submit`,
      );
      await load();
    },
    props.category === 'SCHOLARSHIP'
      ? '已提交至指导老师，老师端将显示待办理申请。'
      : '已提交至管理端办理。',
  );
}
async function decision(input) {
  await act(async () => {
    selected.value = await post(
      `/applications/${selected.value.record.id}/decision`,
      { ...input, action: mode.value },
    );
    mode.value = '';
    await load();
    notifyInboxChanged();
  }, '办理意见已保存。');
}
async function confirm(input) {
  await act(async () => {
    selected.value = await post(
      `/applications/${selected.value.record.id}/confirm`,
      input,
    );
    mode.value = '';
    await load();
  }, '结果已确认，尚未登记交接或付款。');
}
async function publicize(input) {
  await act(async () => {
    const { holidaysText, makeupText, ...values } = input;
    await post('/publicities', {
      ...values,
      applicationIds: [selected.value.record.id],
      holidays: parseDates(holidaysText),
      makeupDays: parseDates(makeupText),
    });
    selected.value = await get(`/applications/${selected.value.record.id}`);
    mode.value = '';
  }, '公示已登记；截止日完整结束且异议处理完毕后方可结束。');
}
async function closePublicity(input) {
  await act(async () => {
    const p = selected.value.publicities.find((x) => !x.closed);
    await post(`/publicities/${p.id}/close`, input);
    selected.value = await get(`/applications/${selected.value.record.id}`);
    mode.value = '';
    await load();
  }, '公示已结束。');
}
async function addMaterial(event) {
  const file = event.target.files?.[0];
  if (!file) return;
  await act(async () => {
    await upload(selected.value.record.id, file);
    selected.value = await get(`/applications/${selected.value.record.id}`);
  });
  event.target.value = '';
}
async function deleteMaterial(id) {
  await act(async () => {
    await remove(`/applications/${selected.value.record.id}/materials/${id}`);
    selected.value = await get(`/applications/${selected.value.record.id}`);
  });
}
async function deleteDraft() {
  await act(async () => {
    await remove(`/applications/${selected.value.record.id}`);
    selected.value = null;
    deleting.value = false;
    await load();
    emit('back');
  }, '草稿已删除。');
}
const pendingPublicity = computed(() =>
  selected.value?.publicities.find((x) => !x.closed),
);
function reset() {
  selected.value = null;
  mode.value = '';
  error.value = '';
  notice.value = '';
  emit('back');
}
const actions = {
  SUBMIT: '申请提交',
  WAIT_TEACHER_APPROVE: '导师通过',
  WAIT_TEACHER_RETURN: '导师退回',
  WAIT_TEACHER_REJECT: '导师不通过',
  WAIT_UNIT_APPROVE: '单位评议通过',
  WAIT_UNIT_RETURN: '单位退回',
  WAIT_UNIT_REJECT: '单位不通过',
  WAIT_SCHOOL_APPROVE: '学校／授权审定通过',
  WAIT_SCHOOL_RETURN: '审定退回',
  WAIT_SCHOOL_REJECT: '审定不通过',
  CLOSE_UNIT_PUBLICITY: '单位公示结束',
  CLOSE_SCHOOL_PUBLICITY: '学校公示结束',
  CONFIRM: '结果确认',
};
</script>
<template>
  <div class="m3-module">
    <div class="m3-toolbar">
      <ActionButton v-if="!selected" :disabled="busy" @click="reset"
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
      v-if="mode === 'new' || mode === 'edit'"
      :key="mode + (selected?.record.id || '')"
      :title="
        (category === 'SCHOLARSHIP' ? '国家奖学金' : '个人评优') +
        (mode === 'new' ? ' · 新增本人申请' : ' · 修改申请')
      "
      :fields="formFields"
      :initial="
        mode === 'edit'
          ? selected.record
          : { project: category === 'SCHOLARSHIP' ? 'NATIONAL' : '' }
      "
      :busy="busy"
      submit-label="保存草稿"
      @submit="save"
      @cancel="mode === 'new' ? reset() : (mode = '')"
    />
    <section v-else-if="selected">
      <CaseRecordHeader
        :service="service"
        :record="selected.record"
        :student-name="selected.studentName"
        :busy="busy"
        @back="reset"
      />
      <dl class="m3-facts">
        <div>
          <dt>适用规则</dt>
          <dd>{{ selected.record.ruleRef }}</dd>
        </div>
        <div>
          <dt>结果来源</dt>
          <dd>{{ selected.record.resultRef || '尚未确认' }}</dd>
        </div>
      </dl>
      <p class="m3-statement">{{ businessText(selected.record.statement) }}</p>
      <h4>申请材料</h4>
      <ul class="m3-list">
        <li v-for="m in selected.materials" :key="m.id">
          <a :href="materialUrl(selected.record.id, m.id)" download>{{
            m.fileName
          }}</a>
          · {{ Math.ceil(m.fileSize / 1024) }} KB
          <button
            v-if="student && editable(selected.record)"
            class="m3-link"
            :disabled="busy"
            @click="deleteMaterial(m.id)"
          >
            移除
          </button>
        </li>
      </ul>
      <label v-if="student && editable(selected.record)" class="m3-upload"
        >上传PDF／JPG／PNG（每份≤5MB，最多5份）<input
          type="file"
          accept=".pdf,.jpg,.jpeg,.png"
          :disabled="busy"
          @change="addMaterial"
      /></label>
      <div v-if="student && editable(selected.record)" class="m3-actions">
        <ActionButton variant="primary" :loading="busy" @click="submit"
          >提交办理</ActionButton
        ><ActionButton :disabled="busy" @click="mode = 'edit'"
          >编辑申请</ActionButton
        ><ActionButton
          v-if="selected.record.status === 'DRAFT'"
          :disabled="busy"
          @click="deleting = !deleting"
          >删除草稿</ActionButton
        >
      </div>
      <div v-if="deleting" class="m3-callout">
        <p>确认删除这份草稿及其材料？</p>
        <div class="m3-actions">
          <ActionButton :loading="busy" @click="deleteDraft"
            >确认删除</ActionButton
          ><ActionButton @click="deleting = false">取消</ActionButton>
        </div>
      </div>
      <div v-if="canDecide(selected.record, role) && !mode" class="m3-actions">
        <ActionButton
          variant="primary"
          :disabled="busy"
          @click="mode = 'APPROVE'"
          >登记通过意见</ActionButton
        ><ActionButton :disabled="busy" @click="mode = 'RETURN'"
          >退回修改</ActionButton
        ><ActionButton :disabled="busy" @click="mode = 'REJECT'"
          >不通过</ActionButton
        >
      </div>
      <M3Form
        v-if="['APPROVE', 'RETURN', 'REJECT'].includes(mode)"
        :key="mode"
        :title="
          mode === 'APPROVE'
            ? '登记实际审核通过意见'
            : mode === 'RETURN'
              ? '退回申请人补充'
              : '登记不通过结论'
        "
        :fields="decisionFields"
        :busy="busy"
        submit-label="确认办理"
        @submit="decision"
        @cancel="mode = ''"
      />
      <section v-if="selected.publicities.length" class="m3-history">
        <h4>公示记录</h4>
        <ul>
          <li v-for="p in selected.publicities" :key="p.id">
            {{ p.stage === 'UNIT' ? '单位' : '学校' }} · {{ p.startsOn }} 至
            {{ p.endsOn }} · {{ p.closed ? '已结束' : '公示中' }}<br />通知：{{
              p.noticeRef
            }}
            · 日历依据：{{ p.calendarRef }}<br v-if="p.closed" /><span
              v-if="p.closed"
              >结束依据：{{ p.closureRef }}</span
            >
          </li>
        </ul>
      </section>
      <template
        v-if="
          role === 'ADMIN' &&
          ['UNIT_PUBLICITY', 'SCHOOL_PUBLICITY'].includes(
            selected.record.status,
          )
        "
        ><ActionButton
          v-if="!mode"
          :disabled="busy"
          @click="mode = pendingPublicity ? 'close' : 'publicity'"
          >{{ pendingPublicity ? '结束公示' : '登记公示' }}</ActionButton
        ><M3Form
          v-if="mode === 'publicity'"
          title="登记本事项公示"
          :fields="publicityFields"
          :busy="busy"
          @submit="publicize"
          @cancel="mode = ''" /><M3Form
          v-if="mode === 'close'"
          title="确认公示期满与异议处理"
          :fields="[
            text('evidenceRef', '公示结束与异议处理依据'),
            {
              name: 'objectionsResolved',
              label: '所有适用异议已处理完毕',
              type: 'checkbox',
            },
          ]"
          :busy="busy"
          submit-label="结束公示"
          @submit="closePublicity"
          @cancel="mode = ''"
      /></template>
      <template
        v-if="role === 'ADMIN' && selected.record.status === 'WAIT_CONFIRM'"
        ><ActionButton v-if="!mode" variant="primary" @click="mode = 'confirm'"
          >确认来源结果</ActionButton
        ><M3Form
          v-if="mode === 'confirm'"
          title="关联实际获奖／表彰结果"
          :fields="[
            text('resultRef', '权威获奖／表彰结果编号或文号'),
            text('opinion', '确认意见', 2000, { type: 'textarea' }),
          ]"
          :busy="busy"
          @submit="confirm"
          @cancel="mode = ''"
      /></template>
      <section v-if="selected.reviews.length" class="m3-history">
        <h4>办理历史</h4>
        <ol>
          <li v-for="r in selected.reviews" :key="r.id">
            <strong>{{ actions[r.action] || r.action }}</strong> ·
            {{ r.actorId }} · {{ r.createdAt.replace('T', ' ') }}
            <p>{{ r.opinion }}</p>
            <small>依据：{{ r.evidenceRef }}</small>
            <details>
              <summary>查看当时申请内容</summary>
              <p class="m3-statement">
                {{ businessText(JSON.parse(r.snapshotJson).record.statement) }}
              </p>
              <ul class="m3-list">
                <li
                  v-for="m in JSON.parse(r.snapshotJson).materials"
                  :key="m.id"
                >
                  <a :href="materialUrl(selected.record.id, m.id)" download
                    >{{ m.fileName }}（当时材料）</a
                  >
                </li>
              </ul>
            </details>
          </li>
        </ol>
      </section>
      <ResourceHistory
        v-if="selected.record.status === 'CONFIRMED'"
        :key="selected.record.id"
        type="APPLICATION"
        :id="selected.record.id"
        :can-manage="role === 'ADMIN'"
      />
    </section>
    <p v-else-if="busy" role="status">正在读取申请…</p>
  </div>
</template>
