<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElDialog } from 'element-plus'
import { ClipboardCheck, History, Package, Pill, Plus, Search, ShieldCheck, TriangleAlert, Wallet } from 'lucide-vue-next'
import PageHeading from '../../components/PageHeading.vue'
import MetricCards from '../../components/MetricCards.vue'
import { api, money, prescriptionStatus, state, submit, timestamp, today } from '../../clinic.js'

const route = useRoute()
const router = useRouter()
const tab = computed(() => route.query.tab === 'stock' ? 'stock' : 'orders')
const orderFilter = ref('all')
const search = ref('')
const showStock = ref(false)
const selected = ref(null)
const busy = ref(false)
const entry = reactive({ drug_id: '', batch: '', expiry: '', quantity: null, request_id: '' })
const metrics = computed(() => [
  { label: '待审方', value: state.prescriptions.filter((item) => item.status === 'review').length, unit: '张', icon: ClipboardCheck, color: 'teal' },
  { label: '待收费', value: state.prescriptions.filter((item) => item.status === 'payment').length, unit: '张', icon: Wallet, color: 'blue' },
  { label: '待取药', value: state.overview.pickup, unit: '张', icon: Pill, color: 'mint' },
  { label: '低库存药品', value: state.overview.low, unit: '种', icon: TriangleAlert, color: 'amber' },
])
const matches = (row) => row.toLowerCase().includes(search.value.trim().toLowerCase())
const orders = computed(() => state.prescriptions.filter((item) => (orderFilter.value === 'all' || item.status === orderFilter.value)
  && matches(`${item.patient_name} ${item.campus_id} ${item.items.map((drug) => drug.name).join(' ')}`)))
const drugs = computed(() => state.drugs.filter((drug) => matches(`${drug.name} ${drug.specification}`)))
const batches = computed(() => state.batches.filter((batch) => matches(`${batch.name} ${batch.batch}`)))
const order = computed(() => state.prescriptions.find((item) => item.id === selected.value))
const recent = ref([])
const courseLimits = ref([])
const historyLoading = ref(false)

watch(selected, async (id) => {
  recent.value = []
  courseLimits.value = []
  const row = state.prescriptions.find((item) => item.id === id)
  if (!row?.patient_id) return
  historyLoading.value = true
  try {
    const [records, limits] = await Promise.all([
      api(`/clinical/patients/${row.patient_id}/recent-prescriptions?days=90&exclude=${id}`),
      api(`/clinical/patients/${row.patient_id}/restrictions`).catch(() => []),
    ])
    if (selected.value === id) {
      recent.value = records
      courseLimits.value = limits
    }
  } catch {
    if (selected.value === id) recent.value = []
  } finally {
    historyLoading.value = false
  }
})

const inCourse = computed(() => new Set(courseLimits.value.map((row) => row.drug_group)))
const transitions = {
  review: { action: 'approve', label: '审核通过' },
  payment: { action: 'pay', label: '模拟收费' },
  paid: { action: 'dispense', label: '确认发药' },
}

const reviewNote = ref('')

function openOrder(id) {
  selected.value = id
  reviewNote.value = ''
}

function changeTab(next) {
  search.value = ''
  router.replace({ name: 'pharmacy', query: next === 'stock' ? { tab: 'stock' } : {} })
}

function openStock() {
  Object.assign(entry, { drug_id: '', batch: '', expiry: '', quantity: null, request_id: crypto.randomUUID() })
  showStock.value = true
}

async function receive() {
  busy.value = true
  try {
    if (await submit('/pharmacy-billing/stock', entry, '入库成功，库存已同步')) {
      showStock.value = false
      changeTab('stock')
    }
  } finally { busy.value = false }
}

async function advance(action, label) {
  busy.value = true
  try {
    if (await submit(`/pharmacy-billing/prescriptions/${selected.value}/actions`, { action, note: action === 'approve' ? reviewNote.value : '' }, `${label}成功`)) {
      selected.value = null
      reviewNote.value = ''
    }
  } finally { busy.value = false }
}
</script>

<template>
  <PageHeading title="药房工作台" description="审核处方、办理模拟收费和发药，管理药品批次库存。">
    <button class="button primary" @click="openStock"><Plus :size="17" /> 药品入库</button>
  </PageHeading>
  <MetricCards :items="metrics" />
  <section class="surface data-panel">
    <div class="table-toolbar">
      <div class="toolbar-tabs" aria-label="药房工作区">
        <button :class="{ chosen: tab === 'orders' }" :aria-pressed="tab === 'orders'" @click="changeTab('orders')"><ClipboardCheck :size="17" /> 处方流转</button>
        <button :class="{ chosen: tab === 'stock' }" :aria-pressed="tab === 'stock'" @click="changeTab('stock')"><Package :size="17" /> 药品库存</button>
      </div>
      <div class="table-filters">
        <label class="search-field"><Search :size="16" /><input v-model="search" aria-label="检索药房记录" :placeholder="tab === 'orders' ? '搜索患者、患者编号或药品' : '搜索药品或批号'" /></label>
        <select v-if="tab === 'orders'" v-model="orderFilter" aria-label="处方状态">
          <option value="all">全部状态</option>
          <option v-for="(label, key) in prescriptionStatus" :key="key" :value="key">{{ label }}</option>
        </select>
      </div>
    </div>
    <div v-if="tab === 'orders'" class="table-scroll">
      <table class="data-table">
        <thead><tr><th>患者</th><th>处方药品</th><th>开立时间</th><th>金额</th><th>状态</th><th>操作</th></tr></thead>
        <tbody><tr v-for="item in orders" :key="item.id">
          <td><strong>{{ item.patient_name }}</strong><small>{{ item.campus_id }}</small></td>
          <td>{{ item.items.map((drug) => drug.name).join('、') }}</td>
          <td>{{ timestamp(item.created_at) }}</td><td>{{ money(item.amount) }}</td>
          <td><span class="status-tag" :class="item.status">{{ prescriptionStatus[item.status] }}</span></td>
          <td><button class="text-link" @click="openOrder(item.id)">查看处方</button></td>
        </tr></tbody>
      </table>
      <div v-if="!orders.length" class="empty-state">暂无匹配的处方</div>
    </div>
    <template v-else>
      <div class="table-block-title"><h2>可用库存</h2><span>按未过期批次汇总</span></div>
      <div class="table-scroll">
        <table class="data-table">
          <thead><tr><th>药品名称</th><th>规格</th><th>可用库存</th><th>单价</th><th>库存状态</th></tr></thead>
          <tbody><tr v-for="drug in drugs" :key="drug.id">
            <td><strong>{{ drug.name }}</strong></td><td>{{ drug.specification }}</td>
            <td><strong :class="{ 'field-error': drug.stock <= drug.threshold }">{{ drug.stock }} {{ drug.unit }}</strong></td>
            <td>{{ money(drug.price) }}</td><td><span class="status-tag" :class="drug.stock <= drug.threshold ? 'waiting' : 'active'">{{ drug.stock === 0 ? '缺货' : drug.stock <= drug.threshold ? '低库存' : '充足' }}</span></td>
          </tr></tbody>
        </table>
        <div v-if="!drugs.length" class="empty-state">暂无匹配的药品</div>
      </div>
      <div class="table-block-title"><h2>库存批次</h2></div>
      <div class="table-scroll">
        <table class="data-table">
          <thead><tr><th>药品名称</th><th>批号</th><th>有效期至</th><th>剩余数量</th><th>状态</th></tr></thead>
          <tbody><tr v-for="batch in batches" :key="batch.id">
            <td><strong>{{ batch.name }}</strong></td><td>{{ batch.batch }}</td><td>{{ batch.expiry }}</td>
            <td>{{ batch.quantity }} {{ batch.unit }}</td><td><span class="status-tag" :class="batch.expiry < state.overview.day ? 'refunded' : 'active'">{{ batch.expiry < state.overview.day ? '已过期' : '有效' }}</span></td>
          </tr></tbody>
        </table>
        <div v-if="!batches.length" class="empty-state">暂无匹配的批次</div>
      </div>
    </template>
  </section>

  <ElDialog v-model="showStock" title="药品入库" width="min(480px, 92vw)" :close-on-click-modal="!busy">
    <form class="field-grid" @submit.prevent="receive">
      <label class="span-two">药品<select v-model="entry.drug_id" aria-label="药品" required><option value="" disabled>请选择药品</option><option v-for="drug in state.drugs" :key="drug.id" :value="drug.id">{{ drug.name }} · {{ drug.specification }}</option></select></label>
      <label>批号<input v-model="entry.batch" maxlength="40" required /></label>
      <label>入库数量<input v-model.number="entry.quantity" type="number" min="1" max="10000" required /></label>
      <label class="span-two">有效期至<input v-model="entry.expiry" type="date" :min="today()" required /></label>
      <div class="form-actions span-two"><button type="button" class="button" @click="showStock = false">取消</button><button type="submit" class="button primary" :disabled="busy">确认入库</button></div>
    </form>
  </ElDialog>

  <ElDialog :model-value="Boolean(order)" title="处方详情" width="min(600px, 92vw)" :close-on-click-modal="!busy" @update:model-value="selected = null">
    <template v-if="order">
      <div class="order-summary"><div><strong>{{ order.patient_name }}</strong><small>患者编号 {{ order.campus_id }} · {{ order.doctor }} 医生<template v-if="order.code"> · 处方号 {{ order.code }}</template></small></div><span class="status-tag" :class="order.status">{{ prescriptionStatus[order.status] }}</span></div>
      <div v-if="order.review_note || order.reviewed_by" class="safety-callout safe">
        <ShieldCheck :size="18" />
        <div><strong>审方意见</strong><p>{{ order.review_note || '审核通过，无补充意见' }}</p><small v-if="order.reviewed_by">审核人 {{ order.reviewed_by }}<template v-if="order.reviewed_at"> · {{ timestamp(order.reviewed_at) }}</template></small></div>
      </div>
      <div v-for="item in order.items" :key="item.drug_id" class="order-item">
        <div class="order-item-head">
          <strong>{{ item.name }}</strong>
          <span v-if="inCourse.has(item.drug_group)" class="status-tag waiting">疗程内重复用药</span>
        </div>
        <p>{{ item.specification }} · {{ item.quantity }} {{ item.unit }} · {{ item.days }} 天疗程</p><p>{{ item.instructions }}</p>
      </div>
      <section class="order-history">
        <div class="order-history-head"><strong><History :size="16" /> 患者近 90 天处方</strong><span>{{ historyLoading ? '加载中…' : `${recent.length} 张` }}</span></div>
        <ul>
          <li v-for="row in recent" :key="row.id">
            <div><span>{{ row.created_text }} · {{ row.department }}</span><em>{{ row.status_label }}</em></div>
            <p>{{ row.items.map((item) => `${item.name} ${item.days} 天`).join('、') }}</p>
          </li>
          <li v-if="!historyLoading && !recent.length">暂无近期处方记录</li>
        </ul>
        <p v-if="courseLimits.length" class="order-history-note"><TriangleAlert :size="15" /> 其中 {{ courseLimits.length }} 项药品仍在疗程内，审核前请与医生确认。</p>
      </section>
      <label v-if="order.status === 'review'" class="review-note-field">审方意见<textarea v-model="reviewNote" maxlength="500" rows="3" placeholder="可填写核对结果、需医生注意的事项；留空则记录为“审核通过，无补充意见”" /></label>
      <div class="form-actions">
        <strong class="order-total">{{ money(order.amount) }}</strong>
        <button v-if="['review', 'payment'].includes(order.status)" class="button" :disabled="busy" @click="advance('cancel', '撤销处方')">撤销处方</button>
        <button v-if="order.status === 'paid'" class="button" :disabled="busy" @click="advance('refund', '模拟退费')">未取药退费</button>
        <button v-if="transitions[order.status]" class="button primary" :disabled="busy"
          @click="advance(transitions[order.status].action, transitions[order.status].label)">{{ transitions[order.status].label }}</button>
      </div>
    </template>
  </ElDialog>
</template>
