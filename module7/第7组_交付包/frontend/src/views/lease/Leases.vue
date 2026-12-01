<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">LEASES &amp; CONTRACTS</div>
        <h1>租约与合同</h1>
        <p class="page-desc">
          查看周转住房租约全貌与电子合同。租约编号以 L 开头，按入住年份顺序编号；合同按分配信息与当年计费标准自动生成。
        </p>
      </div>
      <div class="page-actions">
        <el-button type="primary" @click="$router.push('/lease/allocation')">
          <el-icon><Plus /></el-icon>办理新分配
        </el-button>
      </div>
    </div>

    <div class="stat-grid compact">
      <div class="mini-stat active">
        <span>在租租约</span>
        <b>{{ counts.active }}</b>
        <em>份</em>
      </div>
      <div class="mini-stat warn">
        <span>满 6 年预警</span>
        <b>{{ counts.warning }}</b>
        <em>户</em>
      </div>
      <div class="mini-stat closed">
        <span>已退租</span>
        <b>{{ counts.closed }}</b>
        <em>份</em>
      </div>
      <div class="mini-stat total">
        <span>合同总额（本年度）</span>
        <b>¥ {{ moneyShort(counts.amount) }}</b>
      </div>
    </div>

    <section class="panel">
      <div class="panel-head with-border">
        <div class="filter-pills">
          <button
            v-for="item in statusTabs"
            :key="String(item.value)"
            class="pill"
            :class="{ active: status === item.value }"
            @click="status = item.value"
          >
            {{ item.label }}
            <span>{{ item.count }}</span>
          </button>
        </div>
        <div class="panel-tools">
          <el-input
            v-model="keyword"
            placeholder="搜索租约编号 / 姓名 / 房源"
            clearable
            style="width: 246px"
            :prefix-icon="Search"
          />
        </div>
      </div>

      <div class="panel-body flush">
        <el-table :data="filtered" empty-text="没有符合条件的租约">
          <el-table-column label="租约编号" width="126">
            <template #default="{ row }"><span class="mono">{{ row.leaseNo }}</span></template>
          </el-table-column>
          <el-table-column label="房源" min-width="190">
            <template #default="{ row }">
              <div class="room-line">
                <b>{{ row.building }} {{ row.roomNo }} 室</b>
                <span>{{ row.spaceId }} · {{ row.area }} ㎡</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="承租人" min-width="200">
            <template #default="{ row }">
              <div class="person-cell">
                <div class="avatar">{{ row.empName.slice(0, 1) }}</div>
                <div class="person-meta">
                  <b>{{ row.empName }}</b>
                  <span>{{ row.dept }}</span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="入住 / 退租" width="170">
            <template #default="{ row }">
              <div class="room-line">
                <b>{{ date(row.checkInDate) }}</b>
                <span>{{ row.checkOutDate ? date(row.checkOutDate) : '在租中' }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="租住年限" width="118">
            <template #default="{ row }">
              <span v-if="row.warning" class="status-tag warn">满 {{ row.leaseYears }} 年</span>
              <span v-else>{{ leaseYearsText(row.leaseYears) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="最近账单租金" width="140" align="right">
            <template #default="{ row }">
              <span :class="row.amount ? 'money' : 'muted-sm'">
                {{ row.amount ? money(row.amount) : '待核算' }}
              </span>
              <div v-if="row.payStatus !== null && row.payStatus !== undefined" class="muted-sm">
                {{ row.payStatus === 1 ? '已缴' : '未缴' }}
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="96">
            <template #default="{ row }">
              <span class="status-tag" :class="row.leaseStatus === 1 ? 'rented' : 'free'">
                {{ row.leaseStatusText }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150" align="right" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row.leaseId)">详情</el-button>
              <el-button link type="primary" @click="openContract(row.leaseId)">合同</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="panel-foot table-foot">
        <span>共 {{ filtered.length }} 份租约</span>
        <span class="muted-sm">同一房源同一时刻仅允许一份在租租约</span>
      </div>
    </section>

    <el-drawer v-model="drawerVisible" size="820px" :with-header="false">
      <div v-if="detail" class="detail-wrap">
        <div class="detail-top">
          <div>
            <div class="detail-title">
              <span class="mono">{{ detail.lease.leaseNo }}</span>
              <span class="status-tag" :class="detail.lease.leaseStatus === 1 ? 'rented' : 'free'">
                {{ detail.lease.leaseStatus === 1 ? '在租' : '已退租' }}
              </span>
              <span v-if="detail.warning" class="status-tag warn">满 6 年预警</span>
            </div>
            <div class="detail-sub">
              {{ detail.employee?.empName }} · {{ detail.employee?.dept }} ·
              合同编号 {{ detail.contractNo }}
            </div>
          </div>
          <el-button link class="close-btn" @click="drawerVisible = false">
            <el-icon><Close /></el-icon>
          </el-button>
        </div>

        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="承租人">{{ detail.employee?.empName }}</el-descriptions-item>
          <el-descriptions-item label="工号">{{ detail.lease.empId }}</el-descriptions-item>
          <el-descriptions-item label="人才层次">{{ detail.talentLevelText }}</el-descriptions-item>
          <el-descriptions-item label="房源">
            {{ detail.space?.building }} {{ detail.space?.roomNo }} 室
          </el-descriptions-item>
          <el-descriptions-item label="面积">{{ detail.space?.area }} ㎡</el-descriptions-item>
          <el-descriptions-item label="片区">{{ detail.space?.region }}</el-descriptions-item>
          <el-descriptions-item label="入住日期">{{ date(detail.lease.checkInDate) }}</el-descriptions-item>
          <el-descriptions-item label="退租日期">{{ date(detail.lease.checkOutDate) }}</el-descriptions-item>
          <el-descriptions-item label="租住年限">{{ leaseYearsText(detail.leaseYears) }}</el-descriptions-item>
        </el-descriptions>

        <div class="billing-strip">
          <div class="bill-cell">
            <span>年基准价</span>
            <b>¥ {{ plain(detail.currentBasePrice) }}</b>
          </div>
          <div class="bill-cell">
            <span>适用档位</span>
            <b>第 {{ detail.tier?.tierId }} 档 × {{ detail.tier?.coefficient }}</b>
          </div>
          <div class="bill-cell">
            <span>本年度应收</span>
            <b class="text-danger">¥ {{ plain(detail.currentAmount) }}</b>
          </div>
          <div class="bill-cell">
            <span>折合月租</span>
            <b>¥ {{ plain(detail.currentMonthly) }}</b>
          </div>
        </div>

        <el-tabs v-model="activeTab" class="detail-tabs">
          <el-tab-pane label="电子合同" name="contract">
            <div class="contract-toolbar">
              <span class="muted-sm">依据分配信息与 {{ new Date().getFullYear() }} 年度计费标准自动生成</span>
              <el-button size="small" @click="printContract">
                <el-icon><Printer /></el-icon>打印合同
              </el-button>
            </div>
            <div class="contract-paper">{{ detail.contractText }}</div>
          </el-tab-pane>
          <el-tab-pane label="历史账单" name="bills">
            <el-table :data="detail.bills" size="small" empty-text="暂无账单记录">
              <el-table-column prop="billNo" label="账单编号" width="130">
                <template #default="{ row }"><span class="mono">{{ row.billNo }}</span></template>
              </el-table-column>
              <el-table-column prop="billYear" label="年度" width="80" align="center" />
              <el-table-column prop="leaseYears" label="租住年限" width="96" align="center">
                <template #default="{ row }">{{ row.leaseYears }} 年</template>
              </el-table-column>
              <el-table-column label="年基准价" width="130" align="right">
                <template #default="{ row }">¥ {{ plain(row.basePrice) }}</template>
              </el-table-column>
              <el-table-column label="应收租金" width="136" align="right">
                <template #default="{ row }">
                  <b class="money">¥ {{ plain(row.amount) }}</b>
                </template>
              </el-table-column>
              <el-table-column label="缴费状态" width="96">
                <template #default="{ row }">
                  <span class="status-tag" :class="row.payStatus === 1 ? 'pass' : 'pending'">
                    {{ row.payStatus === 1 ? '已缴' : '未缴' }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column label="缴费时间" min-width="150">
                <template #default="{ row }">{{ dateTime(row.payTime) }}</template>
              </el-table-column>
            </el-table>
            <el-alert
              v-if="detail.warning"
              class="bill-warn"
              type="error"
              :closable="false"
              show-icon
              title="该租户已连续租住满 6 年"
              description="自第 6 年起租金已与市场价平齐，第 7 年起按市场价上浮。建议尽快启动退租流程。"
            />
          </el-tab-pane>
        </el-tabs>

        <div class="drawer-actions">
          <el-button v-if="detail.lease.leaseStatus === 1" type="danger" plain @click="goCheckout">
            办理退租
          </el-button>
          <el-button @click="drawerVisible = false">关闭</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { getLeaseDetail, getLeases } from '@/api/lease'
import { date, dateTime, leaseYearsText, money, moneyShort, plain } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const leases = ref([])
const status = ref(null)
const keyword = ref('')
const drawerVisible = ref(false)
const detail = ref(null)
const activeTab = ref('contract')

const counts = computed(() => ({
  active: leases.value.filter((l) => l.leaseStatus === 1).length,
  warning: leases.value.filter((l) => l.warning).length,
  closed: leases.value.filter((l) => l.leaseStatus === 2).length,
  amount: leases.value
    .filter((l) => l.leaseStatus === 1)
    .reduce((sum, l) => sum + Number(l.amount || 0), 0)
}))

const statusTabs = computed(() => [
  { label: '全部租约', value: null, count: leases.value.length },
  { label: '在租', value: 1, count: counts.value.active },
  { label: '已退租', value: 2, count: counts.value.closed }
])

const filtered = computed(() => {
  const kw = keyword.value.trim()
  return leases.value.filter((item) => {
    if (status.value !== null && item.leaseStatus !== status.value) return false
    if (kw) {
      const text = `${item.leaseNo}${item.empName}${item.dept}${item.building}${item.roomNo}${item.spaceId}`
      if (!text.includes(kw)) return false
    }
    return true
  })
})

async function load() {
  loading.value = true
  try {
    leases.value = await getLeases()
  } finally {
    loading.value = false
  }
}

async function openDetail(id) {
  if (!id) return
  drawerVisible.value = true
  detail.value = null
  activeTab.value = 'contract'
  try {
    detail.value = await getLeaseDetail(id)
  } catch {
    drawerVisible.value = false
  }
}

function openContract(id) {
  openDetail(id)
  activeTab.value = 'contract'
}

function printContract() {
  if (!detail.value) return
  const escaped = String(detail.value.contractText)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
  const win = window.open('', '_blank', 'width=920,height=760')
  if (!win) return
  win.document.write(`<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">
    <title>${detail.value.contractNo}</title>
    <style>
      body { margin: 0; padding: 40px 56px; background: #f5f5f5; font-family: "Songti SC","SimSun",serif; }
      .paper { max-width: 760px; margin: 0 auto; background: #fff; padding: 56px 64px; line-height: 2; font-size: 14px;
        color: #222; white-space: pre-wrap; box-shadow: 0 8px 30px rgba(0,0,0,.08); }
      @media print { body { background:#fff; padding:0; } .paper { box-shadow:none; padding:0; max-width:none; } }
    </style></head><body><div class="paper">${escaped}</div>
    <script>window.onload = function(){ window.print(); }<\/script>
    </body></html>`)
  win.document.close()
}

function goCheckout() {
  drawerVisible.value = false
  router.push({ path: '/lease/checkout', query: { id: detail.value?.lease?.leaseId } })
}

onMounted(async () => {
  if (route.query.keyword) keyword.value = String(route.query.keyword)
  await load()
  if (route.query.id) {
    openDetail(Number(route.query.id))
  }
})
</script>

<style scoped>
.stat-grid.compact {
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.mini-stat {
  background: #fff;
  border: 1px solid rgba(28, 63, 143, 0.07);
  border-radius: 14px;
  padding: 14px 18px;
  display: flex;
  align-items: baseline;
  gap: 6px;
  box-shadow: var(--shadow-card);
}

.mini-stat span {
  font-size: 12.5px;
  color: var(--muted);
}

.mini-stat b {
  margin-left: auto;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.6px;
}

.mini-stat em {
  font-style: normal;
  font-size: 11px;
  color: var(--muted-2);
}

.mini-stat.active b {
  color: var(--brand);
}

.mini-stat.warn b {
  color: var(--danger);
}

.mini-stat.closed b {
  color: var(--muted);
}

.mini-stat.total b {
  color: var(--gold);
}

.filter-pills {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.pill {
  border: 1px solid transparent;
  background: #f5f7fc;
  color: var(--muted);
  font-size: 12.5px;
  padding: 7px 13px;
  border-radius: 9px;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 7px;
  font-family: inherit;
  transition: all 0.18s ease;
}

.pill span {
  font-size: 11px;
  color: #93a0b3;
  background: #fff;
  border-radius: 8px;
  padding: 0 6px;
  line-height: 17px;
}

.pill.active {
  background: var(--brand-soft);
  border-color: #c9d7f5;
  color: var(--brand-deep);
  font-weight: 600;
}

.pill.active span {
  color: var(--brand);
}

.table-foot {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--muted);
}

.detail-wrap {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 2px 4px 20px;
}

.detail-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--line-soft);
}

.detail-title {
  display: flex;
  align-items: center;
  gap: 9px;
  flex-wrap: wrap;
  font-size: 19px;
  font-weight: 700;
}

.detail-sub {
  margin-top: 6px;
  font-size: 12.5px;
  color: var(--muted);
}

.close-btn {
  font-size: 18px;
  color: #9aa8bd;
}

.billing-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1px;
  background: var(--line-soft);
  border: 1px solid var(--line-soft);
  border-radius: 12px;
  overflow: hidden;
}

.bill-cell {
  background: #fbfcff;
  padding: 12px 15px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.bill-cell span {
  font-size: 11px;
  color: var(--muted);
}

.bill-cell b {
  font-size: 15.5px;
  font-weight: 700;
}

.detail-tabs :deep(.el-tabs__header) {
  margin-bottom: 12px;
}

.contract-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.contract-paper {
  background: #fdfcf8;
  border: 1px solid #ece2cc;
  border-radius: 9px;
  padding: 32px 38px;
  font-family: "Songti SC", "SimSun", "STSong", serif;
  font-size: 13px;
  line-height: 2.05;
  color: #2d2a24;
  white-space: pre-wrap;
  max-height: 56vh;
  overflow: auto;
}

.bill-warn {
  margin-top: 14px;
}

.drawer-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--line-soft);
}

@media (max-width: 1200px) {
  .stat-grid.compact {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .billing-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
