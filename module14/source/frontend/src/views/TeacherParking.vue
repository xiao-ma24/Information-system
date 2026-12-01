<template>
  <div class="page" v-loading="loading">
    <div class="panel">
      <h2>校内停车</h2>
      <p>面向老师：可办理包年，缴清后自当日起一年内停车；也可以按次停车，每次入校缴费一次。</p>
      <el-alert v-if="data.demoPaymentEnabled" title="课程演示：模拟缴费仅登记账单，不会发生真实扣款。" type="info" :closable="false" />
      <el-alert v-else title="请联系财务登记缴费，缴清后自动生效。" type="info" :closable="false" />
      <div class="toolbar">
        <el-input v-model="plate" placeholder="车牌号，如京A12345" maxlength="8" style="width:220px" />
        <el-button :disabled="busy || !plate.trim()" @click="act(() => parkingApi.bind(plate), '车辆已登记')">登记本人车辆</el-button>
      </div>
      <el-table :data="vehicles" stripe>
        <el-table-column prop="plate_no" label="车牌号" />
        <el-table-column label="包年状态">
          <template #default="{ row }">
            <el-tag :type="coverage(row.plate_no) ? 'success' : 'info'">{{ coverage(row.plate_no) ? '包年有效' : (pending(row.plate_no) ? '待办理' : '按次缴费') }}</el-tag>
            <span v-if="coverage(row.plate_no)"> 至 {{ coverage(row.plate_no).valid_to }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="280">
          <template #default="{ row }">
            <el-button :disabled="busy || !!coverage(row.plate_no) || pending(row.plate_no)" @click="buyAnnual(row)">办理包年</el-button>
            <el-button type="primary" :disabled="busy" @click="enter(row)">模拟车辆入校</el-button>
          </template>
        </el-table-column>
      </el-table>
      <h3>收费标准</h3>
      <el-table :data="data.standards" size="small">
        <el-table-column prop="charge_item" label="项目" />
        <el-table-column label="金额"><template #default="{ row }">{{ money(row.unit_price) }} / {{ row.billing_unit }}</template></el-table-column>
        <el-table-column prop="effective_from" label="生效日" />
        <el-table-column prop="effective_to" label="截止日（空为长期）" />
        <el-table-column label="状态"><template #default="{ row }">{{ row.status === 1 ? '启用' : '停用' }}</template></el-table-column>
      </el-table>
      <p v-if="!data.standards.length">尚未配置收费标准，请联系财务。</p>
    </div>
    <div class="panel">
      <h3>我的停车账单</h3>
      <el-table :data="data.bills" stripe>
        <el-table-column prop="bill_no" label="账单号" min-width="170" />
        <el-table-column prop="plate_no" label="车牌号" />
        <el-table-column prop="charge_item" label="收费项目" />
        <el-table-column label="应缴金额"><template #default="{ row }">{{ money(row.amount) }}</template></el-table-column>
        <el-table-column label="状态"><template #default="{ row }">{{ CHARGE_STATUS[row.charge_status]?.label }}</template></el-table-column>
      </el-table>
    </div>
    <div class="panel">
      <h3>我的入校记录</h3>
      <div class="toolbar">
        <el-date-picker v-model="dates" type="daterange" value-format="YYYY-MM-DD" start-placeholder="入校起始日" end-placeholder="入校截止日" />
        <el-button :disabled="busy" @click="page = 1; reload()">查询</el-button>
      </div>
      <el-table :data="records" stripe>
        <el-table-column prop="plate_no" label="车牌号" />
        <el-table-column prop="entry_time" label="入校时间" min-width="170" />
        <el-table-column prop="exit_time" label="离校时间" min-width="170" />
        <el-table-column label="通行状态"><template #default="{ row }">{{ row.gate_released === 1 ? '已放行' : '待缴费放行' }}</template></el-table-column>
        <el-table-column label="收费（元）" width="110"><template #default="{ row }">{{ money(row.fee) }}</template></el-table-column>
        <el-table-column label="操作" width="160"><template #default="{ row }"><el-button v-if="!row.exit_time" :disabled="busy" @click="onExit(row)">模拟车辆离校</el-button></template></el-table-column>
      </el-table>
      <el-pagination v-model:current-page="page" :page-size="10" :total="total" layout="total, prev, pager, next" @current-change="reload" />
    </div>
  </div>
  <PayDialog v-model:visible="payVisible" :bill-id="payBill.charge_id" :amount="payBill.amount" @paid="afterPay" />
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { parkingApi } from '../api'
import PayDialog from '../components/PayDialog.vue'
import { CHARGE_STATUS } from '../utils/dict'

const data = ref({ permits: [], bills: [], standards: [], demoPaymentEnabled: false })
const plate = ref(''), dates = ref([]), records = ref([]), page = ref(1), total = ref(0)
const loading = ref(false), busy = ref(false)
const payVisible = ref(false), payBill = ref({})
const vehicles = computed(() => [...new Map(data.value.permits.map(p => [p.plate_no, p])).values()])
const pending = (plateNo) => data.value.permits.some(p => p.plate_no === plateNo && p.status === 0)
const money = (value) => `¥${Number(value || 0).toFixed(2)}`
const today = () => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' }).format(new Date())
function coverage(plateNo) {
  return data.value.permits.find(p => p.plate_no === plateNo && p.status === 1 && p.valid_from <= today() && p.valid_to >= today()
    && data.value.bills.some(b => b.source_type === 'PARK_ANNUAL' && b.source_id === p.permit_id && b.charge_status === 2))
}
async function reload() {
  loading.value = true
  try {
    const [summary, result] = await Promise.all([parkingApi.overview(), parkingApi.records({ page: page.value, size: 10, dateFrom: dates.value?.[0], dateTo: dates.value?.[1] })])
    data.value = summary; records.value = result.list; total.value = result.total
  } catch (e) { ElMessage.error(e.message) }
  finally { loading.value = false }
}
async function act(action, message) {
  if (busy.value) return
  busy.value = true
  try { await action(); ElMessage.success(message); await reload() }
  catch (e) { ElMessage.error(e.message) }
  finally { busy.value = false }
}
async function buyAnnual(row) {
  try { await ElMessageBox.confirm('将按当前生效的包年标准生成账单。缴清后自当日起生效一年，有效期内不再收取单次费用。', '办理包年') }
  catch { return }
  await act(() => parkingApi.annual(row.permit_id), '已提交包年申请，等待车辆管理中心办理并开单')
}
async function enter(row) {
  await act(() => parkingApi.enter(row.permit_id), coverage(row.plate_no) ? '包年车辆已放行' : '本次入校账单已生成，请先缴费后通行')
}
async function pay(row) {
  try { await ElMessageBox.confirm(`为 ${row.plate_no} 登记模拟缴费？账单金额 ${money(row.amount)}，不会真实扣款。`, '模拟缴费确认') }
  catch { return }
  await act(() => parkingApi.pay(row.charge_id), '模拟缴费成功')
}
async function onExit(row) {
  busy.value = true
  try {
    const done = await parkingApi.exit(row.parking_id)
    const paid = Number(done?.paidAmount ?? 0)
    ElMessage.success(paid > 0 ? `已离校，出口模拟缴费 ${money(paid)} 元` : '已离校')
    await reload()
  } catch (e) {
    await reload()
    const unpaid = e.status === 409 && data.value.demoPaymentEnabled && data.value.bills.find(
      b => b.source_type === 'PARK_ENTRY' && String(b.source_id) === String(row.parking_id) && [0, 1].includes(b.charge_status)
    )
    if (unpaid) { payBill.value = unpaid; payVisible.value = true }
    else ElMessage.error(e.message)
  } finally { busy.value = false }
}

async function afterPay() {
  await reload()
  ElMessage.success('支付成功，请再次点击离场')
}

onMounted(reload)
</script>

<style scoped>
.page { display: grid; gap: 20px; }
.panel { background: white; border-radius: 8px; padding: 24px; }
.toolbar { display: flex; flex-wrap: wrap; gap: 12px; margin: 20px 0; }
.el-pagination { margin-top: 20px; }
</style>
