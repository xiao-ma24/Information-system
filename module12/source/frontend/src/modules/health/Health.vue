<script setup>
import { computed, reactive, ref } from 'vue'
import { ElDialog } from 'element-plus'
import { ClipboardCheck, HeartPulse, ListChecks, Plus, Search, Stethoscope } from 'lucide-vue-next'
import PageHeading from '../../components/PageHeading.vue'
import MetricCards from '../../components/MetricCards.vue'
import { state, submit, today } from '../../clinic.js'

const kindLabels = { exam: '体检', followup: '健康随访' }
const search = ref('')
const kind = ref('all')
const dialog = ref('')
const selected = ref(null)
const busy = ref(false)
const result = ref('')
const entry = reactive({ patient_id: '', kind: 'exam', day: '', notes: '' })
const records = computed(() => state.health.filter((item) => (kind.value === 'all' || kind.value === item.kind)
  && `${item.name} ${item.campus_id}`.includes(search.value.trim())))
const metrics = computed(() => [
  { label: '体检记录', value: state.health.filter((item) => item.kind === 'exam').length, unit: '份', icon: Stethoscope, color: 'teal' },
  { label: '随访记录', value: state.health.filter((item) => item.kind === 'followup').length, unit: '项', icon: HeartPulse, color: 'blue' },
  { label: '待处理', value: state.health.filter((item) => item.status === 'pending').length, unit: '项', icon: ListChecks, color: 'amber' },
  { label: '已办结', value: state.health.filter((item) => item.status === 'done').length, unit: '项', icon: ClipboardCheck, color: 'mint' },
])

function openCreate() {
  Object.assign(entry, { patient_id: '', kind: 'exam', day: today(), notes: '' })
  dialog.value = 'create'
}

function openRecord(item) {
  selected.value = item
  result.value = ''
  dialog.value = 'record'
}

async function save(path, data, label) {
  busy.value = true
  try {
    if (await submit(path, data, label)) dialog.value = ''
  } finally { busy.value = false }
}
</script>

<template>
  <PageHeading title="健康管理" description="登记校内体检摘要和健康随访，跟踪处理结果。">
    <button class="button primary" @click="openCreate"><Plus :size="17" /> 新增健康记录</button>
  </PageHeading>
  <MetricCards :items="metrics" />
  <section class="surface data-panel">
    <div class="table-toolbar"><h2><HeartPulse :size="18" /> 健康记录</h2>
      <div class="table-filters">
        <label class="search-field"><Search :size="16" /><input v-model="search" aria-label="检索健康记录" placeholder="搜索患者或患者编号" /></label>
        <select v-model="kind" aria-label="健康记录类型"><option value="all">全部类型</option><option v-for="(label, key) in kindLabels" :key="key" :value="key">{{ label }}</option></select>
      </div>
    </div>
    <div class="table-scroll"><table class="data-table">
      <thead><tr><th>患者</th><th>类型</th><th>日期</th><th>事项摘要</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="item in records" :key="item.id">
        <td><strong>{{ item.name }}</strong><small>{{ item.campus_id }}</small></td><td>{{ kindLabels[item.kind] }}</td><td>{{ item.day }}</td><td>{{ item.notes }}</td>
        <td><span class="status-tag" :class="item.status === 'done' ? 'active' : 'waiting'">{{ item.status === 'done' ? '已办结' : '待处理' }}</span></td>
        <td><button class="text-link" @click="openRecord(item)">查看记录</button></td>
      </tr></tbody>
    </table><div v-if="!records.length" class="empty-state">暂无匹配的健康记录</div></div>
  </section>

  <ElDialog :model-value="dialog === 'create'" title="新增健康记录" width="min(480px, 92vw)" @update:model-value="dialog = ''">
    <form class="field-grid" @submit.prevent="save('/health/records', entry, '健康记录已登记')">
      <label class="span-two">患者<select v-model="entry.patient_id" aria-label="患者" required><option value="" disabled>请选择已建档患者</option><option v-for="patient in state.patients" :key="patient.id" :value="patient.id">{{ patient.name }} · {{ patient.campus_id }}</option></select></label>
      <label>记录类型<select v-model="entry.kind" aria-label="记录类型"><option v-for="(label, key) in kindLabels" :key="key" :value="key">{{ label }}</option></select></label>
      <label>日期<input v-model="entry.day" type="date" required /></label>
      <label class="span-two">事项摘要<textarea v-model="entry.notes" maxlength="300" required /></label>
      <div class="form-actions span-two"><button type="button" class="button" @click="dialog = ''">取消</button><button type="submit" class="button primary" :disabled="busy">保存记录</button></div>
    </form>
  </ElDialog>
  <ElDialog :model-value="dialog === 'record'" title="健康记录详情" width="min(480px, 92vw)" @update:model-value="dialog = ''">
    <template v-if="selected">
      <div class="order-summary"><div><strong>{{ selected.name }}</strong><small>{{ kindLabels[selected.kind] }} · {{ selected.day }}</small></div></div>
      <p class="record-note">{{ selected.notes }}</p>
      <p v-if="selected.status === 'done'" class="record-note"><strong>处理结果</strong> {{ selected.result }}</p>
      <form v-else class="field-grid" @submit.prevent="save(`/health/records/${selected.id}/complete`, { result }, '健康记录已办结')">
        <label class="span-two">处理结果<textarea v-model="result" maxlength="300" required /></label>
        <div class="form-actions span-two"><button type="submit" class="button primary" :disabled="busy">确认办结</button></div>
      </form>
    </template>
  </ElDialog>
</template>
