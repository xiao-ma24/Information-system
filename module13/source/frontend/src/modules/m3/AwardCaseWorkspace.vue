<script setup>
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import AwardApplications from './AwardApplications.vue';
import NationalGrants from './NationalGrants.vue';
import { get } from './api.js';
import {
  allowedCaseModules,
  caseModules,
  caseStages,
  caseItem,
  filterCases,
} from './cases.js';

const props = defineProps({
  service: String,
  context: Object,
  inboxRevision: Number,
});
const route = useRoute(),
  router = useRouter();
const modules = computed(() => allowedCaseModules(session.user));
const current = computed(() => caseModules.find((m) => m.id === props.service));
const all = computed(() => route.query.view === 'all');
const requestId = computed(() =>
  typeof route.query.request === 'string' ? route.query.request : '',
);
const creating = computed(
  () =>
    route.query.action === 'new' &&
    current.value.createRole === session.user?.role,
);
const showingRecord = computed(() => !!requestId.value || creating.value);
const items = ref([]),
  errors = ref([]),
  loading = ref(false),
  search = ref(''),
  period = ref('');
const stage = ref(session.user?.role === 'TEACHER' ? 'REVIEW' : '');
const available = computed(() =>
  filterCases(items.value, { service: all.value ? '' : props.service }),
);
const periods = computed(() =>
  [...new Set(available.value.map((item) => item.record.period))]
    .sort()
    .reverse(),
);
const visible = computed(() =>
  filterCases(available.value, {
    search: search.value,
    stage: stage.value,
    period: period.value,
  }),
);
const createModules = computed(() =>
  (all.value ? modules.value : [current.value]).filter(
    (m) => m.createRole === session.user?.role,
  ),
);
const abort = new AbortController();
let alive = true,
  revision = 0;
onBeforeUnmount(() => {
  alive = false;
  abort.abort();
});
async function load() {
  const version = ++revision;
  loading.value = true;
  const results = await Promise.allSettled(
    modules.value.map(async (module) => {
      const data = await get(module.endpoint, abort.signal);
      return data.map((record) =>
        caseItem(module.id, record, props.context.students, session.user?.role),
      );
    }),
  );
  if (!alive || version !== revision) return;
  const next = [],
    failed = [];
  results.forEach((result, index) => {
    if (result.status === 'fulfilled') next.push(...result.value);
    else failed.push(`${modules.value[index].label}：${result.reason.message}`);
  });
  items.value = next;
  errors.value = failed;
  loading.value = false;
}
function target(service, query = {}) {
  return { name: 'awards', params: { service }, query };
}
function open(item) {
  router.push(
    target(item.service, {
      request: item.record.id,
      ...(all.value ? { view: 'all' } : {}),
    }),
  );
}
function back() {
  router.push(target(props.service, all.value ? { view: 'all' } : {}));
  load();
}
function opened(id) {
  router.replace(
    target(props.service, {
      request: id,
      ...(all.value ? { view: 'all' } : {}),
    }),
  );
}
function resetFilters() {
  search.value = '';
  period.value = '';
  stage.value = session.user?.role === 'TEACHER' ? 'REVIEW' : '';
}
watch(
  () => props.service,
  () => {
    if (!showingRecord.value && !all.value) resetFilters();
  },
);
watch(
  () => props.inboxRevision,
  () => {
    if (!showingRecord.value) load();
  },
);
onMounted(load);
</script>
<template>
  <div class="m3-case-workspace">
    <div class="m3-module m3-case-overview">
      <p class="m3-eyebrow">奖助与评优 · 综合办理</p>
      <nav class="m3-case-tabs" aria-label="奖助与评优分类">
        <RouterLink
          :to="target(service, { view: 'all' })"
          @click="resetFilters"
          :aria-current="all ? 'page' : undefined"
          :class="{ active: all }"
          >全部事项</RouterLink
        >
        <RouterLink
          v-for="module in modules"
          :key="module.id"
          :to="target(module.id)"
          @click="resetFilters"
          :aria-current="!all && service === module.id ? 'page' : undefined"
          :class="{ active: !all && service === module.id }"
          >{{ module.label }}</RouterLink
        >
      </nav>
      <template v-if="!all || showingRecord">
        <ol class="m3-case-flow" :aria-label="`${current.label}办理流程`">
          <li v-for="step in current.steps" :key="step">{{ step }}</li>
        </ol>
      </template>
    </div>
    <NationalGrants
      v-if="showingRecord && service === 'stipend'"
      :key="`stipend:${requestId}:${creating}`"
      :context="context"
      :record-id="requestId"
      :start-new="creating"
      @back="back"
      @changed="load"
      @opened="opened"
    />
    <AwardApplications
      v-else-if="showingRecord"
      :key="`${service}:${requestId}:${creating}`"
      :category="current.category"
      :record-id="requestId"
      :start-new="creating"
      @back="back"
      @changed="load"
      @opened="opened"
    />
    <section v-else class="m3-module">
      <div class="m3-toolbar">
        <div>
          <h3>{{ all ? '全部奖助与评优事项' : current.label + '事项' }}</h3>
          <p class="m3-muted" aria-live="polite">
            共 {{ available.length }} 项 · 办理中
            {{
              available.filter((i) => !['RESULT', 'REJECTED'].includes(i.stage))
                .length
            }}
            项 · 已出结果
            {{ available.filter((i) => i.stage === 'RESULT').length }} 项
          </p>
        </div>
        <div class="m3-actions">
          <ActionButton
            v-for="module in createModules"
            :key="module.id"
            variant="primary"
            @click="
              router.push(
                target(module.id, {
                  action: 'new',
                  ...(all ? { view: 'all' } : {}),
                }),
              )
            "
            >{{ module.createLabel }}</ActionButton
          >
          <ActionButton :disabled="loading" @click="load"
            >刷新事项</ActionButton
          >
        </div>
      </div>
      <div class="m3-case-filters">
        <label
          >搜索事项<input
            v-model="search"
            type="search"
            placeholder="姓名、学号、项目或批次"
        /></label>
        <label
          >办理阶段<select v-model="stage">
            <option value="">全部阶段</option>
            <option v-for="(label, key) in caseStages" :key="key" :value="key">
              {{ label }}
            </option>
          </select></label
        >
        <label
          >评选批次／资助期间<select v-model="period">
            <option value="">全部批次／期间</option>
            <option v-for="value in periods" :key="value" :value="value">
              {{ value }}
            </option>
          </select></label
        >
      </div>
      <p v-for="error in errors" :key="error" class="m3-error" role="alert">
        {{ error }}，可点击“刷新事项”重试。
      </p>
      <p v-if="loading" role="status">正在读取事项…</p>
      <p v-else-if="!visible.length" class="m3-empty">
        {{
          errors.length ? '部分事项未能读取，请重试。' : '暂无符合条件的事项。'
        }}
      </p>
      <p v-else class="m3-muted">显示 {{ visible.length }} 项</p>
      <article v-for="item in visible" :key="item.key" class="m3-card">
        <div>
          <span class="m3-case-category">{{ item.moduleLabel }}</span>
          <p class="m3-muted">
            {{ item.studentName }} · {{ item.record.studentId }} ·
            {{ item.record.period }}
          </p>
          <h3>{{ item.title }}</h3>
          <p class="m3-muted">{{ item.detail }}</p>
          <span class="m3-status">{{ item.statusLabel }}</span>
        </div>
        <ActionButton :disabled="loading" @click="open(item)">{{
          item.actionLabel
        }}</ActionButton>
      </article>
    </section>
  </div>
</template>
