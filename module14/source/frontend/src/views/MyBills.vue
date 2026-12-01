<template>
  <div class="page">
    <div class="panel" v-loading="loading">
      <el-form inline @submit.prevent="search">
        <el-form-item label="账单状态">
          <el-select v-model="status" clearable placeholder="全部状态" style="width: 130px" @change="search">
            <el-option v-for="(item, value) in CHARGE_STATUS" :key="value" :label="item.label" :value="Number(value)" />
          </el-select>
        </el-form-item>
        <el-form-item label="开单日期">
          <el-date-picker v-model="dates" type="daterange" value-format="YYYY-MM-DD"
                          start-placeholder="开始日期" end-placeholder="结束日期" @change="search" />
        </el-form-item>
        <el-form-item>
          <el-button native-type="submit" type="primary">查询</el-button>
        </el-form-item>
      </el-form>

      <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />
      <el-table v-else :data="rows" row-key="charge_id" empty-text="没有符合条件的账单">
        <el-table-column prop="bill_no" label="账单编号" min-width="155" />
        <el-table-column prop="charge_item" label="收费项目" min-width="130" />
        <el-table-column label="应缴金额（元）" width="130" align="right">
          <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="实缴金额（元）" width="130" align="right">
          <template #default="{ row }">{{ formatMoney(row.paid_amount) }}</template>
        </el-table-column>
        <el-table-column label="缴费期限" width="115">
          <template #default="{ row }">{{ formatDate(row.due_date) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><StatusTag :value="row.charge_status" :map="CHARGE_STATUS" /></template>
        </el-table-column>
        <el-table-column label="操作" width="85">
          <template #default="{ row }">
            <el-button link type="primary" @click="showBill(row.charge_id)">详情</el-button>
            <el-button v-if="[0, 1].includes(row.charge_status)" link type="success" @click="openPay(row)">去缴费</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-if="!error && total > size" :current-page="page" class="pager"
                     :total="total" :page-size="size" layout="total, prev, pager, next" @update:current-page="changePage" />
    </div>

    <el-dialog v-model="detailOpen" title="账单详情" width="min(760px, 94vw)">
      <div v-loading="detailLoading" class="detail">
        <el-alert v-if="detailError" :title="detailError" type="error" show-icon :closable="false" />
        <template v-else-if="bill">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="账单编号">{{ bill.bill_no }}</el-descriptions-item>
            <el-descriptions-item label="收费项目">{{ bill.charge_item }}</el-descriptions-item>
            <el-descriptions-item label="开单日期">{{ formatDate(bill.bill_date) }}</el-descriptions-item>
            <el-descriptions-item label="账期">{{ bill.fee_period || '—' }}</el-descriptions-item>
          </el-descriptions>
          <h3>缴费记录</h3>
          <el-table :data="bill.payments" empty-text="暂无缴费记录" size="small">
            <el-table-column prop="payment_no" label="缴费单号" min-width="155" />
            <el-table-column label="金额（元）" width="100" align="right">
              <template #default="{ row }">{{ formatMoney(row.paid_amount) }}</template>
            </el-table-column>
            <el-table-column label="方式" width="75">
              <template #default="{ row }">{{ PAY_METHOD[row.pay_method] || '—' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="85">
              <template #default="{ row }">{{ paymentStatuses[row.payment_status] || '—' }}</template>
            </el-table-column>
            <el-table-column label="缴费时间" min-width="140">
              <template #default="{ row }">{{ formatDateTime(row.paid_at) }}</template>
            </el-table-column>
            <el-table-column label="交易流水" width="100">
              <template #default="{ row }">{{ row.transaction_no || '—' }}</template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-dialog>

    <PayDialog v-model:visible="payVisible" :bill-id="payBill.charge_id" :amount="payBill.amount" @paid="load" />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { myBillApi } from '../api'
import StatusTag from '../components/StatusTag.vue'
import PayDialog from '../components/PayDialog.vue'
import { CHARGE_STATUS, PAY_METHOD } from '../utils/dict'
import { formatDate, formatDateTime, formatMoney } from '../utils/format'

const payVisible = ref(false)
const payBill = ref({})
const status = ref()

function openPay(row) {
  payBill.value = row
  payVisible.value = true
}
const dates = ref(null)
const page = ref(1)
const size = 10
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const error = ref('')
let listRequest = 0

async function load() {
  const request = ++listRequest
  loading.value = true
  error.value = ''
  try {
    const result = await myBillApi.list({
      page: page.value, size, status: status.value ?? undefined,
      dateFrom: dates.value?.[0], dateTo: dates.value?.[1]
    })
    if (request === listRequest) {
      rows.value = result.list
      total.value = result.total
    }
  } catch (e) {
    if (request === listRequest) error.value = e.message
  } finally {
    if (request === listRequest) loading.value = false
  }
}

function changePage(value) {
  page.value = value
  load()
}

function search() {
  changePage(1)
}

const paymentStatuses = { 0: '待确认', 1: '成功', 2: '失败', 3: '已退款' }
const detailOpen = ref(false)
const detailLoading = ref(false)
const detailError = ref('')
const bill = ref(null)
let detailRequest = 0

async function showBill(id) {
  const request = ++detailRequest
  bill.value = null
  detailError.value = ''
  detailOpen.value = true
  detailLoading.value = true
  try {
    const result = await myBillApi.detail(id)
    if (request === detailRequest) bill.value = result
  } catch (e) {
    if (request === detailRequest) detailError.value = e.message
  } finally {
    if (request === detailRequest) detailLoading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.pager { justify-content: flex-end; margin-top: 16px; }
.detail { min-height: 90px; }
.detail h3 { margin: 18px 0 8px; font-size: 15px; }
</style>
