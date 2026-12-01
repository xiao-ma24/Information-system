<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">OVERVIEW · {{ stats.year || 2026 }}</div>
        <h1>{{ greeting }}，{{ currentUser.realName || '房管科管理员' }}</h1>
        <p class="page-desc">
          这里是全校周转住房的运营总览。当前共有 {{ stats.spaceTotal || 0 }} 套房源，
          {{ stats.activeLeases || 0 }} 份在租租约，{{ stats.warningCount || 0 }} 户已触发满 6 年预警。
        </p>
      </div>
      <div class="page-actions">
        <el-button @click="$router.push('/lease/allocation')">
          <el-icon><House /></el-icon>住房分配
        </el-button>
        <el-button type="primary" @click="$router.push('/lease/rent')">
          <el-icon><Money /></el-icon>年度租金核算
        </el-button>
      </div>
    </div>

    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-icon tone-blue"><el-icon><OfficeBuilding /></el-icon></div>
        <div class="stat-main">
          <div class="stat-label">房源总量</div>
          <div class="stat-value">{{ stats.spaceTotal || 0 }}<small>套</small></div>
          <div class="stat-foot">
            建筑面积 {{ stats.totalArea || 0 }} ㎡ · 空闲 {{ stats.vacant || 0 }} 套
          </div>
        </div>
      </div>

      <div class="stat-card green">
        <div class="stat-icon tone-green"><el-icon><Tickets /></el-icon></div>
        <div class="stat-main">
          <div class="stat-label">在租租约</div>
          <div class="stat-value">{{ stats.activeLeases || 0 }}<small>份</small></div>
          <div class="stat-foot">
            出租率 <span class="up">{{ stats.occupancyRate || 0 }}%</span> · 维修 {{ stats.maintenance || 0 }} 套
          </div>
        </div>
      </div>

      <div class="stat-card gold">
        <div class="stat-icon tone-gold"><el-icon><Wallet /></el-icon></div>
        <div class="stat-main">
          <div class="stat-label">{{ stats.year }} 年度应收租金</div>
          <div class="stat-value">¥ {{ moneyShort(stats.yearReceivable) }}</div>
          <div class="stat-foot">
            已收 ¥ {{ moneyShort(stats.yearReceived) }} · 收缴率 {{ stats.collectRate || 0 }}%
          </div>
        </div>
      </div>

      <div class="stat-card red">
        <div class="stat-icon tone-red"><el-icon><BellFilled /></el-icon></div>
        <div class="stat-main">
          <div class="stat-label">风险与待办</div>
          <div class="stat-value">{{ (stats.warningCount || 0) + (stats.pendingTalent || 0) }}<small>项</small></div>
          <div class="stat-foot">
            满 6 年预警 {{ stats.warningCount || 0 }} · 待核验人才 {{ stats.pendingTalent || 0 }}
          </div>
        </div>
      </div>
    </div>

    <div class="split-main">
      <section class="panel">
        <div class="panel-head">
          <div>
            <h3 class="panel-title"><span class="bar"></span>房源状态分布</h3>
            <div class="panel-sub">按当前房源台账状态统计</div>
          </div>
          <el-button link type="primary" @click="$router.push('/lease/spaces')">
            房源台账<el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="panel-body">
          <Chart :option="statusOption" height="252px" />
          <div class="status-legend">
            <div class="legend-item" v-for="item in spaceStatus" :key="item.name">
              <span class="legend-dot" :style="{ background: item.color }"></span>
              <span>{{ item.name }}</span>
              <b>{{ item.value }}</b>
              <span class="muted-sm">{{ item.ratio }}%</span>
            </div>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head">
          <div>
            <h3 class="panel-title"><span class="bar"></span>年度租金收入</h3>
            <div class="panel-sub">应收与已收对比（万元）</div>
          </div>
          <div class="collect-chip">
            收缴率 <b>{{ stats.collectRate || 0 }}%</b>
          </div>
        </div>
        <div class="panel-body">
          <Chart :option="incomeOption" height="252px" />
        </div>
      </section>
    </div>

    <div class="split-main">
      <section class="panel">
        <div class="panel-head">
          <div>
            <h3 class="panel-title">
              <span class="bar"></span>满 6 年强制预警
              <el-tag type="danger" effect="light" size="small">{{ stats.warningCount || 0 }}</el-tag>
            </h3>
            <div class="panel-sub">租住年限达到 6 年，租金已按市场价计收，建议启动退租流程</div>
          </div>
          <el-button link type="primary" @click="$router.push('/lease/checkout')">
            退租工作台<el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="panel-body flush">
          <el-table :data="warnings" size="small" :show-header="true" empty-text="暂无满 6 年预警">
            <el-table-column label="承租人" min-width="132">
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
            <el-table-column label="房源" min-width="150">
              <template #default="{ row }">
                <div class="room-line">
                  <b>{{ row.building }}</b>
                  <span>{{ row.roomNo }} 室 · {{ row.leaseNo }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="租住年限" width="112">
              <template #default="{ row }">
                <span class="status-tag warn">满 {{ row.leaseYears }} 年</span>
              </template>
            </el-table-column>
            <el-table-column label="本年度租金" width="130" align="right">
              <template #default="{ row }">
                <span class="money-danger">{{ money(row.amount) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="" width="86" align="right">
              <template #default>
                <el-button link type="primary" @click="$router.push('/lease/checkout')">办理</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <div class="stack">
        <section class="panel">
          <div class="panel-head">
            <div>
              <h3 class="panel-title"><span class="bar"></span>待核验人才</h3>
              <div class="panel-sub">人事处人才资格申报待办</div>
            </div>
            <el-tag type="warning" effect="light" round>{{ stats.pendingTalent || 0 }}</el-tag>
          </div>
          <div class="panel-body tight">
            <div class="todo-list" v-if="pendingTalents.length">
              <div class="todo-item" v-for="item in pendingTalents" :key="item.empId" @click="$router.push('/lease/talent')">
                <div class="avatar gold">{{ item.empName.slice(0, 1) }}</div>
                <div class="todo-main">
                  <b>{{ item.empName }}</b>
                  <span>{{ item.dept }}</span>
                </div>
                <div class="todo-side">
                  <em>{{ item.talentLevelText }}</em>
                  <span>{{ date(item.applyDate) }}</span>
                </div>
                <el-icon class="todo-arrow"><ArrowRight /></el-icon>
              </div>
            </div>
            <el-empty v-else description="暂无待核验申报" :image-size="64" />
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <div>
              <h3 class="panel-title"><span class="bar"></span>轮候队列</h3>
              <div class="panel-sub">等待房源匹配的教师</div>
            </div>
            <el-tag effect="plain" round>{{ waitlist.length }}</el-tag>
          </div>
          <div class="panel-body tight">
            <div class="wait-list" v-if="waitlist.length">
              <div class="wait-item" v-for="item in waitlist" :key="item.waitId">
                <span class="wait-dot"></span>
                <b>{{ item.empName }}</b>
                <span class="muted-sm">{{ item.dept }}</span>
                <span class="wait-date">{{ date(item.applyDate) }}</span>
              </div>
            </div>
            <div v-else class="muted-sm" style="padding: 12px 4px">暂无轮候教师</div>
          </div>
        </section>
      </div>
    </div>

    <section class="panel">
      <div class="panel-head">
        <div>
          <h3 class="panel-title"><span class="bar"></span>楼座运营情况</h3>
          <div class="panel-sub">按楼座统计出租与空置，快速定位可分配房源</div>
        </div>
        <el-button link type="primary" @click="$router.push('/lease/spaces')">
          查看全部<el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
      <div class="panel-body">
        <div class="building-grid">
          <div class="building-item" v-for="b in buildings" :key="b.building">
            <div class="building-top">
              <b>{{ b.building }}</b>
              <span>{{ b.rented }}/{{ b.total }} 套在租</span>
            </div>
            <el-progress
              :percentage="Number(b.occupancyRate) || 0"
              :stroke-width="8"
              :show-text="false"
              :color="progressColor"
            />
            <div class="building-foot">
              <span>空闲 {{ b.vacant }}</span>
              <span>维修 {{ b.maintenance }}</span>
              <em>{{ b.occupancyRate }}%</em>
            </div>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { getOverview } from '@/api/lease'
import Chart from '@/components/Chart.vue'
import { date, money, moneyShort } from '@/utils/format'

const loading = ref(false)
const overview = ref({ stats: {}, warnings: [], pendingTalents: [], waitlist: [], buildings: [], spaceStatus: [] })

const currentUser = computed(() => {
  // 本组系统统一不做登录，工作台直接显示固定身份
  return { realName: '房管科管理员', roleName: '周转住房管理' }
})

const stats = computed(() => overview.value.stats || {})
const warnings = computed(() => (overview.value.warnings || []).slice(0, 5))
const pendingTalents = computed(() => (overview.value.pendingTalents || []).slice(0, 3))
const waitlist = computed(() => overview.value.waitlist || [])
const buildings = computed(() => overview.value.buildings || [])

const spaceStatus = computed(() => {
  const colors = { 空闲: '#1f9d6b', 已租: '#2f5fd0', 维修: '#d0a03a' }
  const list = overview.value.spaceStatus || []
  const total = list.reduce((sum, item) => sum + Number(item.value || 0), 0) || 1
  return list.map((item) => ({
    ...item,
    ratio: ((Number(item.value || 0) / total) * 100).toFixed(1),
    color: colors[item.name] || '#94a3b8'
  }))
})

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const progressColor = (percentage) => {
  if (percentage >= 80) return '#2f5fd0'
  if (percentage >= 50) return '#5b86e0'
  return '#c9a227'
}

const statusOption = computed(() => ({
  tooltip: { trigger: 'item', formatter: '{b}：{c} 套（{d}%）' },
  legend: {
    bottom: 0,
    icon: 'circle',
    itemWidth: 8,
    itemHeight: 8,
    itemGap: 18,
    textStyle: { color: '#6b7a90', fontSize: 12 }
  },
  series: [
    {
      type: 'pie',
      radius: ['56%', '76%'],
      center: ['50%', '44%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 3, borderRadius: 4 },
      label: { show: false },
      emphasis: { scale: true, scaleSize: 4 },
      data: spaceStatus.value.map((item) => ({
        value: item.value,
        name: item.name,
        itemStyle: { color: item.color }
      }))
    }
  ],
  graphic: [
    {
      type: 'text',
      left: 'center',
      top: '36%',
      style: {
        text: String(stats.value.spaceTotal || 0),
        fontSize: 30,
        fontWeight: 700,
        fill: '#18263f',
        textAlign: 'center'
      }
    },
    {
      type: 'text',
      left: 'center',
      top: '50%',
      style: {
        text: '房源总数',
        fontSize: 11,
        fill: '#8a97aa',
        textAlign: 'center'
      }
    }
  ]
}))

const incomeOption = computed(() => {
  const data = overview.value.yearlyIncome || []
  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      valueFormatter: (value) => `¥ ${Number(value).toLocaleString('zh-CN')}`
    },
    legend: {
      top: 0,
      right: 0,
      icon: 'roundRect',
      itemWidth: 9,
      itemHeight: 9,
      textStyle: { color: '#6b7a90', fontSize: 12 }
    },
    grid: { left: 6, right: 10, top: 38, bottom: 4, containLabel: true },
    xAxis: {
      type: 'category',
      data: data.map((item) => `${item.year} 年`),
      axisLine: { lineStyle: { color: '#dde5f1' } },
      axisTick: { show: false },
      axisLabel: { color: '#6b7a90', fontSize: 12 }
    },
    yAxis: {
      type: 'value',
      axisLabel: {
        color: '#93a0b3',
        fontSize: 11,
        formatter: (value) => `${(value / 10000).toFixed(0)} 万`
      },
      splitLine: { lineStyle: { color: '#eef2f8', type: 'dashed' } }
    },
    series: [
      {
        name: '应收租金',
        type: 'bar',
        barWidth: 22,
        itemStyle: { color: '#c9d7f5', borderRadius: [5, 5, 0, 0] },
        data: data.map((item) => item.expected)
      },
      {
        name: '已收租金',
        type: 'bar',
        barWidth: 22,
        itemStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: '#4f7ee8' },
              { offset: 1, color: '#2f5fd0' }
            ]
          },
          borderRadius: [5, 5, 0, 0]
        },
        data: data.map((item) => item.paid)
      }
    ]
  }
})

onMounted(async () => {
  loading.value = true
  try {
    overview.value = await getOverview()
    sessionStorage.setItem('housing_pending_talent', overview.value.stats?.pendingTalent || 0)
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.status-legend {
  display: flex;
  justify-content: center;
  gap: 22px;
  flex-wrap: wrap;
  margin-top: 2px;
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--muted);
}

.legend-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.legend-item b {
  color: var(--ink);
  font-weight: 650;
}

.collect-chip {
  font-size: 12px;
  color: var(--muted);
  background: #f5f8ff;
  border: 1px solid #e3ebfa;
  border-radius: 20px;
  padding: 4px 11px;
  white-space: nowrap;
}

.collect-chip b {
  color: var(--brand);
  font-size: 13px;
}

.stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.todo-list {
  display: flex;
  flex-direction: column;
}

.todo-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 10px 8px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.2s;
}

.todo-item:hover {
  background: #f7f9ff;
}

.todo-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
  line-height: 1.35;
}

.todo-main b {
  font-size: 13px;
  font-weight: 600;
}

.todo-main span {
  font-size: 11.5px;
  color: var(--muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.todo-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  line-height: 1.4;
}

.todo-side em {
  font-style: normal;
  font-size: 11px;
  color: #a8730f;
  background: #fdf3de;
  border-radius: 5px;
  padding: 1px 6px;
}

.todo-side span {
  font-size: 10.5px;
  color: var(--muted-2);
  margin-top: 3px;
}

.todo-arrow {
  color: #b3bfd1;
  font-size: 12px;
}

.wait-list {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.wait-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 8px;
  font-size: 12.5px;
  border-radius: 8px;
}

.wait-item b {
  font-weight: 600;
}

.wait-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #c9a227;
  flex: none;
}

.wait-date {
  margin-left: auto;
  font-size: 10.5px;
  color: var(--muted-2);
}

.building-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px 26px;
}

.building-item {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.building-top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.building-top b {
  font-size: 13px;
  font-weight: 600;
}

.building-top span {
  font-size: 11px;
  color: var(--muted);
}

.building-foot {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 11px;
  color: var(--muted-2);
}

.building-foot em {
  margin-left: auto;
  font-style: normal;
  color: var(--brand);
  font-weight: 600;
}

@media (max-width: 1100px) {
  .building-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .building-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
