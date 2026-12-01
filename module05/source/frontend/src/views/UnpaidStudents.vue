<template>
  <div class="page unpaid-page">
    <div class="page-head">
      <div>
        <h1>未缴费名单</h1>
        <p class="page-sub">按学生汇总学费、住宿费、考试费等未缴账单；红色标识已过缴费截止日，可直接查看逐笔明细。</p>
      </div>
      <div class="head-actions">
        <el-input v-model="keyword" size="small" clearable placeholder="学号 / 姓名 / 学院"
                  style="width: 210px" @keyup.enter="load" />
        <el-button size="small" :loading="loading" @click="load">查询</el-button>
        <el-button size="small" type="primary" plain @click="exportCsv">导出名单</el-button>
      </div>
    </div>

    <div class="card-grid unpaid-cards">
      <div class="stat-card">
        <div class="stat-label">未缴学生</div>
        <div class="stat-value">{{ rows.length }}<span class="unit">人</span></div>
        <div class="stat-hint">存在待缴账单的学生</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">未缴金额</div>
        <div class="stat-value">{{ money(summary.total) }}</div>
        <div class="stat-hint">共 {{ summary.billCount }} 笔待缴账单</div>
      </div>
      <div class="stat-card danger">
        <div class="stat-label">逾期学生</div>
        <div class="stat-value">{{ summary.overdueStudents }}<span class="unit">人</span></div>
        <div class="stat-hint">含已过缴费截止日账单</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">逾期金额</div>
        <div class="stat-value">{{ money(summary.overdueAmount) }}</div>
        <div class="stat-hint">最长逾期 {{ summary.maxDays }} 天</div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <div>
          <h2>学生汇总</h2>
          <div class="panel-hint">点击行查看账单；逾期按“待缴且到期日早于今天”计算</div>
        </div>
        <div class="filter-inline">
          <el-switch v-model="overdueOnly" size="small" active-text="只看逾期" @change="load" />
          <span class="muted">共 {{ rows.length }} 人</span>
        </div>
      </div>

      <el-table v-loading="loading" :data="rows" stripe size="small" @row-click="openDetail">
        <el-table-column prop="studentNo" label="学号" width="120">
          <template #default="{ row }"><span class="mono">{{ row.studentNo }}</span></template>
        </el-table-column>
        <el-table-column prop="studentName" label="姓名" width="90" />
        <el-table-column prop="dept" label="学院" min-width="130" />
        <el-table-column label="未缴笔数" width="90" align="center">
          <template #default="{ row }"><span class="count-pill">{{ row.unpaidCount }}</span></template>
        </el-table-column>
        <el-table-column label="欠费金额" width="120" align="right">
          <template #default="{ row }"><strong class="money">{{ money(row.totalUnpaid) }}</strong></template>
        </el-table-column>
        <el-table-column label="逾期" width="115" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.overdueCount > 0" type="danger" effect="plain" size="small">
              {{ row.overdueCount }} 笔 / {{ row.maxOverdueDays }} 天
            </el-tag>
            <span v-else class="muted">未逾期</span>
          </template>
        </el-table-column>
        <el-table-column label="最早到期" width="110">
          <template #default="{ row }">{{ row.oldestDue || '—' }}</template>
        </el-table-column>
        <el-table-column label="最近缴费" width="135">
          <template #default="{ row }">
            <span :class="{ muted: !row.lastPaidAt }">{{ row.lastPaidAt || '暂无记录' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click.stop="openDetail(row)">明细</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && rows.length === 0" description="没有符合条件的未缴学生" />
    </div>

    <div class="panel note-panel">
      <strong>收费提示</strong>
      <p>未缴名单只统计状态为“待缴”的账单，已缴金额不会重复计入；学生缴清后名单实时移除。若需向学籍系统推送，可使用名单中的学号与应缴金额字段。</p>
    </div>

    <el-drawer v-model="drawer" title="未缴账单明细" size="640px">
      <div v-if="current" class="detail-wrap">
        <div class="detail-head">
          <div>
            <div class="detail-id">{{ current.studentName }}</div>
            <div class="detail-sub" style="margin: 6px 0 0">
              {{ current.studentNo }} · {{ current.dept }}
            </div>
          </div>
          <div class="drawer-total">
            <span>欠费合计</span>
            <strong>{{ money(current.totalUnpaid) }}</strong>
          </div>
        </div>

        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="未缴笔数">{{ current.unpaidCount }}</el-descriptions-item>
          <el-descriptions-item label="逾期笔数">{{ current.overdueCount }}</el-descriptions-item>
          <el-descriptions-item label="逾期金额">{{ money(current.overdueAmount) }}</el-descriptions-item>
          <el-descriptions-item label="最长逾期">{{ current.maxOverdueDays }} 天</el-descriptions-item>
          <el-descriptions-item label="最早到期">{{ current.oldestDue || '—' }}</el-descriptions-item>
          <el-descriptions-item label="最近缴费">{{ current.lastPaidAt || '暂无记录' }}</el-descriptions-item>
        </el-descriptions>

        <div class="detail-sub">待缴账单</div>
        <el-table :data="current.bills" size="small" border>
          <el-table-column prop="item" label="收费项目" min-width="150" />
          <el-table-column prop="period" label="所属期间" width="100" />
          <el-table-column label="金额" width="100" align="right">
            <template #default="{ row }">{{ money(row.amount) }}</template>
          </el-table-column>
          <el-table-column prop="due" label="截止日" width="105" />
          <el-table-column label="逾期" width="80" align="center">
            <template #default="{ row }">
              <el-tag v-if="daysOverdue(row.due) > 0" type="danger" size="small" effect="plain">
                {{ daysOverdue(row.due) }}天
              </el-tag>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
        </el-table>

        <div class="drawer-actions">
          <el-button type="primary" plain @click="copyStudentNo">复制学号</el-button>
          <el-button @click="drawer = false">关闭</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { unpaidApi } from '../api'

const rows = ref([])
const loading = ref(false)
const keyword = ref('')
const overdueOnly = ref(false)
const drawer = ref(false)
const current = ref(null)

const summary = computed(() => {
  const total = rows.value.reduce((sum, row) => sum + Number(row.totalUnpaid || 0), 0)
  const billCount = rows.value.reduce((sum, row) => sum + Number(row.unpaidCount || 0), 0)
  const overdueStudents = rows.value.filter((row) => Number(row.overdueCount) > 0).length
  const overdueAmount = rows.value.reduce((sum, row) => sum + Number(row.overdueAmount || 0), 0)
  const maxDays = rows.value.reduce((max, row) => Math.max(max, Number(row.maxOverdueDays || 0)), 0)
  return { total, billCount, overdueStudents, overdueAmount, maxDays }
})

function money(value) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

function daysOverdue(due) {
  if (!due) return 0
  const date = new Date(`${String(due).slice(0, 10)}T00:00:00`)
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return Math.max(0, Math.floor((today - date) / 86400000))
}

async function load() {
  loading.value = true
  try {
    rows.value = await unpaidApi.list({ keyword: keyword.value || undefined, overdueOnly: overdueOnly.value })
  } catch (e) {
    // http 层已统一提示
  } finally {
    loading.value = false
  }
}

function openDetail(row) {
  current.value = row
  drawer.value = true
}

async function copyStudentNo() {
  if (!current.value) return
  try {
    await navigator.clipboard.writeText(current.value.studentNo)
    ElMessage.success('学号已复制')
  } catch (e) {
    ElMessage.warning(`学号：${current.value.studentNo}`)
  }
}

function exportCsv() {
  if (!rows.value.length) {
    ElMessage.warning('暂无数据可导出')
    return
  }
  const header = ['学号', '姓名', '学院', '未缴笔数', '欠费金额', '逾期笔数', '逾期金额', '最早到期', '最长逾期天数', '最近缴费']
  const lines = rows.value.map((row) => [
    row.studentNo, row.studentName, row.dept, row.unpaidCount, row.totalUnpaid,
    row.overdueCount, row.overdueAmount, row.oldestDue || '', row.maxOverdueDays, row.lastPaidAt || ''
  ])
  const escape = (v) => `"${String(v ?? '').replace(/"/g, '""')}"`
  const csv = '\ufeff' + [header, ...lines].map((line) => line.map(escape).join(',')).join('\r\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = `未缴费名单_${new Date().toISOString().slice(0, 10)}.csv`
  link.click()
  URL.revokeObjectURL(link.href)
}

onMounted(load)
</script>

<style scoped>
.unpaid-page { max-width: 1400px; }
.unpaid-cards .stat-value { font-size: 24px; }
.unpaid-cards .danger { background: #fff8f8; border-color: #f3d6d6; }
.unit { font-size: 12px; color: var(--muted); margin-left: 3px; font-weight: 400; }
.filter-inline { display: flex; align-items: center; gap: 12px; }
.count-pill {
  display: inline-flex; min-width: 26px; justify-content: center;
  padding: 1px 8px; border-radius: 10px; background: #f1f5f9; color: #475569; font-size: 12px;
}
.money { color: #b45309; font-variant-numeric: tabular-nums; }
.mono { font-family: Consolas, monospace; font-size: 12px; }
.drawer-total { text-align: right; }
.drawer-total span { display: block; font-size: 12px; color: var(--muted); }
.drawer-total strong { display: block; color: #b45309; font-size: 26px; margin-top: 2px; }
.drawer-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 20px; }
.note-panel p { margin: 6px 0 0; color: var(--muted); font-size: 12px; line-height: 1.7; }
@media (max-width: 760px) {
  .head-actions { flex-wrap: wrap; justify-content: flex-end; }
}
</style>
