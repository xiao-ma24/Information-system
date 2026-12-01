<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">RENT BILLS</div>
        <h1>租金账单</h1>
        <p class="page-desc">
          查看各年度租金账单明细与收缴情况。账单由“租金核算”批量生成，缴费状态支持财务处登记。
        </p>
      </div>
      <div class="page-actions">
        <el-button @click="exportCsv">
          <el-icon><Download /></el-icon>导出当前列表
        </el-button>
        <el-button type="primary" @click="$router.push('/lease/rent')">
          <el-icon><Money /></el-icon>去核算
        </el-button>
      </div>
    </div>

    <section class="panel">
      <div class="summary-row">
        <div class="sum-block">
          <span>{{ year }} 年度应收</span>
          <b>¥ {{ plain(summary.totalAmount) }}</b>
          <em>{{ summary.billCount || 0 }} 份账单</em>
        </div>
        <div class="sum-block success">
          <span>已收租金</span>
          <b>¥ {{ plain(summary.paidAmount) }}</b>
          <em>{{ summary.paidCount || 0 }} 份已缴</em>
        </div>
        <div class="sum-block danger">
          <span>未收租金</span>
          <b>¥ {{ plain(summary.unpaidAmount) }}</b>
          <em>{{ summary.unpaidCount || 0 }} 份待缴</em>
        </div>
        <div class="sum-progress">
          <div class="progress-head">
            <span>年度收缴进度</span>
            <b>{{ summary.collectRate || 0 }}%</b>
          </div>
          <el-progress
            :percentage="Number(summary.collectRate) || 0"
            :stroke-width="9"
            :show-text="false"
            color="#2f5fd0"
          />
          <div class="progress-foot">
            <span>满 6 年预警账单 {{ summary.warningCount || 0 }} 份</span>
            <span class="muted-sm">财务处按月代扣</span>
          </div>
        </div>
      </div>
    </section>

    <section class="panel">
      <div class="panel-head with-border">
        <div class="toolbar">
          <el-select v-model="year" style="width: 120px" @change="load">
            <el-option v-for="y in [2024, 2025, 2026, 2027]" :key="y" :label="`${y} 年`" :value="y" />
          </el-select>
          <el-radio-group v-model="payStatus" @change="noop">
            <el-radio-button :value="null">全部</el-radio-button>
            <el-radio-button :value="0">未缴</el-radio-button>
            <el-radio-button :value="1">已缴</el-radio-button>
          </el-radio-group>
          <el-input
            v-model="keyword"
            placeholder="搜索账单 / 姓名 / 房源"
            clearable
            style="width: 220px"
            :prefix-icon="Search"
          />
        </div>
        <div class="panel-tools">
          <span class="muted-sm">共 {{ filtered.length }} 条</span>
        </div>
      </div>

      <div class="panel-body flush">
        <el-table :data="filtered" :row-class-name="rowClass" empty-text="没有符合条件的账单">
          <el-table-column label="账单编号" width="122">
            <template #default="{ row }"><span class="mono">{{ row.billNo }}</span></template>
          </el-table-column>
          <el-table-column label="承租人 / 租约" min-width="190">
            <template #default="{ row }">
              <div class="person-cell">
                <div class="avatar">{{ row.empName.slice(0, 1) }}</div>
                <div class="person-meta">
                  <b>{{ row.empName }}</b>
                  <span>{{ row.leaseNo }} · {{ row.dept }}</span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="房源" min-width="156">
            <template #default="{ row }">
              <div class="room-line">
                <b>{{ row.building }} {{ row.roomNo }} 室</b>
                <span>{{ row.area }} ㎡ · {{ row.spaceId }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="费用构成" min-width="186">
            <template #default="{ row }">
              <div class="fee-cell">
                <span>基准 ¥ {{ plain(row.basePrice) }}</span>
                <b>× {{ row.coefficient }}</b>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="年限" width="88" align="center">
            <template #default="{ row }">
              <span v-if="row.warning" class="status-tag warn">{{ row.leaseYears }} 年</span>
              <span v-else>{{ leaseYearsText(row.leaseYears) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="应收租金" width="140" align="right">
            <template #default="{ row }">
              <b class="money">¥ {{ plain(row.amount) }}</b>
              <div class="muted-sm">月均 {{ plain(row.monthly) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="92" align="center">
            <template #default="{ row }">
              <span class="status-tag" :class="row.payStatus === 1 ? 'pass' : 'pending'">
                {{ row.payStatusText }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="缴费时间" min-width="146">
            <template #default="{ row }">
              <span class="muted-sm">{{ row.payTime ? dateTime(row.payTime) : '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="104" align="right" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.payStatus === 0" link type="primary" @click="pay(row)">
                登记缴费
              </el-button>
              <span v-else class="muted-sm">已完成</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="panel-foot table-foot">
        <span>筛选结果应收合计 ¥ {{ plain(filteredTotal) }}</span>
        <span class="muted-sm">满 6 年账单以浅红底色提示</span>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { getBills, getBillSummary, payBill } from '@/api/lease'
import { dateTime, leaseYearsText, plain } from '@/utils/format'

const loading = ref(false)
const year = ref(new Date().getFullYear())
const payStatus = ref(null)
const keyword = ref('')
const bills = ref([])
const summary = ref({})

const filtered = computed(() => {
  const kw = keyword.value.trim()
  return bills.value.filter((item) => {
    if (payStatus.value !== null && item.payStatus !== payStatus.value) return false
    if (kw) {
      const text = `${item.billNo}${item.empName}${item.dept}${item.building}${item.roomNo}${item.leaseNo}`
      if (!text.includes(kw)) return false
    }
    return true
  })
})

const filteredTotal = computed(() =>
  filtered.value.reduce((sum, row) => sum + Number(row.amount || 0), 0)
)

const rowClass = ({ row }) => (row.warning ? 'warning-row' : '')

async function load() {
  loading.value = true
  try {
    const [list, summaryData] = await Promise.all([
      getBills({ year: year.value }),
      getBillSummary(year.value)
    ])
    bills.value = list
    summary.value = summaryData
  } finally {
    loading.value = false
  }
}

async function pay(row) {
  try {
    await ElMessageBox.confirm(
      `确认登记 ${row.empName} 的 ${row.billNo} 账单已缴费？应收 ¥ ${plain(row.amount)}。`,
      '登记缴费',
      { confirmButtonText: '确认已缴', cancelButtonText: '取消', type: 'info' }
    )
  } catch {
    return
  }
  await payBill(row.billId)
  ElMessage.success('缴费状态已更新')
  await load()
}

function exportCsv() {
  if (!filtered.value.length) {
    ElMessage.warning('当前列表为空，无法导出')
    return
  }
  const headers = ['账单编号', '年度', '租约编号', '工号', '承租人', '院系', '房源', '面积', '租住年限', '年基准价', '应收租金', '缴费状态', '缴费时间']
  const lines = filtered.value.map((row) => [
    row.billNo,
    row.billYear,
    row.leaseNo,
    row.empId,
    row.empName,
    row.dept,
    `${row.building}${row.roomNo}室`,
    row.area,
    row.leaseYears,
    row.basePrice,
    row.amount,
    row.payStatusText,
    row.payTime ? dateTime(row.payTime) : ''
  ])
  const escape = (value) => `"${String(value ?? '').replace(/"/g, '""')}"`
  const csv = '\uFEFF' + [headers, ...lines].map((line) => line.map(escape).join(',')).join('\r\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = `周转住房租金账单_${year.value}年度.csv`
  link.click()
  URL.revokeObjectURL(link.href)
  ElMessage.success('账单已导出为 CSV')
}

const noop = () => {}

onMounted(load)
</script>

<style scoped>
.summary-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr)) minmax(280px, 1.15fr);
  gap: 22px;
  padding: 20px 22px;
  align-items: center;
}

.sum-block {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding-left: 16px;
  border-left: 3px solid #dbe5f8;
}

.sum-block:nth-child(1) {
  border-left-color: #2f5fd0;
}

.sum-block.success {
  border-left-color: #1f9d6b;
}

.sum-block.danger {
  border-left-color: #d14949;
}

.sum-block span {
  font-size: 12px;
  color: var(--muted);
}

.sum-block b {
  font-size: 21px;
  font-weight: 700;
  letter-spacing: -0.5px;
}

.sum-block.success b {
  color: var(--success);
}

.sum-block.danger b {
  color: var(--danger);
}

.sum-block em {
  font-style: normal;
  font-size: 11px;
  color: var(--muted-2);
}

.sum-progress {
  border-left: 1px solid var(--line-soft);
  padding-left: 22px;
}

.progress-head {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--muted);
  margin-bottom: 8px;
}

.progress-head b {
  color: var(--brand);
  font-size: 14px;
}

.progress-foot {
  display: flex;
  justify-content: space-between;
  font-size: 10.5px;
  color: var(--muted-2);
  margin-top: 7px;
}

.fee-cell {
  display: flex;
  align-items: baseline;
  gap: 6px;
  font-size: 11.5px;
  color: var(--muted);
}

.fee-cell b {
  color: var(--brand);
  font-weight: 600;
}

.table-foot {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--muted);
}

@media (max-width: 1200px) {
  .summary-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .sum-progress {
    border-left: 0;
    padding-left: 0;
    grid-column: span 2;
  }
}
</style>
