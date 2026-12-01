<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">ANNUAL BILLING</div>
        <h1>租金核算与预警</h1>
        <p class="page-desc">
          按年度批量生成在租租约的租金账单。系统自动计算租住年限、匹配阶梯系数，并在满 6 年时触发强制预警。
        </p>
      </div>
      <div class="page-actions">
        <el-button @click="tierVisible = true">
          <el-icon><Reading /></el-icon>租金档位规则
        </el-button>
      </div>
    </div>

    <section class="panel calc-panel">
      <div class="calc-bar">
        <div class="calc-year">
          <span class="calc-label">核算年度</span>
          <el-input-number
            v-model="year"
            :min="2020"
            :max="2100"
            controls-position="right"
            size="large"
            @change="onYearChange"
          />
          <span class="muted-sm">年度 = 当前账单年度，租住年限按整年计算</span>
        </div>
        <div class="spacer"></div>
        <div class="calc-actions">
          <el-button size="large" :loading="loading" @click="load">
            <el-icon><Refresh /></el-icon>刷新
          </el-button>
          <el-button type="primary" size="large" :loading="generating" @click="generate">
            <el-icon><VideoPlay /></el-icon>开始核算
          </el-button>
        </div>
      </div>
      <div class="calc-hint">
        <el-icon><InfoFilled /></el-icon>
        核算将遍历全部在租租约，按“面积 × 当年市场单价 × 档位系数”生成账单；已缴费账单不会被重算，以保留财务追溯依据。
      </div>
    </section>

    <div class="bill-stats">
      <div class="bill-stat">
        <span>账单数量</span>
        <b>{{ summary.billCount || 0 }}<small>份</small></b>
        <em>已缴 {{ summary.paidCount || 0 }} 份</em>
      </div>
      <div class="bill-stat">
        <span>应收租金</span>
        <b>¥ {{ moneyShort(summary.totalAmount) }}</b>
        <em>{{ year }} 年度应收总额</em>
      </div>
      <div class="bill-stat success">
        <span>已收租金</span>
        <b>¥ {{ moneyShort(summary.paidAmount) }}</b>
        <em>收缴率 {{ summary.collectRate || 0 }}%</em>
      </div>
      <div class="bill-stat danger">
        <span>未收 / 预警</span>
        <b>¥ {{ moneyShort(summary.unpaidAmount) }}</b>
        <em>满 6 年预警 {{ summary.warningCount || 0 }} 户</em>
      </div>
    </div>

    <el-alert
      v-if="warnings.length"
      type="error"
      :closable="false"
      show-icon
      class="warning-banner"
    >
      <template #title>
        已触发满 6 年强制预警（{{ warnings.length }} 户），当前按市场价计费，建议启动退租流程
      </template>
      <div class="warning-list">
        <span v-for="item in warnings" :key="item.billId">
          {{ item.empName }}（{{ item.building }} {{ item.roomNo }} 室，满 {{ item.leaseYears }} 年）
        </span>
      </div>
    </el-alert>

    <section class="panel">
      <div class="panel-head with-border">
        <div>
          <h3 class="panel-title"><span class="bar"></span>{{ year }} 年度账单明细</h3>
          <div class="panel-sub">金额由系统后台运算自动填充，不允许人工修改</div>
        </div>
        <div class="panel-tools">
          <el-tag effect="light" type="info" round>{{ rows.length }} 条</el-tag>
        </div>
      </div>
      <div class="panel-body flush">
        <el-table
          :data="rows"
          :row-class-name="rowClass"
          empty-text="该年度尚未生成账单，请点击“开始核算”"
        >
          <el-table-column label="账单编号" width="126">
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
          <el-table-column label="房源" min-width="160">
            <template #default="{ row }">
              <div class="room-line">
                <b>{{ row.building }} {{ row.roomNo }} 室</b>
                <span>{{ row.area }} ㎡</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="租住年限" width="120" align="center">
            <template #default="{ row }">
              <span v-if="row.warning" class="status-tag warn">满 {{ row.leaseYears }} 年</span>
              <span v-else>{{ leaseYearsText(row.leaseYears) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="适用档位" width="132" align="center">
            <template #default="{ row }">
              <div class="tier-cell">
                <b>第 {{ row.tierId }} 档</b>
                <span>× {{ row.coefficient }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="年基准价" width="136" align="right">
            <template #default="{ row }">¥ {{ plain(row.basePrice) }}</template>
          </el-table-column>
          <el-table-column label="应收租金" width="150" align="right">
            <template #default="{ row }">
              <b class="money">¥ {{ plain(row.amount) }}</b>
              <div class="muted-sm">月均 {{ plain(row.monthly) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="缴费状态" width="96" align="center">
            <template #default="{ row }">
              <span class="status-tag" :class="row.payStatus === 1 ? 'pass' : 'pending'">
                {{ row.payStatusText }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="86" align="right">
            <template #default="{ row }">
              <el-button v-if="row.payStatus === 0" link type="warning" @click="pay(row)">
                登记缴费
              </el-button>
              <span v-else class="muted-sm">已缴</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="panel-foot table-foot">
        <span>应收合计 ¥ {{ plain(summary.totalAmount) }} · 已收 ¥ {{ plain(summary.paidAmount) }}</span>
        <span class="muted-sm">满 6 年行以红色高亮提示</span>
      </div>
    </section>

    <el-dialog v-model="tierVisible" title="租金档位规则" width="720px">
      <div class="tier-note">
        租金系数相对于房屋年基准价。第 6 年起与市场价平齐（系数 1.00），第 7 年起上浮，形成“逐年递增促退租”机制。
      </div>
      <el-table :data="tiers" size="small">
        <el-table-column prop="tierId" label="档位" width="80" align="center" />
        <el-table-column label="年限区间" width="150">
          <template #default="{ row }">
            {{ row.yearTo === null ? `${row.yearFrom} 年及以上` : `${row.yearFrom} - ${row.yearTo} 年` }}
          </template>
        </el-table-column>
        <el-table-column label="租金系数" width="126" align="center">
          <template #default="{ row }">
            <b class="money">× {{ row.coefficient }}</b>
          </template>
        </el-table-column>
        <el-table-column label="市场价标识" width="118" align="center">
          <template #default="{ row }">
            <el-tag :type="row.vsMarket === 1 ? 'danger' : 'info'" effect="light" size="small">
              {{ row.vsMarket === 1 ? '市场价 / 上浮' : '优惠价' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="政策说明" min-width="260" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { generateBills, getBillSummary, getBills, getTiers } from '@/api/lease'
import { leaseYearsText, moneyShort, plain } from '@/utils/format'

const loading = ref(false)
const generating = ref(false)
const year = ref(new Date().getFullYear())
const rows = ref([])
const summary = ref({})
const tiers = ref([])
const tierVisible = ref(false)

const warnings = computed(() => rows.value.filter((row) => row.warning))

const rowClass = ({ row }) => (row.warning ? 'warning-row' : '')

async function load() {
  loading.value = true
  try {
    const [billRows, summaryData] = await Promise.all([
      getBills({ year: year.value }),
      getBillSummary(year.value)
    ])
    rows.value = billRows
    summary.value = summaryData
  } finally {
    loading.value = false
  }
}

function onYearChange() {
  load()
}

async function generate() {
  try {
    await ElMessageBox.confirm(
      `将对 ${year.value} 年度全部在租租约进行批量核算，已缴费账单保持不变。是否继续？`,
      '开始年度核算',
      { confirmButtonText: '开始核算', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  generating.value = true
  try {
    const result = await generateBills(year.value)
    await load()
    const parts = []
    if (result.created) parts.push(`新增 ${result.created} 条`)
    if (result.updated) parts.push(`更新 ${result.updated} 条`)
    if (result.skippedPaid) parts.push(`跳过已缴 ${result.skippedPaid} 条`)
    ElMessage.success(
      `${year.value} 年度核算完成：${parts.join('，') || '无变化'}` +
        (result.warningCount ? `；触发满 6 年预警 ${result.warningCount} 户` : '')
    )
  } finally {
    generating.value = false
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
  const { payBill } = await import('@/api/lease')
  await payBill(row.billId)
  ElMessage.success('缴费状态已更新')
  await load()
}

onMounted(async () => {
  await load()
  try {
    tiers.value = await getTiers()
  } catch {
    tiers.value = []
  }
})
</script>

<style scoped>
.calc-panel {
  padding: 18px 22px;
}

.calc-bar {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
}

.calc-year {
  display: flex;
  align-items: center;
  gap: 11px;
  flex-wrap: wrap;
}

.calc-label {
  font-size: 13px;
  font-weight: 600;
}

.calc-year :deep(.el-input-number) {
  width: 138px;
}

.calc-bar .spacer {
  flex: 1;
}

.calc-actions {
  display: flex;
  gap: 9px;
}

.calc-hint {
  margin-top: 14px;
  display: flex;
  gap: 8px;
  align-items: flex-start;
  font-size: 11.5px;
  color: #6f7f96;
  background: #f6f9ff;
  border-radius: 8px;
  padding: 9px 12px;
  line-height: 1.6;
}

.calc-hint .el-icon {
  color: var(--brand);
  margin-top: 2px;
  flex: none;
}

.bill-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.bill-stat {
  background: #fff;
  border: 1px solid rgba(28, 63, 143, 0.07);
  border-radius: 14px;
  padding: 15px 18px;
  display: flex;
  flex-direction: column;
  gap: 5px;
  box-shadow: var(--shadow-card);
}

.bill-stat span {
  font-size: 12px;
  color: var(--muted);
}

.bill-stat b {
  font-size: 22px;
  font-weight: 700;
  letter-spacing: -0.5px;
}

.bill-stat b small {
  font-size: 11px;
  font-weight: 400;
  color: var(--muted);
  margin-left: 3px;
}

.bill-stat em {
  font-style: normal;
  font-size: 11px;
  color: var(--muted-2);
}

.bill-stat.success b {
  color: var(--success);
}

.bill-stat.danger b {
  color: var(--danger);
}

.warning-banner {
  border-radius: 12px;
}

.warning-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 16px;
  margin-top: 6px;
  font-size: 12px;
}

.tier-cell {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}

.tier-cell b {
  font-size: 12px;
  font-weight: 600;
}

.tier-cell span {
  font-size: 10.5px;
  color: var(--muted);
}

.table-foot {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--muted);
}

.tier-note {
  font-size: 12px;
  color: #6f7f96;
  background: #f6f9ff;
  border-radius: 8px;
  padding: 10px 12px;
  line-height: 1.65;
  margin-bottom: 14px;
}

@media (max-width: 1100px) {
  .bill-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
