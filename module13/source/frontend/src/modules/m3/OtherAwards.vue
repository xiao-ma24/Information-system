<script setup>
import { computed, onMounted, onBeforeUnmount, ref } from 'vue';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import M3Form from './M3Form.vue';
import { businessText } from './businessCopy.js';
import { get, post, text, scopeFields } from './api.js';
const props = defineProps({ context: Object });
const admin = computed(() => session.user?.role === 'ADMIN');
const data = ref({ programs: [], results: [] }),
  error = ref(''),
  notice = ref(''),
  loading = ref(false),
  busy = ref(false),
  mode = ref(''),
  selected = ref(null);
const fields = computed(() => [
  text('title', '专项项目名称', 160),
  ...scopeFields(props.context),
  text('period', '适用批次', 80),
  text('requirements', '专项要求与适用范围', 2000, { type: 'textarea' }),
  text('missingRules', '待核实的规则缺项', 2000, {
    type: 'textarea',
    required: false,
    help: '规则齐全时可留空；缺项时不自动套用国奖程序。',
  }),
  text('sourceRef', '专项通知来源／文号'),
]);
const resultFields = computed(() => [
  {
    name: 'studentId',
    label: '学生',
    options: (props.context?.students || [])
      .filter(
        (s) =>
          s.unitId === selected.value?.unitId &&
          s.batchId === selected.value?.batchId,
      )
      .map((s) => ({
        value: s.studentId,
        label: `${s.studentName} · ${s.studentId}`,
      })),
  },
  text('result', '来源已有结果', 2000, { type: 'textarea' }),
  text('sourceRef', '实际权威结果来源编号／文号'),
]);
let alive = true;
const abort = new AbortController();
onBeforeUnmount(() => {
  alive = false;
  abort.abort();
});
async function load() {
  loading.value = true;
  try {
    const d = await get('/other', abort.signal);
    if (alive) data.value = d;
  } catch (e) {
    if (alive) error.value = e.message;
  } finally {
    if (alive) loading.value = false;
  }
}
onMounted(load);
async function save(v) {
  busy.value = true;
  error.value = '';
  notice.value = '';
  try {
    if (mode.value === 'program') await post('/other/programs', v);
    else await post(`/other/programs/${selected.value.id}/results`, v);
    mode.value = '';
    await load();
    notice.value = '来源信息已登记。';
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <div class="m3-module">
    <div class="m3-toolbar">
      <div class="m3-actions">
        <ActionButton
          v-if="admin && !mode"
          variant="primary"
          @click="mode = 'program'"
          >登记专项来源</ActionButton
        ><ActionButton :disabled="busy || loading" @click="load"
          >刷新</ActionButton
        >
      </div>
    </div>
    <p v-if="error" class="m3-error" role="alert">{{ error }}</p>
    <p v-if="notice" class="m3-notice" role="status">{{ notice }}</p>
    <M3Form
      v-if="mode"
      :key="mode + (selected?.id || '')"
      :title="
        mode === 'program' ? '登记专项要求与规则缺项' : '引用来源已有结果'
      "
      :fields="mode === 'program' ? fields : resultFields"
      :initial="
        mode === 'program'
          ? {
              unitId: context?.scopes?.[0]?.unitId,
              batchId: context?.scopes?.[0]?.batchId,
            }
          : {}
      "
      :busy="busy"
      @submit="save"
      @cancel="mode = ''"
    />
    <section v-else>
      <p v-if="loading" role="status">正在加载…</p>
      <p v-else-if="!data.programs.length" class="m3-empty">
        {{ error ? '暂时无法读取专项来源。' : '暂无适用的专项来源。' }}
      </p>
      <article v-for="p in data.programs" :key="p.id" class="m3-job">
        <p class="m3-muted">
          {{ p.period }}
        </p>
        <h3>{{ businessText(p.title) }}</h3>
        <p class="m3-statement">{{ businessText(p.requirements) }}</p>
        <p v-if="p.missingRules" class="m3-callout">
          待核实：{{ p.missingRules }}
        </p>
        <p class="m3-muted">来源：{{ p.sourceRef }}</p>
        <section class="m3-history">
          <h4>已有结果</h4>
          <p
            v-if="!data.results.some((r) => r.programId === p.id)"
            class="m3-muted"
          >
            暂无可查看的已有结果。
          </p>
          <p
            v-for="r in data.results.filter((r) => r.programId === p.id)"
            :key="r.id"
          >
            {{ r.studentId }} · {{ businessText(r.result) }}<br /><small
              >来源：{{ r.sourceRef }}</small
            >
          </p>
          <ActionButton
            v-if="admin"
            :disabled="busy"
            @click="
              selected = p;
              mode = 'result';
            "
            >引用已有结果</ActionButton
          >
        </section>
      </article>
    </section>
  </div>
</template>
