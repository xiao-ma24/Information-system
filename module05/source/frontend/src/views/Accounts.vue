<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>预算账号台账</h1>
        <p class="page-sub">按单位与项目查询预算账号的额度、已用与结存；冻结账号不得制单，余额不足时制单页直接拦截。</p>
      </div>
      <div class="head-actions">
        <el-input v-model="kw" placeholder="账号 / 单位" clearable style="width: 200px" />
        <el-button @click="exportCsv">导出台账</el-button>
      </div>
    </header>

    <div class="card-grid card-grid-3">
      <div class="stat-card">
        <div class="stat-label">账号数</div>
        <div class="stat-value">{{ rows.length }}</div>
        <div class="stat-hint">含冻结 {{ frozen.length }} 个</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">额度合计</div>
        <div class="stat-value">{{ money(sum.quota) }}</div>
        <div class="stat-hint">年度预算下达数</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">结存合计</div>
        <div class="stat-value">{{ money(sum.balance) }}</div>
        <div class="stat-hint">可用余额</div>
      </div>
    </div>

    <div class="panel">
      <el-table v-loading="loading" :data="shown" stripe empty-text="没有匹配的账号">
        <el-table-column prop="code" label="预算账号" width="160" class-name="account-code" />
        <el-table-column v-if="!isNarrow" prop="unit" label="使用单位" width="130" />
        <el-table-column v-if="!isNarrow" prop="project" label="项目码" width="80" />
        <el-table-column label="额度" width="110" align="right">
          <template #default="{ row }">{{ money(row.quota) }}</template>
        </el-table-column>
        <el-table-column label="已用" width="110" align="right">
          <template #default="{ row }">{{ money(row.used) }}</template>
        </el-table-column>
        <el-table-column label="结存" width="110" align="right">
          <template #default="{ row }"><b>{{ money(row.balance) }}</b></template>
        </el-table-column>
        <el-table-column label="执行率" width="112">
          <template #default="{ row }">
            <div class="rate-cell" :class="{ over: pct(row) >= 100 }">
              <el-progress :percentage="pct(row)" :stroke-width="8" :show-text="false"
                           :color="pct(row) >= 100 ? '#f56c6c' : '#67c23a'" />
              <span>{{ pct(row) }}%</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === '正常' ? 'success' : 'info'" size="small" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="date" label="建账日期" width="100" />
      </el-table>
      <div class="table-foot">
        合计：额度 {{ money(sum.quota) }}　已用 {{ money(sum.used) }}　结存 {{ money(sum.balance) }}
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ledgerApi } from '../api'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()

const loading = ref(false)
const rows = ref([])
const kw = ref('')

const money = (n) => '¥' + Number(n || 0).toFixed(2)
const pct = (r) => Math.min(100, Math.round((Number(r.used) / Number(r.quota || 1)) * 100))
const frozen = computed(() => rows.value.filter((r) => r.status === '冻结'))
const shown = computed(() => {
  const k = kw.value.trim()
  if (!k) return rows.value
  return rows.value.filter((r) => r.code.includes(k) || r.unit.includes(k))
})
const sum = computed(() =>
  rows.value.reduce(
    (a, r) => ({ quota: a.quota + Number(r.quota), used: a.used + Number(r.used), balance: a.balance + Number(r.balance) }),
    { quota: 0, used: 0, balance: 0 }
  )
)

async function load() {
  loading.value = true
  try {
    rows.value = await ledgerApi.accounts()
  } catch (e) {
    ElMessage.error(e.message || '台账加载失败')
  } finally {
    loading.value = false
  }
}

function exportCsv() {
  const head = ['预算账号', '使用单位', '项目码', '额度', '已用', '结存', '状态', '建账日期']
  const lines = rows.value.map((r) => [r.code, r.unit, r.project, r.quota, r.used, r.balance, r.status, r.date].join(','))
  const csv = '\uFEFF' + [head.join(','), ...lines].join('\r\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = '预算账号台账.csv'
  a.click()
  URL.revokeObjectURL(a.href)
  ElMessage.success('已导出台账 CSV')
}

onMounted(load)
</script>

<style scoped>
:deep(.account-code) {
  white-space: nowrap;
}

.rate-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #606266;
}

.rate-cell .el-progress {
  flex: 1;
  min-width: 0;
}

.rate-cell.over {
  color: #f56c6c;
}
</style>
