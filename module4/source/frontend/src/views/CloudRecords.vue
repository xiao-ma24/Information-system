<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { RefreshCcw } from 'lucide-vue-next'
import { displayTime, request, session } from '../api'
import Pager from '../components/Pager.vue'

const labels = {
  org_id: '机构编号', org_name: '机构名称', parent_id: '上级机构', leader: '负责人',
  emp_id: '工号', emp_name: '姓名', post_type: '岗位类别', post_level: '岗位等级', title_code: '职称代码',
  edu_level: '最高学历', work_date: '参加工作日期', emp_status: '在职状态', phone: '联系电话', salary_period: '工资期间',
  user_id: '工号', login_name: '登录名', role_code: '角色代码', user_status: '账号状态',
  leave_id: '请假单号', leave_type: '假别', start_time: '开始时间', end_time: '结束时间', days: '请假天数',
  reason: '事由', approve_level: '审核层级', leave_status: '请假状态',
  train_id: '培训单号', train_name: '培训名称', train_type: '培训类别', start_date: '开始日期',
  real_hour: '认定学时', finish_flag: '结业标志',
  abroad_id: '出国境单号', abroad_type: '出国境类别', country: '国家或地区', end_date: '结束日期',
  approve_doc: '批件文号', apply_status: '办理状态',
  result_id: '考核单号', assess_year: '年度', teach_score: '教学分', research_score: '科研分',
  service_score: '公共服务分', attend_score: '考勤分', total_score: '综合得分', grade: '等级',
  public_status: '公示状态', result_status: '结果状态',
  move_id: '异动单号', move_type: '异动类型', effect_date: '生效日期', handover_flag: '交接状态',
  asset_return: '资产归还状态', approve_id: '审批人工号',
}

const route = useRoute()
const info = ref(null)
const table = ref('')
const query = ref('')
const issues = ref(false)
const rows = ref([])
const page = ref(1)
const total = ref(0)
const error = ref('')
const busy = ref(false)
const current = computed(() => info.value?.tables?.find(item => item.value === table.value))
const payroll = computed(() => info.value?.finance_payroll)
let timer
let loadVersion = 0

function columnLabel(column) {
  if (column === 'salary') return session.reference?.finance_payroll ? '应发工资' : '实发工资'
  return labels[column] || column
}

async function refreshInfo() {
  info.value = await request('/cloud')
  if (!info.value.enabled) return
  if (!table.value) {
    table.value = info.value.tables.some(item => item.value === route.query.table) ? route.query.table : 't_employee'
    query.value = typeof route.query.q === 'string' ? route.query.q : ''
  }
}

async function load(next = 1) {
  if (!table.value) return
  const version = ++loadVersion
  const data = await request('/cloud/records?' + new URLSearchParams({
    table: table.value, q: query.value, issues: String(issues.value), page: next,
  }))
  if (version !== loadVersion) return
  const maxPage = Math.max(1, Math.ceil(data.total / data.size))
  if (next > maxPage) return load(maxPage)
  rows.value = data.items
  page.value = next
  total.value = data.total
}

async function reload(next = 1) {
  error.value = ''
  try {
    await refreshInfo()
    await load(next)
  } catch (failure) { error.value = failure.message }
}

async function sync() {
  busy.value = true
  error.value = ''
  try {
    await request('/cloud/sync', { method: 'POST' })
    session.reference = await request('/reference')
    await reload(page.value)
  } catch (failure) {
    await refreshInfo().catch(() => {})
    error.value = '本次同步未完成，请核对最近同步状态后重试。'
  } finally { busy.value = false }
}

onMounted(async () => {
  timer = window.setInterval(() => {
    if (!busy.value && !document.hidden) reload(page.value)
  }, 30000)
  await reload()
})
onUnmounted(() => window.clearInterval(timer))
watch(() => route.query, () => {
  table.value = ''
  issues.value = false
  rows.value = []
  reload()
})
</script>

<template>
  <header class="page-heading">
    <div><h1>云端资料</h1><p>查询 DBA 云库最近一次同步的师资数据。</p></div>
    <button v-if="info?.may_sync" class="button primary" :disabled="busy" @click="sync">
      <RefreshCcw :size="16" /> {{ busy ? '正在同步…' : '立即同步' }}
    </button>
  </header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <p v-if="info && !info.enabled" class="empty">当前部署尚未启用云端同步。</p>
  <section v-if="info?.enabled" class="panel">
    <div class="panel-heading">
      <div><h2>{{ current?.label || '云端记录' }}</h2>
        <p>最近成功同步 {{ displayTime(info.last_success) }} · 符合条件 {{ total }} 条</p>
      </div>
    </div>
    <p v-if="info.outcome === 'ERROR'" class="hint">最近一次同步失败，当前显示上一次成功同步的资料。</p>
    <p v-if="table === 't_employee' && payroll" class="hint">
      {{ payroll.outcome === 'ERROR' ? '财务工资同步失败。' : '' }}
      财务工资最近成功同步 {{ displayTime(payroll.last_success) }}
    </p>
    <form class="filters" @submit.prevent="reload()">
      <label>资料类别<select v-model="table" @change="reload()">
        <option v-for="item in info.tables" :key="item.value" :value="item.value">
          {{ item.label }}{{ info.counts?.[item.value] != null ? '（' + info.counts[item.value] + '）' : '' }}
        </option>
      </select></label>
      <label>编号或工号<input v-model="query" maxlength="40"></label>
      <label v-if="info.may_sync" class="check-label"><input v-model="issues" type="checkbox" @change="reload()"> 仅显示待核对</label>
      <button class="button">查询</button>
    </form>
    <div class="table-wrap">
      <table>
        <thead><tr><th v-for="column in current?.columns" :key="column">{{ columnLabel(column) }}</th>
          <th v-if="info.may_sync">核对说明</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.source_key">
            <td v-for="column in current?.columns" :key="column">{{ row.payload[column] ?? '—' }}</td>
            <td v-if="info.may_sync">{{ row.issues?.map(columnLabel).join('、') || '—' }}</td>
          </tr>
        </tbody>
      </table>
    </div>
    <p v-if="!rows.length" class="empty">暂无符合条件的云端记录。</p>
    <Pager :page="page" :total="total" @change="reload" />
  </section>
</template>

<style scoped>
.filters .check-label { display: flex; align-items: center; gap: 6px; min-height: 39px; }
.filters .check-label input { width: auto; min-width: 0; }
</style>
