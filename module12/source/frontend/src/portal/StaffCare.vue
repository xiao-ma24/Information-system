<script setup>
import { computed, reactive, ref, watch, watchEffect } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Activity, ClipboardList, FilePenLine, Printer, Stethoscope } from 'lucide-vue-next'
import PortalCard from './PortalCard.vue'
import PortalModal from './PortalModal.vue'
import PortalTabs from './PortalTabs.vue'
import { act, cash, data, downloadCsv, number, pending, printDocument, visitStatus } from './store'
import { checkPrintHtml, examPrintHtml, printReport } from './reportPrint'
import { prescriptionStatus } from '../clinic'

function printCheckReport(row) {
  printReport(`${row.name}检查报告`, checkPrintHtml(row, { name: row.patient_name }))
}

function printExamReport(row) {
  printReport('健康体检报告', examPrintHtml(row, { name: selectedPatient.value?.name, campus_id: selectedPatient.value?.campus_id }, selectedPatient.value?.profile || {}))
}

const props = defineProps({ page: String })
const router = useRouter()
const route = useRoute()
const tab = ref('all')
const modal = ref('')
const selectedVisitId = ref(data.value.current?.id || data.value.visits[0]?.id || '')
const queueDay = ref(data.value.day)
const selectedPatientId = ref('')
const selectedReport = ref(null)
const selectedConsult = ref(null)
const selectedOrder = ref(null)
const search = ref('')
const note = reactive({ history: '', diagnosis: '', plan: '' })
const check = reactive({ department: '检验科', name: '', amount: 18 })
const result = reactive({ result: '', remark: '' })
const answer = ref('')
const medicine = ref([])
const requestId = ref('')
const chart = ref(null)
const templates = ['上呼吸道感染', '急性咽炎', '胃肠功能紊乱', '流感样症状']
const today = computed(() => data.value.day)
const selectedVisit = computed(() => data.value.visits.find((row) => row.id === selectedVisitId.value))
const currentPatient = computed(() => data.value.patients.find((row) => row.id === selectedVisit.value?.patient_id))
const chartPatient = computed(() => currentPatient.value?.profile)
const selectedPatient = computed(() => data.value.patients.find((row) => row.id === selectedPatientId.value) || currentPatient.value)
const savedNote = computed(() => data.value.records.find((row) => row.encounter_id === selectedVisitId.value))
const editable = computed(() => ['active','completed'].includes(selectedVisit.value?.status))
const orders = computed(() => data.value.prescriptions.filter((row) => tab.value === 'all' || tab.value === row.status))
const currentOrders = computed(() => data.value.prescriptions.filter((row) => row.encounter_id === selectedVisitId.value && !['cancelled','refunded'].includes(row.status)))
const todayVisits = computed(() => data.value.visits.filter((row) => row.day === today.value))
const queue = computed(() => (props.page === 'home'
  ? todayVisits.value.filter((row) => row.doctor === data.value.user.name || row.id === data.value.current?.id)
  : data.value.visits.filter((row) => row.day === queueDay.value))
  .filter((row) => tab.value === 'all' || row.status === tab.value))
const patients = computed(() => data.value.patients.filter((row) => [row.name, row.campus_id].some((value) => value.includes(search.value))))
const metrics = computed(() => [
  ['已接诊', todayVisits.value.filter((row) => row.status !== 'waiting').length],
  ['待就诊', todayVisits.value.filter((row) => row.status === 'waiting').length],
  ['新开医嘱', data.value.prescriptions.filter((row) => dateTime(row.created_at, 'date') === today.value).length],
  ['检查申请', data.value.reports.filter((row) => row.day === today.value && row.encounter_id).length],
])
const statistics = computed(() => [...new Set(todayVisits.value.map((row) => row.department))].map((department) => {
  const rows = todayVisits.value.filter((row) => row.department === department)
  return [department, rows.length, rows.filter((row) => row.status === 'waiting').length, rows.filter((row) => row.status === 'completed').length]
}))
const intake = new Map([[15,'09:30'], [16,'10:00'], [17,'10:20'], [18,'10:40']])
const todayOnly = computed(() => ['home','visits'].includes(props.page))
const reportTask = computed(() => route.query.task === 'reports')
const readyToPublish = (row) => !row.result && (!row.billing_status || row.billing_status === 'paid')
const reportRows = computed(() => reportTask.value ? data.value.reports.filter(readyToPublish) : data.value.reports)
const title = computed(() => ({ home:'医生工作站', visits:'今日接诊', patients:'患者列表', records:'病历书写',
  orders:'医嘱管理', checks:'检查申请', profiles:'健康档案', statistics:'科室统计' }[props.page]))
const go = (page) => router.push({ name: 'staff', params: { page } })
const dayFormatter = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' })
const timeFormatter = new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })

function dateTime(timestamp, mode) {
  if (!timestamp) return '—'
  return (mode === 'date' ? dayFormatter : timeFormatter).format(timestamp)
}

watch([() => props.page, () => route.query.tab, () => route.query.task], ([page, pane, task]) => {
  tab.value = page === 'checks' ? (pane === 'consult' ? 'consult' : 'checks') : task === 'waiting' && page === 'visits' ? 'waiting' : 'all'
  if (page === 'home' && !queue.value.some((row) => row.id === selectedVisitId.value)) selectedVisitId.value = queue.value[0]?.id || ''
  if (page === 'visits') queueDay.value = today.value
  modal.value = ''
}, { immediate: true })
watch(queueDay, () => { selectedVisitId.value = queue.value[0]?.id || '' })
watch([() => props.page, () => route.query.task], ([page, task]) => {
  if (page === 'visits' && task === 'waiting' && !queue.value.some((row) => row.id === selectedVisitId.value)) {
    selectedVisitId.value = queue.value[0]?.id || ''
  }
}, { immediate: true })
watch(() => data.value.current?.id, (id) => {
  if (!selectedVisit.value && id) selectedVisitId.value = id
})
watchEffect(() => {
  const canvas = chart.value
  const profile = chartPatient.value
  if (!canvas || !profile?.temperature) return
  const current = Number(profile.temperature)
  const values = profile.temperatures ? [...profile.temperatures, current] : [current]
  const context = canvas.getContext('2d')
  const width = canvas.width
  const height = canvas.height
  context.clearRect(0, 0, width, height)
  context.font = '14px Inter, Microsoft YaHei UI, sans-serif'
  for (const [index, label] of ['39°C', '38°C', '37°C', '36°C'].entries()) {
    const y = 12 + index * 25
    context.fillStyle = '#627488'
    context.fillText(label, 3, y + 5)
    context.strokeStyle = '#dce5ed'
    context.beginPath()
    context.moveTo(51, y)
    context.lineTo(width - 14, y)
    context.stroke()
  }
  const points = values.map((value, index) => [values.length === 1 ? width / 2 : 62 + index * (width - 88) / (values.length - 1),
    12 + (39 - Math.min(39, Math.max(36, value))) * 25])
  const gradient = context.createLinearGradient(0, 8, 0, 87)
  gradient.addColorStop(0, '#68addf')
  gradient.addColorStop(1, '#c4e3f750')
  context.beginPath()
  context.moveTo(points[0][0], 87)
  points.forEach(([x, y]) => context.lineTo(x, y))
  context.lineTo(points.at(-1)[0], 87)
  context.fillStyle = gradient
  context.fill()
  context.beginPath()
  points.forEach(([x, y], index) => index ? context.lineTo(x, y) : context.moveTo(x, y))
  context.lineWidth = 3
  context.strokeStyle = '#2385c6'
  context.stroke()
  points.forEach(([x, y], index) => {
    context.beginPath()
    context.arc(x, y, 4, 0, 2 * Math.PI)
    context.fillStyle = '#1676b4'
    context.fill()
    context.textAlign = 'center'
    context.fillText(values.length === 1 ? '本次' : ['前两次','上次','本次'][index], x, height - 5)
    context.textAlign = 'left'
  })
}, { flush: 'post' })

function openRecord(diagnosis) {
  if (!editable.value) return
  Object.assign(note, {
    history: savedNote.value?.history || selectedVisit.value.complaint,
    diagnosis: diagnosis || savedNote.value?.diagnosis || selectedVisit.value.diagnosis || '',
    plan: savedNote.value?.plan || '',
  })
  modal.value = 'record'
}

async function saveRecord() {
  if (await act('record', { id: selectedVisitId.value, ...note }, '病历已保存')) modal.value = ''
}

async function changeVisit(action) {
  if (await act('visit', { id: selectedVisitId.value, action, diagnosis: note.diagnosis },
    { start: '已开始接诊', complete: '已完成就诊' }[action])) modal.value = ''
}

function addMedicine() {
  medicine.value.push({ drug_id: '', quantity: 1, days: 1, instructions: '' })
}

function openOrder() {
  if (selectedVisit.value?.status !== 'active') return
  requestId.value = crypto.randomUUID()
  medicine.value = []
  addMedicine()
  modal.value = 'new-order'
}

async function saveOrder() {
  if (await act('prescription', { encounter_id: selectedVisitId.value, request_id: requestId.value, items: medicine.value }, '医嘱已提交审方')) modal.value = ''
}

async function orderAction(action) {
  if (await act('prescription-action', { id: selectedOrder.value.id, action }, { approve:'审方通过，可结算', cancel:'处方已撤销', refund:'模拟退费完成' }[action])) modal.value = ''
}

function printOrder(order) {
  printDocument('校医院处方', [
    '处方编号　' + order.id, '患者　' + order.patient_name + '（' + order.campus_id + '）', '医生　' + order.doctor,
    ...order.items.map((row) => row.name + '　' + row.specification + ' × ' + row.quantity + row.unit + '\n' + row.instructions),
    '处方金额　' + cash(order.amount), '演示处方',
  ])
}

async function saveCheck() {
  if (await act('check', { id: selectedVisitId.value, ...check, amount: Math.round(check.amount * 100) }, '检查申请及待缴费账单已生成')) {
    modal.value = ''
    check.name = ''
  }
}

async function publish() {
  if (await act('publish', { id: selectedReport.value.id, ...result }, '报告已发布')) modal.value = ''
}

async function reply() {
  if (await act('reply', { id: selectedConsult.value.id, answer: answer.value }, '回复已发送')) modal.value = ''
}
</script>

<template>
  <header class="staff-heading">
    <h1>{{ title }}</h1>
    <div v-if="todayOnly" class="portal-actions">
      <button class="portal-btn" :disabled="!editable" @click="openRecord()"><FilePenLine :size="18" />新建病历</button>
      <button class="portal-btn" :disabled="selectedVisit?.status !== 'active'" @click="openOrder"><ClipboardList :size="18" />开具医嘱</button>
      <button class="portal-btn" :disabled="!selectedVisit" @click="modal = 'print'"><Printer :size="18" />打印处方</button>
    </div>
    <div v-else-if="page === 'orders'" class="portal-actions">
      <button class="portal-btn primary" :disabled="selectedVisit?.status !== 'active'" @click="openOrder">开具医嘱</button>
    </div>
    <div v-else-if="page === 'statistics'" class="portal-actions">
      <button class="portal-btn primary" :disabled="!statistics.length" @click="downloadCsv('科室统计',['科室','总计','待就诊','已完成'],statistics)">导出统计</button>
    </div>
  </header>

  <template v-if="todayOnly">
    <div class="portal-grid staff-grid">
      <PortalCard title="今日待诊队列">
        <template v-if="page === 'visits'" #actions><label class="inline-icon">就诊日期<input type="date" v-model="queueDay" required></label></template>
        <PortalTabs v-if="page === 'visits'" v-model="tab" label="就诊状态" :options="[['all','全部'],['waiting','待就诊'],['active','就诊中'],['completed','已完成']]" />
        <div class="portal-table-wrap"><table class="portal-table">
          <thead><tr><th>序号</th><th>姓名</th><th>状态</th><th>时间</th><th>主诉</th></tr></thead>
          <tbody>
            <tr v-for="row in queue" :key="row.id" :class="{ 'row-selected': selectedVisitId === row.id }">
              <td>{{ number(row.sequence) }}</td>
              <td><button class="portal-text-btn patient-link" :aria-pressed="selectedVisitId === row.id" @click="selectedVisitId = row.id">{{ row.name }}</button></td>
              <td><span class="portal-status" :class="row.status">{{ row.status === 'completed' ? '已就诊' : visitStatus[row.status] }}</span></td>
              <td>{{ row.id.startsWith('portal-0') ? intake.get(row.sequence) : row.shift }}</td><td>{{ row.complaint }}</td>
            </tr>
            <tr v-if="!queue.length"><td colspan="5" class="portal-empty">当前队列暂无患者</td></tr>
          </tbody>
        </table></div>
      </PortalCard>
      <PortalCard title="当前患者概览">
        <template v-if="selectedVisit">
          <div class="portal-profile-banner two-col">
            <p><span>姓名</span><strong>{{ selectedVisit.name }}</strong></p><p><span>性别</span><strong>{{ chartPatient?.gender || '—' }}</strong></p>
            <p><span>年龄</span><strong>{{ chartPatient?.age ? chartPatient.age + '岁' : '—' }}</strong></p><p><span>血压</span><strong>{{ chartPatient?.pressure ? chartPatient.pressure + ' mmHg' : '—' }}</strong></p>
            <p><span>过敏史</span><strong>{{ chartPatient?.allergy || '—' }}</strong></p><p><span>体温</span><strong>{{ chartPatient?.temperature ? chartPatient.temperature + ' °C' : '—' }}</strong></p>
          </div>
          <div v-if="chartPatient?.temperature" class="temperature-chart">
            <h3>{{ chartPatient.temperatures ? '近三次就诊体温变化' : '本次就诊体温' }}</h3>
            <canvas ref="chart" width="430" height="116" :aria-label="'体温（°C） ' + [...(chartPatient.temperatures || []), chartPatient.temperature].join('，')" role="img"></canvas>
          </div>
          <div class="portal-card-actions paired" v-if="selectedVisit.status === 'waiting' || selectedVisit.status === 'active'">
            <button v-if="selectedVisit.status === 'waiting'" class="portal-btn primary" :disabled="pending || selectedVisit.day !== today" @click="changeVisit('start')">开始接诊</button>
            <template v-else><button class="portal-btn" @click="modal = 'check'">申请检查</button>
              <button class="portal-btn primary" :disabled="pending" @click="note.diagnosis = selectedVisit.diagnosis; modal = 'complete'">完成就诊</button></template>
          </div>
        </template>
        <p v-else class="portal-empty">选择队列中的患者以查看详情</p>
      </PortalCard>
      <PortalCard title="常用诊断模板">
        <div class="portal-template-grid">
          <button v-for="item in templates" :key="item" class="portal-text-btn" :disabled="!editable" @click="openRecord(item)"><Stethoscope :size="19" />{{ item }}</button>
        </div>
      </PortalCard>
      <PortalCard title="今日工作统计">
        <div class="staff-metrics"><div v-for="[label, value] in metrics" :key="label"><span>{{ label }}</span><strong>{{ value }}</strong></div></div>
      </PortalCard>
    </div>
  </template>

  <PortalCard v-else-if="page === 'patients'" title="患者列表">
    <template #actions><input v-model.trim="search" aria-label="搜索患者" placeholder="搜索姓名或患者编号"></template>
    <div class="portal-table-wrap"><table class="portal-table">
      <thead><tr><th>姓名</th><th>患者编号</th><th>性别</th><th>年龄</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in patients" :key="row.id"><td>{{ row.name }}</td><td>{{ row.campus_id }}</td><td>{{ row.profile.gender || '—' }}</td><td>{{ row.profile.age || '—' }}</td>
        <td><button class="portal-text-btn" @click="selectedPatientId = row.id; go('profiles')">查看档案</button></td></tr>
        <tr v-if="!patients.length"><td class="portal-empty" colspan="5">未找到患者</td></tr>
      </tbody>
    </table></div>
  </PortalCard>

  <PortalCard v-else-if="page === 'records'" title="就诊病历">
    <template #actions><button class="portal-btn primary" :disabled="!editable" @click="openRecord()">新建病历</button></template>
    <div class="portal-form portal-copy">
      <label>就诊患者<select v-model="selectedVisitId" aria-label="就诊患者"><option value="">请选择</option><option v-for="row in data.visits" :key="row.id" :value="row.id">{{ row.name }} · {{ row.department }} · {{ visitStatus[row.status] }}</option></select></label>
      <div v-if="selectedVisit" class="portal-details"><p>主诉　{{ selectedVisit.complaint }}</p><p>病史　{{ savedNote?.history || '—' }}</p><p>诊断　{{ selectedVisit.diagnosis || '—' }}</p><p>处理意见　{{ savedNote?.plan || '—' }}</p></div>
      <button v-if="savedNote" class="portal-btn" @click="openRecord()">编辑病历</button>
    </div>
  </PortalCard>

  <PortalCard v-else-if="page === 'orders'" title="处方与医嘱">
    <PortalTabs v-model="tab" label="医嘱状态" :options="[['all','全部'],['review','待审方'],['payment','待收费'],['paid','待取药'],['dispensed','已发药'],['refunded','已退费']]" />
    <div class="portal-table-wrap"><table class="portal-table">
      <thead><tr><th>处方编号</th><th>患者</th><th>药品</th><th>金额</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in orders" :key="row.id"><td>{{ row.code || row.id }}</td><td>{{ row.patient_name }}</td><td>{{ row.items.map((item) => item.name).join('、') }}</td><td>{{ cash(row.amount) }}</td><td>{{ prescriptionStatus[row.status] }}</td>
        <td><button class="portal-text-btn" @click="selectedOrder = row; modal = 'order-details'">查看医嘱</button></td></tr>
        <tr v-if="!orders.length"><td class="portal-empty" colspan="6">暂无相应医嘱</td></tr>
      </tbody>
    </table></div>
  </PortalCard>

  <PortalCard v-else-if="page === 'checks'" :title="tab === 'checks' ? '检查申请与报告' : '在线问诊'">
    <template v-if="tab === 'checks'" #actions><button class="portal-btn primary" :disabled="!editable" @click="modal = 'check'">新建检查申请</button></template>
    <PortalTabs v-model="tab" label="检查与问诊" :options="[['checks','检查报告'],['consult','在线问诊']]" />
    <p v-if="reportTask && tab === 'checks'" class="portal-line portal-copy"><span>待发布报告</span><RouterLink class="portal-text-btn" to="/staff/checks">查看全部检查</RouterLink></p>
    <div class="portal-table-wrap"><table v-if="tab === 'checks'" class="portal-table">
      <thead><tr><th>检查项目</th><th>患者</th><th>科室</th><th>日期</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in reportRows" :key="row.id"><td><strong>{{ row.name }}</strong></td><td>{{ row.patient_name }}</td><td>{{ row.department }}</td><td>{{ row.day }}</td>
        <td><span class="report-chip" :class="row.result ? 'done' : readyToPublish(row) ? 'pending' : 'muted'">{{ row.result ? '已发布' : readyToPublish(row) ? '待发布' : '待缴费' }}</span></td>
        <td class="report-cell-actions"><button v-if="row.result || readyToPublish(row)" class="portal-text-btn" @click="selectedReport = row; result.result = ''; result.remark = ''; modal = 'report'">{{ row.result ? '查看' : '填写' }}</button>
          <button v-if="row.result" class="portal-text-btn" @click="printCheckReport(row)">打印</button><span v-if="!row.result && !readyToPublish(row)">—</span></td></tr>
        <tr v-if="!reportRows.length"><td colspan="6" class="portal-empty">{{ reportTask ? '暂无待发布报告' : '暂无检查申请' }}</td></tr>
      </tbody>
    </table><table v-else class="portal-table">
      <thead><tr><th>患者</th><th>日期</th><th>科室</th><th>问题</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in data.consults" :key="row.id"><td>{{ row.name }}</td><td>{{ row.day }}</td><td>{{ row.department }}</td><td>{{ row.question }}</td><td>{{ row.answer ? '已回复' : '待回复' }}</td>
        <td><button class="portal-text-btn" @click="selectedConsult = row; answer = ''; modal = 'reply'">{{ row.answer ? '查看' : '回复' }}</button></td></tr>
        <tr v-if="!data.consults.length"><td colspan="6" class="portal-empty">暂无在线问诊</td></tr>
      </tbody>
    </table></div>
  </PortalCard>

  <template v-else-if="page === 'profiles'">
    <PortalCard title="患者健康档案">
      <template #actions><label class="inline-icon">患者<select v-model="selectedPatientId" aria-label="患者"><option value="">当前接诊患者</option><option v-for="row in data.patients" :key="row.id" :value="row.id">{{ row.name }} · {{ row.campus_id }}</option></select></label></template>
      <div v-if="selectedPatient" class="portal-profile-banner">
        <p><span>姓名</span><strong>{{ selectedPatient.name }}</strong></p><p><span>患者编号</span><strong>{{ selectedPatient.campus_id }}</strong></p>
        <p v-for="[key,label] in [['gender','性别'], ['age','年龄'], ['faculty','院系'], ['blood','血型'], ['allergy','过敏史'], ['height','身高'], ['weight','体重'], ['pressure','血压']]" :key="key">
          <span>{{ label }}</span><strong>{{ selectedPatient.profile[key] || '—' }}</strong>
        </p>
      </div><p v-else class="portal-empty">请选择患者</p>
    </PortalCard>
    <PortalCard v-if="selectedPatient" title="体检记录"><div class="portal-copy exam-list">
      <article v-for="row in data.exams.filter((item) => item.patient_id === selectedPatient.id && item.completed)" :key="row.day" class="portal-details exam-card">
        <div class="exam-card-head"><div><h3>{{ row.day }} · {{ row.details.package || '健康体检' }}</h3><small>{{ row.conclusion }}</small></div><span class="report-chip done">已完成</span></div>
        <p>建议　{{ row.advice }}</p>
        <div class="exam-actions"><button class="portal-btn" @click="printExamReport(row)">打印体检报告</button></div>
      </article>
      <p v-if="!data.exams.some((row) => row.patient_id === selectedPatient.id && row.completed)">暂无体检记录</p>
    </div></PortalCard>
  </template>

  <template v-else-if="page === 'statistics'">
    <PortalCard :title="'今日工作统计 · ' + today"><div class="staff-metrics"><div v-for="[label,value] in metrics" :key="label"><span>{{ label }}</span><strong>{{ value }}</strong></div></div></PortalCard>
    <PortalCard title="按科室查看"><div class="portal-table-wrap"><table class="portal-table">
      <thead><tr><th>科室</th><th>总计</th><th>待就诊</th><th>已完成</th></tr></thead>
      <tbody><tr v-for="row in statistics" :key="row[0]"><td v-for="(value,index) in row" :key="index">{{ value }}</td></tr><tr v-if="!statistics.length"><td class="portal-empty" colspan="4">今日暂无接诊数据</td></tr></tbody>
    </table></div></PortalCard>
    <p class="portal-workspace-link"><RouterLink class="portal-text-btn" :to="{ name: 'staff', query: { panel: 'pharmacy' } }"><Activity :size="18" />查看共享药房库存</RouterLink></p>
  </template>

  <PortalModal v-if="modal === 'record'" title="新建 / 编辑病历" @close="modal = ''">
    <form class="portal-form" @submit.prevent="saveRecord">
      <p>{{ selectedVisit?.name }} · {{ selectedVisit?.department }}</p>
      <label>病史<textarea v-model.trim="note.history" required maxlength="1500"></textarea></label>
      <label>诊断<input v-model.trim="note.diagnosis" required maxlength="300"></label>
      <label>处理意见<textarea v-model.trim="note.plan" required maxlength="1500"></textarea></label>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">保存病历</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal === 'complete'" title="完成就诊" @close="modal = ''">
    <form class="portal-form" @submit.prevent="changeVisit('complete')">
      <label>诊断与病历<textarea v-model.trim="note.diagnosis" required maxlength="300"></textarea></label>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">确认完成</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal === 'new-order'" title="开具医嘱" @close="modal = ''">
    <form class="portal-form" @submit.prevent="saveOrder">
      <p>患者　{{ selectedVisit?.name }}</p>
      <div v-for="(row,index) in medicine" :key="index" class="portal-details order-fields">
        <label>药品<select v-model="row.drug_id" aria-label="药品" required><option value="">请选择</option><option v-for="drug in data.drugs" :key="drug.id" :value="drug.id">{{ drug.name }} · {{ drug.specification }} · 库存 {{ drug.stock }}{{ drug.unit }}</option></select></label>
        <div class="portal-form-grid"><label>数量<input type="number" v-model.number="row.quantity" min="1" required></label><label>疗程（天）<input type="number" v-model.number="row.days" min="1" max="365" required></label></div>
        <label>用法用量<input v-model.trim="row.instructions" required maxlength="300"></label>
        <button v-if="medicine.length > 1" type="button" class="portal-text-btn" @click="medicine.splice(index, 1)">移除药品</button>
      </div>
      <div class="portal-dialog-actions"><button class="portal-btn" type="button" :disabled="medicine.length >= 20" @click="addMedicine">添加药品</button><button class="portal-btn primary" :disabled="pending">提交审方</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal === 'print'" title="打印处方" @close="modal = ''">
    <ul v-if="currentOrders.length" class="portal-list notice-list">
      <li v-for="row in currentOrders" :key="row.id"><button @click="printOrder(row)">{{ row.items.map((item) => item.name).join('、') }}<Printer :size="17" /></button></li>
    </ul>
    <p v-else class="portal-empty">该患者暂无可打印处方</p>
  </PortalModal>
  <PortalModal v-else-if="modal === 'order-details'" title="医嘱详情" @close="modal = ''">
    <div class="portal-details"><p>{{ selectedOrder.patient_name }} · {{ prescriptionStatus[selectedOrder.status] }}</p>
      <p v-for="item in selectedOrder.items" :key="item.drug_id" class="preline">{{ item.name }} × {{ item.quantity }}{{ item.unit }} · {{ item.days }} 天<br>{{ item.instructions }}</p>
      <p>处方总额　{{ cash(selectedOrder.amount) }}</p></div>
    <div class="portal-dialog-actions">
      <button v-if="selectedOrder.status === 'review'" class="portal-btn primary" :disabled="pending" @click="orderAction('approve')">审核通过</button>
      <button v-if="['review','payment'].includes(selectedOrder.status)" class="portal-btn" :disabled="pending" @click="orderAction('cancel')">撤销处方</button>
      <RouterLink v-if="selectedOrder.status === 'paid' && data.user.permissions.includes('billing')" class="portal-btn"
        :to="{ name: 'staff', params: { page: 'billing' }, query: { patient: selectedOrder.patient_id } }">前往收费退费</RouterLink>
      <button v-if="!['cancelled','refunded'].includes(selectedOrder.status)" class="portal-btn" @click="printOrder(selectedOrder)">打印处方</button>
    </div>
  </PortalModal>
  <PortalModal v-else-if="modal === 'check'" title="新建检查申请" @close="modal = ''">
    <form class="portal-form" @submit.prevent="saveCheck">
      <label>患者<select v-model="selectedVisitId" aria-label="患者" required><option v-for="row in data.visits.filter((item) => item.status !== 'waiting')" :key="row.id" :value="row.id">{{ row.name }} · {{ row.department }}</option></select></label>
      <label>检查科室<select v-model="check.department" aria-label="检查科室"><option v-for="name in data.departments" :key="name">{{ name }}</option></select></label>
      <label>检查项目<input v-model.trim="check.name" required maxlength="300"></label>
      <label>检查费用（元）<input type="number" v-model.number="check.amount" min="0.01" max="10000" step="0.01" required></label>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">提交检查申请</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal === 'report'" :title="selectedReport.name" @close="modal = ''">
    <div v-if="selectedReport.result" class="portal-details"><p>{{ selectedReport.patient_name }} · {{ selectedReport.day }}</p><p class="preline">{{ selectedReport.result }}</p><p>{{ selectedReport.remark }}</p></div>
    <div v-if="selectedReport.result" class="portal-dialog-actions"><button class="portal-btn primary" @click="printCheckReport(selectedReport)">打印检查报告</button></div>
    <form v-else class="portal-form" @submit.prevent="publish">
      <p>{{ selectedReport.patient_name }} · {{ selectedReport.department }}</p>
      <label>检查结果<textarea v-model.trim="result.result" required maxlength="2000"></textarea></label>
      <label>备注<input v-model.trim="result.remark" maxlength="300"></label>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">发布报告</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal === 'reply'" title="在线问诊详情" @close="modal = ''">
    <div class="portal-details"><p>{{ selectedConsult.name }} · {{ selectedConsult.department }}</p><p class="preline">{{ selectedConsult.question }}</p><p v-if="selectedConsult.answer" class="preline">医生回复　{{ selectedConsult.answer }}</p></div>
    <form v-if="!selectedConsult.answer" class="portal-form" @submit.prevent="reply">
      <label>回复内容<textarea v-model.trim="answer" required maxlength="1500"></textarea></label>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">发送回复</button></div>
    </form>
  </PortalModal>
</template>
