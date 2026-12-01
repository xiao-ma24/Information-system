<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { PackageCheck, Pill } from 'lucide-vue-next'
import PortalCard from './PortalCard.vue'
import PortalTabs from './PortalTabs.vue'
import PortalModal from './PortalModal.vue'
import { act, cash, data, pending } from './store'

const tab = ref('paid')
const route = useRoute()
const requestedId = computed(() => typeof route.query.prescription === 'string' ? route.query.prescription : '')
const selectedId = ref('')
const confirmationId = ref('')
const stock = computed(() => new Map(data.value.drugs.map((drug) => [drug.id, drug.stock])))
const shortOfStock = (row) => row.items.some((item) => item.quantity > stock.value.get(item.drug_id))
const eligible = (row) => row.status === 'paid' && !row.refund_requested_at
const confirmation = computed(() => data.value.prescriptions.find((row) =>
  row.id === confirmationId.value && eligible(row)))
const waiting = computed(() => data.value.prescriptions.filter(eligible).sort((a, b) => a.paid_at - b.paid_at))
const rows = computed(() => {
  if (tab.value === 'paid') return waiting.value
  if (tab.value === 'refund') return data.value.prescriptions.filter((row) => row.status === 'paid' && row.refund_requested_at)
    .sort((a, b) => a.refund_requested_at - b.refund_requested_at)
  return data.value.prescriptions.filter((row) => row.status === 'dispensed')
})
const selected = computed(() => rows.value.find((row) => row.id === selectedId.value) ||
  (!requestedId.value ? rows.value[0] : undefined))
const dispensed = computed(() => data.value.prescriptions.filter((row) => row.dispensed_at &&
  new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' }).format(row.dispensed_at) === data.value.day))
const boxes = computed(() => dispensed.value.flatMap((row) => row.items).reduce((sum, row) => sum + row.quantity, 0))
const tabOptions = [['paid', '待发药处方'], ['refund', '退费办理中'], ['dispensed', '已发药记录']]
const paidTime = new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
const stateLabel = (row) => {
  if (row.status === 'dispensed') return '已发药'
  if (row.refund_requested_at) return '退费办理中'
  if (!shortOfStock(row)) return '待发药'
  return row.marked_at ? '待补货' : '库存不足'
}

watch(requestedId, (id) => {
  selectedId.value = id
  confirmationId.value = ''
  const order = data.value.prescriptions.find((row) => row.id === id)
  tab.value = order?.status === 'dispensed' ? 'dispensed' : order?.refund_requested_at ? 'refund' : 'paid'
}, { immediate: true })

function requestDispense(row) {
  selectedId.value = row.id
  confirmationId.value = row.id
}

async function dispense() {
  if (!confirmation.value) return
  if (await act('prescription-action', { id: confirmationId.value, action: 'dispense' }, '已发药，库存已更新')) {
    tab.value = 'dispensed'
    confirmationId.value = ''
  }
}

async function supplyAction(row, action) {
  const messages = { 'supply-hold': '已登记缺药，药库可查看补货需求', 'supply-refund': '已转交收费窗口', 'supply-resume': '已撤回退费转办' }
  if (!await act('prescription-action', { id: row.id, action }, messages[action])) return
  selectedId.value = row.id
  if (action === 'supply-refund') tab.value = 'refund'
  if (action === 'supply-resume') tab.value = 'paid'
}
</script>

<template>
  <header class="staff-heading"><h1>药品出库管理</h1></header>
  <div class="portal-grid staff-grid">
    <PortalCard :title="tabOptions.find(([key]) => key === tab)[1]">
      <PortalTabs v-model="tab" label="处方状态" :options="tabOptions" />
      <div class="portal-table-wrap"><table class="portal-table">
        <thead><tr><th>处方编号</th><th>患者姓名</th><th>药品名称</th><th>缴费时间</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id" :class="{ 'row-selected': selected?.id === row.id }">
            <td>{{ row.code || row.id }}<small v-if="row.dispense_code">发药单 {{ row.dispense_code }}</small></td><td>{{ row.patient_name }}</td><td>{{ row.items.map((item) => item.name).join('、') }}</td>
            <td>{{ row.paid_at ? paidTime.format(row.paid_at) : '—' }}</td>
            <td><span class="portal-status" :class="shortOfStock(row) && eligible(row) ? 'waiting' : row.status">{{ stateLabel(row) }}</span></td>
            <td>
              <div class="portal-actions">
                <button class="portal-text-btn" @click="selectedId = row.id">查看</button>
                <button v-if="eligible(row) && !shortOfStock(row)" class="portal-text-btn" @click="requestDispense(row)">发药</button>
                <button v-if="eligible(row) && shortOfStock(row) && !row.marked_at" class="portal-text-btn" :disabled="pending" @click="supplyAction(row, 'supply-hold')">登记缺药</button>
              </div>
            </td>
          </tr>
          <tr v-if="!rows.length"><td class="portal-empty" colspan="6">暂无对应处方</td></tr>
        </tbody>
      </table></div>
    </PortalCard>
    <div class="portal-stack">
      <PortalCard title="当前处方详情">
        <div v-if="selected" class="portal-copy">
          <h3>药品明细</h3>
          <ul class="portal-list advice-list">
            <li v-for="item in selected.items" :key="item.drug_id"><Pill :size="19" /><div><strong>{{ item.name }} · {{ item.specification }}</strong><p class="preline">用法　{{ item.instructions }}</p><small>数量 {{ item.quantity }}{{ item.unit }} · 库存 {{ data.drugs.find((drug) => drug.id === item.drug_id)?.stock ?? 0 }}{{ item.unit }}</small></div></li>
          </ul>
          <p>患者核对　{{ selected.patient_name }}（{{ selected.campus_id }}）</p>
          <p>取药窗口　3号窗口</p><p>处方金额　{{ cash(selected.amount) }}</p>
          <div v-if="selected.status === 'paid' && selected.marked_at" class="portal-actions">
            <button v-if="selected.refund_requested_at" class="portal-btn" :disabled="pending" @click="supplyAction(selected, 'supply-resume')">撤回退费转办</button>
            <button v-else class="portal-btn" :disabled="pending" @click="supplyAction(selected, 'supply-refund')">转收费退费</button>
          </div>
        </div>
        <p v-else class="portal-empty">暂无处方详情</p>
      </PortalCard>
      <PortalCard title="出库统计">
        <div class="staff-metrics"><div><span>今日发药</span><strong>{{ dispensed.length }}张</strong></div><div><span>已出库</span><strong>{{ boxes }}盒</strong></div><div><span>待发药</span><strong>{{ waiting.length }}张</strong></div></div>
      </PortalCard>
    </div>
  </div>
  <PortalModal v-if="confirmationId" title="确认发药" @close="confirmationId = ''">
    <template v-if="confirmation">
      <p><PackageCheck :size="20" /> 请核对患者 {{ confirmation.patient_name }} 的处方 {{ confirmation.id }}。</p>
      <ul class="portal-list advice-list"><li v-for="item in confirmation.items" :key="item.drug_id">{{ item.name }} × {{ item.quantity }}{{ item.unit }}</li></ul>
    </template>
    <p v-else>这张处方已由其他窗口处理，请返回列表核对。</p>
    <p v-if="confirmation && shortOfStock(confirmation)">库存已变化，请关闭后登记缺药。</p>
    <div class="portal-dialog-actions"><button class="portal-btn" @click="confirmationId = ''">{{ confirmation ? '取消' : '关闭' }}</button><button v-if="confirmation" class="portal-btn primary" :disabled="pending || shortOfStock(confirmation)" @click="dispense">确认发药</button></div>
  </PortalModal>
</template>
