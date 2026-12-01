<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../clinic'
import PortalCard from './PortalCard.vue'
import PortalModal from './PortalModal.vue'
import PayModal from './PayModal.vue'
import { act, cash, data, pending, printDocument, receiptLines } from './store'

const route = useRoute()
const selected = ref('')
const patient = computed(() => data.value.patients.find((row) => row.id === selected.value))
const ledger = ref({ bills: [], receipts: [] })
const modal = ref('')
const receiptId = ref('')
const busy = ref(false)
const error = ref('')
const refundBill = ref(null)
const payment = ref([])
const queue = ref({ pending: [], refunds: [] })
const queueError = ref('')
const queueMode = computed(() => route.query.queue === 'refunds' ? 'refunds' : route.query.queue === 'pending' ? 'pending' : '')
const refundable = computed(() => ledger.value.bills.filter((bill) => bill.status === 'paid' &&
  (!route.query.bill || route.query.bill === bill.id) &&
  (bill.kind === 'prescription' ? data.value.prescriptions.some((row) => row.id === bill.id && row.status === 'paid') :
    bill.kind === 'registration' ? data.value.visits.some((row) => row.id === bill.encounter_id && row.status === 'waiting') :
      !data.value.reports.some((row) => 'CK-' + row.id === bill.id && row.result))))
const rows = computed(() => ledger.value.bills.filter((row) => row.status === 'pending'))
const insurance = (row) => Math.round(row.amount * .7)
const billLines = computed(() => rows.value.map((row) => ({
  key: row.id, name: row.item, type: row.kind === 'prescription' ? '处方' : '次', amount: row.amount, covered: insurance(row),
})))
const sum = computed(() => rows.value.reduce((amount, row) => amount + row.amount, 0))
const coverage = computed(() => rows.value.reduce((amount, row) => amount + insurance(row), 0))
const receipts = computed(() => ledger.value.receipts)
const receipt = computed(() => receipts.value.find((row) => row.id === receiptId.value) || receipts.value[0])
const windowTotal = computed(() => data.value.todayReceipts.reduce((amount, row) => amount + row.net_personal, 0))
async function refund() {
  if (await act('refund', { id: refundBill.value.id }, '退费完成，共享账单已更新')) { refundBill.value = null; await lookup() }
}
let request = 0

async function lookup(showFeedback = false) {
  const current = ++request
  error.value = ''
  busy.value = Boolean(selected.value)
  if (!selected.value) return
  try {
    const result = await api('/portal/billing/' + selected.value)
    if (request !== current) return
    ledger.value = result
    if (showFeedback) {
      ElMessage.success(rows.value.length ? '已查询待结算单据' : '当前患者暂无待结算单据')
    }
  } catch (failure) {
    if (request === current) error.value = failure.message
  } finally {
    if (request === current) busy.value = false
  }
}

watch(selected, () => {
  ledger.value = { bills: [], receipts: [] }
  receiptId.value = ''
  lookup()
})
watch(() => route.query.patient, (id) => {
  selected.value = data.value.patients.find((row) => row.id === id)?.id ||
    data.value.patients.find((row) => row.campus_id === '20230101')?.id || ''
}, { immediate: true })
watch(() => data.value, () => lookup())
let queueRequest = 0
watch([queueMode, data], async ([mode]) => {
  const current = ++queueRequest
  if (!mode) return
  queueError.value = ''
  try {
    const result = await api('/portal/billing/queue')
    if (current === queueRequest) queue.value = result
  } catch (error) {
    if (current === queueRequest) queueError.value = error.message
  }
}, { immediate: true })

function openPayment() {
  payment.value = [...rows.value]
  modal.value = 'pay'
}

async function paid(id) {
  receiptId.value = id
  modal.value = ''
  await lookup()
  if (receipt.value) modal.value = 'receipt'
}
</script>

<template>
  <header class="staff-heading"><h1>收费结算</h1></header>
  <PortalCard v-if="queueMode" :title="queueMode === 'refunds' ? '发药窗口转办退费' : '待结算患者'">
    <div class="portal-table-wrap"><table class="portal-table">
      <thead><tr><th>患者</th><th>{{ queueMode === 'refunds' ? '处方编号' : '待结算' }}</th><th>操作</th></tr></thead>
      <tbody>
        <tr v-for="entry in queue[queueMode]" :key="entry.id || entry.patient_id">
          <td>{{ entry.name }} · {{ entry.campus_id }}</td>
          <td>{{ entry.id || entry.pending_count + ' 项 · ' + cash(entry.pending_amount) }}</td>
          <td><RouterLink class="portal-text-btn" :to="{ path: '/staff/billing', hash: entry.id ? '#billing-refund' : '#billing-patient', query: { queue: queueMode, patient: entry.patient_id, bill: entry.id } }">{{ queueMode === 'refunds' ? '处理这张处方' : '查看待结算单据' }}</RouterLink></td>
        </tr>
        <tr v-if="!queue[queueMode].length"><td colspan="3" class="portal-empty">{{ queueMode === 'refunds' ? '暂无转办退费' : '暂无待结算患者' }}</td></tr>
      </tbody>
    </table></div>
    <p v-if="queueError" role="alert" class="portal-form-error">{{ queueError }}</p>
  </PortalCard>
  <div class="portal-grid staff-grid">
    <div class="portal-stack">
      <PortalCard id="billing-patient" title="患者信息">
        <div class="portal-copy">
          <form class="portal-filter in-card" @submit.prevent="lookup(true)">
            <label>患者<select v-model="selected" aria-label="患者" :disabled="Boolean(route.query.bill)" required><option value="">请选择</option><option v-for="row in data.patients" :key="row.id" :value="row.id">{{ row.name }} · {{ row.campus_id }}</option></select></label>
            <button class="portal-btn primary" :disabled="busy || !selected">查询待结算单据</button>
          </form>
          <p v-if="patient">姓名　{{ patient.name }}　　患者编号　{{ patient.campus_id }}</p>
          <p v-if="error" class="portal-form-error" role="alert">{{ error }}</p>
        </div>
      </PortalCard>
      <PortalCard title="待结算费用列表">
        <div class="portal-table-wrap"><table class="portal-table">
          <thead><tr><th>费用项目</th><th>规格</th><th>数量</th><th>单价</th><th>金额</th><th>医保报销</th><th>个人支付</th></tr></thead>
          <tbody>
            <tr v-for="row in billLines" :key="row.key">
              <td>{{ row.name }}</td><td>{{ row.type }}</td><td>1</td><td>{{ cash(row.amount) }}</td><td>{{ cash(row.amount) }}</td><td>{{ cash(row.covered) }}</td><td>{{ cash(row.amount - row.covered) }}</td>
            </tr>
            <tr v-if="!rows.length"><td class="portal-empty" colspan="7">{{ busy ? '正在查询…' : '暂无待结算费用' }}</td></tr>
          </tbody>
        </table></div>
      </PortalCard>
    </div>
    <div class="portal-stack">
      <PortalCard title="结算信息">
        <div class="portal-copy">
          <p>费用合计　<strong>{{ cash(sum) }}</strong></p><p>医保报销　<strong>{{ cash(coverage) }}</strong></p>
          <p>个人支付　<strong>{{ cash(sum - coverage) }}</strong></p><p>支付方式　校园卡 / 微信 / 支付宝</p>
        </div>
        <div class="portal-card-actions paired">
          <button class="portal-btn primary" :disabled="busy || !rows.length || Boolean(route.query.bill)" @click="openPayment">确认收费</button>
          <button class="portal-btn" :disabled="!receipt" @click="modal = 'receipt'">打印票据</button>
        </div>
      </PortalCard>
      <PortalCard title="今日收费统计">
        <div class="staff-metrics"><div><span>结算单据</span><strong>{{ data.todayReceipts.length }}</strong></div><div><span>收费总额</span><strong>{{ cash(windowTotal) }}</strong></div>
          <div><span>退费</span><strong>{{ data.todayRefunds }}笔</strong></div></div>
      </PortalCard>
    </div>
  </div>
  <PayModal v-if="modal === 'pay'" :rows="payment" :patient-id="selected" staff @close="modal = ''" @paid="paid" />
  <PortalCard id="billing-refund" title="已支付费用退费">
    <template v-if="route.query.bill" #actions><RouterLink class="portal-text-btn" :to="{ path: '/staff/billing', query: { queue: queueMode, patient: selected } }">查看该患者全部可退款项</RouterLink></template>
    <div class="portal-table-wrap"><table class="portal-table"><thead><tr><th>项目</th><th>金额</th><th>操作</th></tr></thead>
      <tbody><tr v-for="bill in refundable" :key="bill.id"><td>{{ bill.item }}</td><td>{{ cash(bill.amount) }}</td><td><button class="portal-text-btn" :disabled="pending" @click="refundBill = bill">申请退费</button></td></tr><tr v-if="!refundable.length"><td colspan="3" class="portal-empty">暂无可退费项目</td></tr></tbody>
    </table></div>
  </PortalCard>
  <PortalModal v-if="refundBill" title="确认退费" @close="refundBill = null"><p>确认退还 {{ refundBill.item }} {{ cash(refundBill.amount) }}？医保与个人支付部分将分别冲回。</p><div class="portal-dialog-actions"><button class="portal-btn" @click="refundBill = null">取消</button><button class="portal-btn primary" :disabled="pending" @click="refund">确认退费</button></div></PortalModal>
  <PortalModal v-if="modal === 'receipt' && receipt" title="收费票据" @close="modal = ''">
    <div class="portal-form"><label v-if="receipts.length > 1">选择票据<select v-model="receiptId"><option v-for="item in receipts" :key="item.id" :value="item.id">{{ item.day }} · {{ cash(item.amount - item.insurance) }}</option></select></label></div>
    <div class="portal-details"><p v-for="(line, index) in receiptLines(receipt)" :key="index">{{ line }}</p></div>
    <div class="portal-dialog-actions"><button class="portal-btn primary" @click="printDocument('收费票据', receiptLines(receipt))">打印</button></div>
  </PortalModal>
</template>
