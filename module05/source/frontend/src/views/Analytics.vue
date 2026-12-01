<template>
  <div class="page analytics-page">
    <div class="page-head">
      <div>
        <h1>预算动态</h1>
        <p class="page-sub">
          按月份查看预算额度执行情况；审核通过后当月支出会立即入账，页面每 10 秒自动刷新。
        </p>
      </div>
      <div class="head-actions">
        <el-select v-model="year" size="small" style="width: 110px" @change="load">
          <el-option v-for="y in years" :key="y" :label="`${y} 年`" :value="y" />
        </el-select>
        <el-switch v-model="autoRefresh" size="small" active-text="实时" />
        <el-button size="small" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="live-line">
      <span class="live-dot" :class="{ pulsing: autoRefresh }" />
      <span>{{ autoRefresh ? '实时刷新中' : '自动刷新已暂停' }}</span>
      <span class="muted">数据更新时间 {{ data?.updatedAt || '—' }}</span>
    </div>

    <div class="card-grid analytics-cards">
      <div class="stat-card">
        <div class="stat-label">年度预算额度</div>
        <div class="stat-value">{{ money(data?.totalQuota) }}</div>
        <div class="stat-hint">已下达预算账号合计</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">本年已用</div>
        <div class="stat-value">{{ money(data?.yearUsed) }}</div>
        <div class="stat-hint">执行率 {{ data?.executionRate ?? 0 }}%</div>
      </div>
      <div class="stat-card highlight">
        <div class="stat-label">{{ data?.isCurrentYear ? '本月支出' : '当年 12 月支出' }}</div>
        <div class="stat-value">{{ money(data?.currentMonthUsed) }}</div>
        <div class="stat-hint">
          较上月
          <span :class="Number(data?.momRate) >= 0 ? 'up' : 'down'">
            {{ Number(data?.momRate) >= 0 ? '+' : '' }}{{ data?.momRate ?? 0 }}%
          </span>
          · {{ data?.currentMonthDocCount ?? 0 }} 笔
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-label">预算账号</div>
        <div class="stat-value">{{ data?.accounts?.length ?? 0 }}</div>
        <div class="stat-hint">按账号看月度执行明细</div>
      </div>
    </div>

    <div class="panel chart-panel">
      <div class="panel-head">
        <div>
          <h2>月度额度花费</h2>
          <div class="panel-hint">柱形为当月支出（左轴），折线为累计执行（右轴，万元）；点击柱子查看该月明细</div>
        </div>
        <div class="chart-focus" v-if="focusMonth">
          <span class="focus-month">{{ focusMonth.label }}</span>
          <strong>{{ money(focusMonth.used) }}</strong>
          <span class="muted">{{ focusMonth.docCount }} 笔</span>
        </div>
      </div>

      <div v-if="data" class="chart-wrap">
        <svg class="budget-chart" viewBox="0 0 1200 350" preserveAspectRatio="xMidYMid meet">
          <defs>
            <linearGradient id="barCurrent" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#1f6fb2" stop-opacity="0.95" />
              <stop offset="100%" stop-color="#8dc2ec" stop-opacity="0.9" />
            </linearGradient>
            <linearGradient id="barNormal" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#6f9fc8" stop-opacity="0.82" />
              <stop offset="100%" stop-color="#c9dced" stop-opacity="0.8" />
            </linearGradient>
            <linearGradient id="barFuture" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#dbe5ef" stop-opacity="0.8" />
              <stop offset="100%" stop-color="#f1f5f9" stop-opacity="0.6" />
            </linearGradient>
          </defs>

          <line v-for="g in gridLines" :key="g.y" x1="64" :y1="g.y" x2="1168" :y2="g.y"
                stroke="#e9eef5" stroke-width="1" />
          <text v-for="g in gridLines" :key="`t-${g.y}`" x="54" :y="g.y + 4" text-anchor="end"
                fill="#94a3b8" font-size="12">{{ g.label }}</text>
          <text v-for="(g, i) in gridLines" :key="`r-${g.y}`" x="1188" :y="g.y + 4" text-anchor="end"
                fill="#d3a24a" font-size="11">{{ cumulativeTick(i) }}</text>

          <g v-for="(m, i) in bars" :key="m.month">
            <rect :x="m.x" :y="m.y" :width="m.width" :height="m.height"
                  :fill="m.isCurrent ? 'url(#barCurrent)' : (m.isFuture ? 'url(#barFuture)' : 'url(#barNormal)')"
                  rx="5" class="chart-bar" @mouseenter="hoverIndex = i" @mouseleave="hoverIndex = null"
                  @click="selectedIndex = i" />
            <text :x="m.cx" y="326" text-anchor="middle" fill="#64748b" font-size="13">{{ m.label }}</text>
            <text v-if="m.used > 0" :x="m.cx" :y="m.y - 8" text-anchor="middle" fill="#64748b" font-size="11">
              {{ shortMoney(m.used) }}
            </text>
          </g>

          <polyline :points="trendPoints" fill="none" stroke="#e0a23b" stroke-width="3"
                    stroke-linecap="round" stroke-linejoin="round" />
          <circle v-for="(point, i) in trendDots" :key="`d-${i}`" :cx="point.x" :cy="point.y" r="4"
                  fill="#fff" stroke="#e0a23b" stroke-width="2" />
          <text x="64" y="18" fill="#94a3b8" font-size="12">单位：元</text>
          <text x="1188" y="18" text-anchor="end" fill="#d3a24a" font-size="11">累计/万元</text>
        </svg>
        <div class="chart-axis-caption">
          <span>1 月</span><span>12 月</span>
        </div>
      </div>
      <el-skeleton v-else :rows="7" animated />
    </div>

    <div class="panel">
      <div class="panel-head">
        <div>
          <h2>账号执行明细</h2>
          <div class="panel-hint">点击账号可在右侧查看月度分布，红色表示执行率超过 80%</div>
        </div>
        <span class="muted">共 {{ data?.accounts?.length ?? 0 }} 个账号</span>
      </div>
      <el-table v-if="data" :data="data.accounts" stripe size="small" class="account-table"
                @row-click="selectAccount">
        <el-table-column prop="code" label="预算账号" min-width="190">
          <template #default="{ row }">
            <span class="mono">{{ row.code }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="unit" label="使用单位" min-width="130" />
        <el-table-column prop="project" label="项目" width="80" />
        <el-table-column label="年度额度" width="120" align="right">
          <template #default="{ row }">{{ money(row.quota) }}</template>
        </el-table-column>
        <el-table-column label="本年已用" width="120" align="right">
          <template #default="{ row }">{{ money(row.yearUsed) }}</template>
        </el-table-column>
        <el-table-column label="结存" width="120" align="right">
          <template #default="{ row }">{{ money(row.balance) }}</template>
        </el-table-column>
        <el-table-column label="执行率" width="170">
          <template #default="{ row }">
            <el-progress :percentage="Math.min(100, Number(row.rate))" :stroke-width="8"
                         :color="Number(row.rate) > 80 ? '#d97706' : '#1f6fb2'" />
          </template>
        </el-table-column>
        <el-table-column label="月度分布" min-width="180">
          <template #default="{ row }">
            <div class="spark-bars">
              <span v-for="(p, i) in row.months" :key="i" class="spark-bar"
                    :class="{ active: p.month === selectedMonth }"
                    :style="{ height: sparkHeight(p.used, row) }" :title="`${p.month}月 ${money(p.used)}`" />
            </div>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else description="暂无预算执行数据" />
    </div>

    <div class="panel tip-panel">
      <div class="tip-icon">i</div>
      <div>
        <strong>口径说明</strong>
        <p>月度支出取审核通过并占用预算账号的金额；2026 年数据按账号当前已用金额拆分，2025 年为历史对比演示数据。正式接入后可按财务凭证日期实时汇总。</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { analyticsApi } from '../api'

const data = ref(null)
const loading = ref(false)
const year = ref(2026)
const years = ref([2025, 2026])
const autoRefresh = ref(true)
const hoverIndex = ref(null)
const selectedIndex = ref(null)
const timer = ref(null)

const months = computed(() => data.value?.months || [])
const maxUsed = computed(() => {
  const max = Math.max(...months.value.map((m) => Number(m.used || 0)), 1)
  return max <= 0 ? 1 : max
})
const plot = { left: 64, top: 34, width: 1104, height: 270 }
const step = plot.width / 12

const bars = computed(() => months.value.map((m, i) => {
  const used = Number(m.used || 0)
  const height = Math.max(1, (used / maxUsed.value) * plot.height)
  return {
    ...m,
    used,
    x: plot.left + i * step + step * 0.2,
    width: step * 0.6,
    y: plot.top + plot.height - height,
    height,
    cx: plot.left + i * step + step * 0.5,
    label: `${m.month}月`,
    isCurrent: Boolean(m.isCurrent),
    isFuture: Boolean(m.isFuture)
  }
}))

const gridLines = computed(() => [0, 1, 2, 3, 4].map((i) => {
  const value = maxUsed.value * (1 - i / 4)
  return { y: plot.top + (plot.height / 4) * i, label: shortMoney(value) }
}))

const trendSeries = computed(() => {
  let running = 0
  return months.value.map((m) => {
    if (!m.isFuture) running += Number(m.used || 0)
    return running
  })
})
const cumulativeMax = computed(() => Math.max(...trendSeries.value, Number(data.value?.yearUsed || 0), 1))

const trendPoints = computed(() => bars.value.map((m, i) => {
  const total = trendSeries.value[i] || 0
  return `${m.cx},${plot.top + plot.height - (total / cumulativeMax.value) * plot.height}`
}).join(' '))

const trendDots = computed(() => bars.value.map((m, i) => ({
  x: m.cx,
  y: plot.top + plot.height - ((trendSeries.value[i] || 0) / cumulativeMax.value) * plot.height
})))

function cumulativeTick(index) {
  const value = cumulativeMax.value * (1 - index / 4)
  if (value >= 10000) return (value / 10000).toFixed(1)
  return String(Math.round(value))
}

const selectedMonth = computed(() => {
  if (selectedIndex.value !== null) return selectedIndex.value + 1
  return data.value?.currentMonth || 1
})
const focusMonth = computed(() => {
  const index = hoverIndex.value !== null ? hoverIndex.value : selectedMonth.value - 1
  return months.value[index] || null
})

function money(value) {
  const num = Number(value || 0)
  return `¥${num.toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: 2 })}`
}

function shortMoney(value) {
  const num = Number(value || 0)
  if (num >= 10000) return `${(num / 10000).toFixed(1)}万`
  return `${Math.round(num)}`
}

function sparkHeight(value, account) {
  const max = Math.max(...(account.months || []).map((m) => Number(m.used || 0)), 1)
  return `${Math.max(2, (Number(value || 0) / max) * 28)}px`
}

async function load() {
  loading.value = true
  try {
    const result = await analyticsApi.budget(year.value)
    data.value = result
    years.value = result.years || years.value
    if (years.value.includes(Number(year.value))) {
      year.value = Number(year.value)
    }
    selectedIndex.value = null
  } catch (e) {
    // http 层已经提示错误
  } finally {
    loading.value = false
  }
}

function selectAccount(row) {
  // 以该账号当年已用最高的月份作为选中月，右侧明细更直观
  const maxMonth = (row.months || []).reduce((best, cur) =>
    Number(cur.used || 0) > Number(best.used || 0) ? cur : best, { used: -1 })
  selectedIndex.value = Math.max(0, Number(maxMonth.month || 1) - 1)
}

function startTimer() {
  stopTimer()
  timer.value = setInterval(() => {
    if (autoRefresh.value && !document.hidden) load()
  }, 10000)
}

function stopTimer() {
  if (timer.value) clearInterval(timer.value)
  timer.value = null
}

watch(autoRefresh, (on) => {
  if (on) {
    load()
    startTimer()
  } else {
    stopTimer()
  }
})

onMounted(() => {
  load()
  startTimer()
})

onBeforeUnmount(stopTimer)
</script>

<style scoped>
.analytics-page { max-width: 1400px; }
.live-line {
  display: flex; align-items: center; gap: 8px;
  color: #64748b; font-size: 12px; margin: -8px 0 14px;
}
.live-dot { width: 8px; height: 8px; border-radius: 50%; background: #16a34a; display: inline-block; }
.live-dot.pulsing { animation: pulse 1.6s infinite; }
@keyframes pulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(22, 163, 74, 0.3); }
  50% { box-shadow: 0 0 0 7px rgba(22, 163, 74, 0); }
}
.analytics-cards .stat-value { font-size: 24px; }
.analytics-cards .highlight { background: linear-gradient(145deg, #f7fbff, #eef6fe); border-color: #cfe3f5; }
.up { color: #dc2626; }
.down { color: #16a34a; }
.chart-panel { padding-bottom: 8px; }
.chart-focus {
  display: flex; align-items: baseline; gap: 10px;
  background: #f8fafc; border: 1px solid var(--line); border-radius: 6px;
  padding: 7px 12px; font-size: 12px; color: var(--muted);
}
.chart-focus strong { color: var(--navy); font-size: 18px; }
.focus-month { color: var(--blue); font-weight: 600; }
.chart-wrap { width: 100%; overflow: hidden; }
.budget-chart { width: 100%; height: 390px; display: block; }
.chart-bar { cursor: pointer; transition: opacity 0.2s, filter 0.2s; }
.chart-bar:hover { filter: brightness(1.08); opacity: 0.95; }
.chart-axis-caption {
  display: flex; justify-content: space-between; padding: 0 6% 0 6%;
  color: #94a3b8; font-size: 11px; margin-top: -16px;
}
.spark-bars {
  display: flex; align-items: flex-end; gap: 3px; height: 34px;
  padding: 3px 0; border-bottom: 1px solid #edf2f7;
}
.spark-bar { width: 7px; background: #b9d5ee; border-radius: 2px 2px 0 0; transition: height .5s, background .2s; }
.spark-bar.active { background: #1f6fb2; }
.account-table { width: 100%; }
.mono { font-family: Consolas, monospace; font-size: 12px; }
.tip-panel { display: flex; gap: 12px; background: #fbfcfe; }
.tip-icon {
  width: 22px; height: 22px; border-radius: 50%; background: #e8f1fa; color: var(--blue);
  display: flex; align-items: center; justify-content: center; font-weight: 700; flex-shrink: 0;
}
.tip-panel p { margin: 6px 0 0; color: var(--muted); font-size: 12px; line-height: 1.7; }
@media (max-width: 760px) {
  .budget-chart { height: 280px; }
  .analytics-cards { grid-template-columns: 1fr 1fr; }
  .head-actions { flex-wrap: wrap; justify-content: flex-end; }
}
</style>
