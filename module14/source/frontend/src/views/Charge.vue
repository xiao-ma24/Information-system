<template>
  <div class="page">
    <!-- 统计卡片 -->
    <el-row :gutter="16">
      <el-col v-for="c in cards" :key="c.label" :xs="12" :md="6">
        <div class="stat" :style="{ borderTopColor: c.color }">
          <div class="stat-label">{{ c.label }}</div>
          <div class="stat-value num-strong" :style="{ color: c.color }">
            {{ c.money ? formatMoney(c.value) : c.value }}
          </div>
          <div class="stat-hint muted">{{ c.hint }}</div>
        </div>
      </el-col>
    </el-row>

    <div class="panel">
      <el-tabs v-model="tab">
        <!-- ================= 账单 ================= -->
        <el-tab-pane label="账单管理" name="bills">
          <div class="filter-bar">
            <el-select v-model="query.status" placeholder="全部状态" clearable>
              <el-option v-for="(v, k) in CHARGE_STATUS" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
            <el-select v-model="query.item" placeholder="全部项目" clearable>
              <el-option v-for="i in CHARGE_ITEMS" :key="i" :label="i" :value="i" />
            </el-select>
            <el-date-picker
              v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
              range-separator="至" start-placeholder="开单起" end-placeholder="开单止"
              style="width: 240px"
            />
            <el-button type="primary" :icon="Search" @click="reload">查询</el-button>
            <el-button :icon="Refresh" @click="reset">重置</el-button>
            <span class="spacer"></span>
            <el-button type="primary" @click="$router.push('/charge-summary')">应收汇总</el-button>
          </div>

          <el-table :data="rows" v-loading="loading" stripe style="width: 100%">
            <el-table-column prop="bill_no" label="收费单号" width="160" />
            <el-table-column prop="person_name" label="归属人" width="90" />
            <el-table-column prop="person_dept" label="部门" width="130" show-overflow-tooltip />
            <el-table-column prop="charge_item" label="收费项目" width="95" />
            <el-table-column label="应收" width="100" align="right">
              <template #default="{ row }">
                <span class="num-strong">{{ formatMoney(row.amount) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="已缴" width="100" align="right">
              <template #default="{ row }">{{ formatMoney(row.paid_amount) }}</template>
            </el-table-column>
            <el-table-column label="未缴" width="100" align="right">
              <template #default="{ row }">
                <span :class="{ danger: Number(row.amount) - Number(row.paid_amount) > 0 }">
                  {{ formatMoney(Number(row.amount) - Number(row.paid_amount)) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="缴费期限" width="110">
              <template #default="{ row }">
                <span :class="{ danger: isOverdue(row) }">{{ formatDate(row.due_date) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="95">
              <template #default="{ row }">
                <StatusTag :value="row.charge_status" :map="CHARGE_STATUS" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openDetail(row)">详情</el-button>
                <el-button
                  v-if="row.charge_status === 0"
                  link type="danger" @click="onVoid(row)"
                >作废</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination
            v-model:current-page="query.page" v-model:page-size="query.size"
            :total="total" :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next" class="pager"
            @current-change="fetchList" @size-change="reload"
          />
        </el-tab-pane>

        <!-- ================= 收费标准 ================= -->
        <el-tab-pane label="收费标准" name="standards">
          <el-alert type="info" :closable="false" class="tip">
            计费单价全部来自这张表，改这里的价格，开单金额立刻生效。
          </el-alert>
          <el-table :data="standards" size="small" border style="width: 100%">
            <el-table-column prop="charge_item" label="收费项目" width="120" />
            <el-table-column prop="vehicle_type" label="车辆类别/房型" width="140">
              <template #default="{ row }">{{ row.vehicle_type || '—' }}</template>
            </el-table-column>
            <el-table-column prop="billing_unit" label="计费单位" width="100" />
            <el-table-column label="单价" width="110" align="right">
              <template #default="{ row }">{{ formatMoney(row.unit_price) }}</template>
            </el-table-column>
            <el-table-column prop="free_minutes" label="免费时长(分)" width="120" />
            <el-table-column label="生效期间" min-width="200">
              <template #default="{ row }">
                {{ formatDate(row.effective_from) }} ~
                {{ row.effective_to ? formatDate(row.effective_to) : '长期' }}
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="说明" min-width="160" show-overflow-tooltip />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- ============ 详情 + 缴费 ============ -->
    <el-dialog v-model="detailVisible" title="账单详情" width="720px">
      <el-descriptions v-if="current" :column="2" border size="small">
        <el-descriptions-item label="收费单号">{{ current.bill_no }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <StatusTag :value="current.charge_status" :map="CHARGE_STATUS" />
        </el-descriptions-item>
        <el-descriptions-item label="归属人">{{ current.person_name }}</el-descriptions-item>
        <el-descriptions-item label="部门">{{ current.person_dept }}</el-descriptions-item>
        <el-descriptions-item label="收费项目">{{ current.charge_item }}</el-descriptions-item>
        <el-descriptions-item label="费用周期">{{ current.fee_period }}</el-descriptions-item>
        <el-descriptions-item label="应收金额">{{ formatMoney(current.amount) }}</el-descriptions-item>
        <el-descriptions-item label="已缴金额">{{ formatMoney(current.paid_amount) }}</el-descriptions-item>
        <el-descriptions-item label="缴费期限">{{ formatDate(current.due_date) }}</el-descriptions-item>
        <el-descriptions-item label="开单日期">{{ formatDate(current.bill_date) }}</el-descriptions-item>
        <el-descriptions-item label="来源" :span="2">
          {{ sourceText(current.source_type) }} {{ current.remark || '' }}
        </el-descriptions-item>
      </el-descriptions>

      <el-divider content-position="left">缴费记录</el-divider>
      <el-table :data="current?.payments || []" size="small" border empty-text="还没有缴费记录">
        <el-table-column prop="payment_no" label="缴费单号" width="160" />
        <el-table-column label="金额" width="100" align="right">
          <template #default="{ row }">{{ formatMoney(row.paid_amount) }}</template>
        </el-table-column>
        <el-table-column label="方式" width="90">
          <template #default="{ row }">{{ PAY_METHOD[row.pay_method] || '—' }}</template>
        </el-table-column>
        <el-table-column prop="transaction_no" label="流水号" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.transaction_no || '—' }}</template>
        </el-table-column>
        <el-table-column label="缴费时间" width="140">
          <template #default="{ row }">{{ formatDateTime(row.paid_at) }}</template>
        </el-table-column>
        <el-table-column prop="operator_name" label="经办人" width="90" />
      </el-table>

      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 缴费登记 -->
    <el-dialog v-model="payVisible" title="缴费登记" width="460px">
      <p class="muted">
        {{ current?.bill_no }} · {{ current?.person_name }} ·
        未缴 <b class="danger">{{ formatMoney(remain) }}</b> 元
      </p>
      <el-form label-width="90px">
        <el-form-item label="缴费金额">
          <el-input-number v-model="payForm.paidAmount" :min="0.01" :precision="2"
                           :controls="false" style="width: 100%" />
        </el-form-item>
        <el-form-item label="支付方式">
          <el-select v-model="payForm.payMethod" style="width: 100%">
            <el-option v-for="(label, k) in PAY_METHOD" :key="k" :label="label" :value="Number(k)" />
          </el-select>
        </el-form-item>
        <el-form-item label="支付流水号">
          <el-input v-model="payForm.transactionNo"
                    :placeholder="payForm.payMethod === 1 ? '现金可不填' : '非现金必填'" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="payVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitPay">确认缴费</el-button>
      </template>
    </el-dialog>

    <!-- 生成账单 -->
    <el-dialog v-model="genVisible" title="生成账单" width="640px" destroy-on-close>
      <el-tabs v-model="genTab">
        <el-tab-pane label="由抄表生成" name="meter">
          <p class="muted">水电费 = (本期读数 − 上期读数) × 单价，单价取抄表记录里的快照。</p>
          <el-table :data="pendings.readings" size="small" border max-height="300">
            <el-table-column prop="meter_no" label="表计" width="120" />
            <el-table-column prop="dorm_no" label="房间" width="130" />
            <el-table-column prop="period" label="期间" width="90" />
            <el-table-column label="用量" width="90" align="right">
              <template #default="{ row }">{{ row.usage_qty }}</template>
            </el-table-column>
            <el-table-column label="单价" width="80" align="right">
              <template #default="{ row }">{{ formatMoney(row.unit_price) }}</template>
            </el-table-column>
            <el-table-column label="预计金额" width="110" align="right">
              <template #default="{ row }">
                <b>{{ formatMoney(row.usage_qty * row.unit_price) }}</b>
              </template>
            </el-table-column>
            <el-table-column label="" width="80">
              <template #default="{ row }">
                <el-button link type="primary" @click="genMeter(row)">开单</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="由停车生成" name="parking">
          <p class="muted">停车费 = max(0, 停放分钟 − 免费时长) × 每分钟单价。</p>
          <el-form label-width="90px" inline>
            <el-form-item label="归属人">
              <el-select v-model="genParking.ownerPersonId" filterable placeholder="选择人员" style="width: 200px">
                <el-option v-for="p in persons" :key="p.person_id" :label="`${p.name}（${p.person_code}）`" :value="p.person_id" />
              </el-select>
            </el-form-item>
          </el-form>
          <el-table :data="pendings.parkings" size="small" border max-height="260">
            <el-table-column prop="plate_no" label="车牌" width="110" />
            <el-table-column prop="vehicle_type" label="类别" width="110" />
            <el-table-column label="停放分钟" width="100" align="right">
              <template #default="{ row }">{{ row.park_minutes }}</template>
            </el-table-column>
            <el-table-column label="出场时间" width="150">
              <template #default="{ row }">{{ formatDateTime(row.exit_time) }}</template>
            </el-table-column>
            <el-table-column label="" width="80">
              <template #default="{ row }">
                <el-button link type="primary" @click="genParkingBill(row)">开单</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="手工开单" name="manual">
          <p class="muted">用于停车位租金、住宿费等按月计费的项目：金额 = 单价 × 月数。</p>
          <el-form label-width="90px">
            <el-form-item label="归属人">
              <el-select v-model="genManual.personId" filterable placeholder="选择人员" style="width: 100%">
                <el-option v-for="p in persons" :key="p.person_id" :label="`${p.name}（${p.person_code}）· ${p.department || ''}`" :value="p.person_id" />
              </el-select>
            </el-form-item>
            <el-form-item label="收费项目">
              <el-select v-model="genManual.chargeItem" style="width: 100%">
                <el-option v-for="i in CHARGE_ITEMS" :key="i" :label="i" :value="i" />
              </el-select>
            </el-form-item>
            <el-form-item label="车辆类别">
              <el-input v-model="genManual.vehicleType" placeholder="停车费时选填，如 校内车辆" />
            </el-form-item>
            <el-form-item label="月数">
              <el-input-number v-model="genManual.months" :min="1" :max="36" />
            </el-form-item>
            <el-form-item label="费用周期">
              <el-input v-model="genManual.feePeriod" placeholder="如 2026-12" />
            </el-form-item>
            <el-form-item label="备注">
              <el-input v-model="genManual.remark" maxlength="200" />
            </el-form-item>
          </el-form>
          <el-button type="primary" :loading="submitting" @click="submitManual">生成账单</el-button>
        </el-tab-pane>
      </el-tabs>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import StatusTag from '../components/StatusTag.vue'
import { chargeApi, metaApi } from '../api'
import { CHARGE_STATUS, PAY_METHOD } from '../utils/dict'
import { formatDate, formatDateTime, formatMoney } from '../utils/format'

const CHARGE_ITEMS = ['住宿费', '餐费', '维修费', '物业费', '停车费', '水电费']

const tab = ref('bills')
const loading = ref(false)
const submitting = ref(false)
const rows = ref([])
const total = ref(0)
const stats = ref([])
const standards = ref([])
const persons = ref([])
const dateRange = ref(null)

const query = reactive({ status: null, item: '', page: 1, size: 10 })

const cards = computed(() => {
  const sum = (key) => stats.value.reduce((s, r) => s + Number(r[key] || 0), 0)
  const overdue = rows.value.filter(isOverdue).length
  return [
    { label: '应收合计', value: sum('total_amount'), money: true, hint: '不含已作废', color: '#409eff' },
    { label: '已收合计', value: sum('paid_amount'), money: true, hint: '缴费成功', color: '#67c23a' },
    { label: '欠费合计', value: sum('unpaid_amount'), money: true, hint: '待缴 + 部分缴', color: '#f56c6c' },
    { label: '本页逾期', value: overdue, money: false, hint: '已过缴费期限', color: '#e6a23c' }
  ]
})

function isOverdue(row) {
  if (!row || !row.due_date) return false
  if (row.charge_status !== 0 && row.charge_status !== 1) return false
  return String(row.due_date).slice(0, 10) < new Date().toISOString().slice(0, 10)
}

function sourceText(t) {
  return { METER: '抄表生成', PARKING: '停车记录生成', PARK_ANNUAL: '停车包年', PARK_ENTRY: '停车单次' }[t] || '手工开单'
}

async function fetchList() {
  loading.value = true
  try {
    const data = await chargeApi.list({
      status: query.status ?? undefined,
      item: query.item || undefined,
      dateFrom: dateRange.value?.[0],
      dateTo: dateRange.value?.[1],
      page: query.page,
      size: query.size
    })
    rows.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function loadStats() {
  try {
    stats.value = await chargeApi.statistics()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadStandards() {
  try {
    standards.value = await chargeApi.feeStandards()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function reload() {
  query.page = 1
  fetchList()
}

function reset() {
  query.status = null
  query.item = ''
  dateRange.value = null
  reload()
}

// ---------------- 详情 ----------------
const detailVisible = ref(false)
const current = ref(null)

async function openDetail(row) {
  try {
    current.value = await chargeApi.detail(row.charge_id)
    detailVisible.value = true
  } catch (e) {
    ElMessage.error(e.message)
  }
}

// ---------------- 缴费 ----------------
const payVisible = ref(false)
const payForm = reactive({ paidAmount: 0, payMethod: 3, transactionNo: '' })

const remain = computed(() => {
  if (!current.value) return 0
  return Number(current.value.amount) - Number(current.value.paid_amount)
})

function openPay(row) {
  current.value = row
  payForm.paidAmount = Number((Number(row.amount) - Number(row.paid_amount)).toFixed(2))
  payForm.payMethod = 3
  payForm.transactionNo = ''
  payVisible.value = true
}

async function submitPay() {
  if (!payForm.paidAmount || payForm.paidAmount <= 0) {
    ElMessage.warning('缴费金额必须大于 0')
    return
  }
  submitting.value = true
  try {
    const d = await chargeApi.pay(current.value.charge_id, { ...payForm })
    ElMessage.success(`缴费成功，账单状态：${CHARGE_STATUS[d.charge_status]?.label}`)
    payVisible.value = false
    detailVisible.value = false
    fetchList()
    loadStats()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function onVoid(row) {
  try {
    await ElMessageBox.confirm(`确认作废账单 ${row.bill_no}？`, '作废确认', { type: 'warning' })
    await chargeApi.void(row.charge_id)
    ElMessage.success('已作废')
    fetchList()
    loadStats()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作失败')
  }
}

// ---------------- 生成账单 ----------------
const genVisible = ref(false)
const genTab = ref('meter')
const pendings = reactive({ readings: [], parkings: [] })
const genParking = reactive({ ownerPersonId: null })
const genManual = reactive({ personId: null, chargeItem: '住宿费', vehicleType: '', months: 1, feePeriod: '', remark: '' })

async function openGenerate() {
  genVisible.value = true
  try {
    const [r, p] = await Promise.all([chargeApi.pendingReadings(), chargeApi.pendingParkings()])
    pendings.readings = r || []
    pendings.parkings = p || []
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function genMeter(row) {
  submitting.value = true
  try {
    const d = await chargeApi.generateByMeter({ readingId: row.reading_id })
    ElMessage.success(`已开单 ${d.bill_no}，金额 ${formatMoney(d.amount)} 元`)
    genVisible.value = false
    fetchList()
    loadStats()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function genParkingBill(row) {
  if (!genParking.ownerPersonId) {
    ElMessage.warning('请先选择账单归属人')
    return
  }
  submitting.value = true
  try {
    const d = await chargeApi.generateByParking({
      parkingId: row.parking_id,
      ownerPersonId: genParking.ownerPersonId
    })
    ElMessage.success(`已开单 ${d.bill_no}，金额 ${formatMoney(d.amount)} 元`)
    genVisible.value = false
    fetchList()
    loadStats()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function submitManual() {
  if (!genManual.personId) {
    ElMessage.warning('请选择归属人')
    return
  }
  submitting.value = true
  try {
    const d = await chargeApi.generateManual({ ...genManual })
    ElMessage.success(`已开单 ${d.bill_no}，金额 ${formatMoney(d.amount)} 元`)
    genVisible.value = false
    fetchList()
    loadStats()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  fetchList()
  loadStats()
  loadStandards()
  try {
    persons.value = (await metaApi.persons()) || []
  } catch (e) {
    ElMessage.error(e.message)
  }
})
</script>

<style scoped>
.stat {
  background: #fff;
  border-radius: 8px;
  border-top: 3px solid #409eff;
  box-shadow: var(--lg-shadow);
  padding: 16px;
  margin-bottom: 16px;
}

.stat-label { color: #606266; font-size: 13px; }
.stat-value { font-size: 26px; line-height: 1.3; margin: 6px 0 2px; }
.stat-hint { font-size: 12px; }
.spacer { flex: 1; }
.pager { margin-top: 14px; justify-content: flex-end; }
.danger { color: #f56c6c; }
.tip { margin-bottom: 12px; }
</style>
