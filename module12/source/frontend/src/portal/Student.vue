<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { prescriptionStatus } from '../clinic'
import {
  CalendarDays, ChevronRight, CirclePlus, ClipboardList, FileClock, HeartPulse, Info,
  Leaf, MessageCircle, NotebookTabs, Wallet,
} from 'lucide-vue-next'
import PortalCard from './PortalCard.vue'
import PortalModal from './PortalModal.vue'
import PortalTabs from './PortalTabs.vue'
import PayModal from './PayModal.vue'
import { act, available, billStatus, cash, data, downloadCsv, pending, printDocument, receiptLines, visitStatus } from './store'
import { checkPreviewHtml, checkPrintHtml, examPreviewHtml, examPrintHtml, printReport } from './reportPrint'
import clinic from './assets/clinic.webp'

const props = defineProps({ page: String })
const router = useRouter()
const route = useRoute()
const go = (page) => router.push({ name: 'student', params: { page } })
const tab = ref('')
const modal = ref('')
const selectedReport = ref('')
const selectedVisitId = ref('')
const selectedVisit = computed(() => data.value.visits.find((row) => row.id === selectedVisitId.value))
const visitNote = computed(() => data.value.records.find((row) => row.encounter_id === selectedVisit.value?.id))
const visitOrders = computed(() => data.value.prescriptions.filter((row) => row.encounter_id === selectedVisit.value?.id))
const visitBills = computed(() => data.value.bills.filter((row) => row.encounter_id === selectedVisit.value?.id))
const visitReports = computed(() => data.value.reports.filter((row) => row.encounter_id === selectedVisit.value?.id))
const orderState = (row) => {
  if (row.status !== 'paid') return prescriptionStatus[row.status]
  if (row.refund_requested_at) return '退费办理中'
  if (!row.awaiting_stock) return '已缴费，可取药'
  return row.marked_at ? '缺药，等待补货' : '库存不足，等待药房处理'
}
const checkState = (row) => {
  if (row.result) return '报告已发布'
  return visitBills.value.some((bill) => bill.id === 'CK-' + row.id && bill.status === 'pending')
    ? '检查待缴费' : '等待报告'
}
const selectedReceipt = ref(null)
const selectedNotice = ref(null)
const bookingRow = ref(null)
const vaccineId = ref('')
const complaint = ref('')
const shift = ref('')
const payment = ref([])
const filters = reactive({ department: '', doctor: '', day: '', shift: '' })
const submitted = ref({ ...filters })
const profileForm = reactive({})
const consultForm = reactive({ department: '内科', question: '' })
const title = computed(() => ({
  home: '你好，' + data.value.user.name, booking: '预约挂号', visits: '我的就诊', billing: '门诊缴费',
  reports: '检查报告', vaccines: '疫苗接种', profile: '健康档案', consult: '在线问诊', receipts: '我的缴费记录', account: '个人中心',
}[props.page]))
const links = [
  ['booking', '预约挂号', CalendarDays], ['reports', '检查报告', ClipboardList],
  ['billing', '门诊缴费', Wallet], ['billing', '健康缴费', NotebookTabs],
  ['vaccines', '疫苗接种', Leaf], ['consult', '在线问诊', MessageCircle], ['visits', '就诊记录', FileClock],
]
const visitTips = ['请提前15分钟到院签到', '空腹检查请按医嘱准备', '发热患者请主动说明']
const vaccineTips = ['接种前请告知医护人员近期健康状况', '接种后留观30分钟', '过敏、发热或妊娠等情况请提前咨询']
const fields = [
  ['gender', '性别'], ['age', '年龄'], ['faculty', '院系'], ['blood', '血型'],
  ['allergy', '过敏史'], ['height', '身高（cm）'], ['weight', '体重（kg）'], ['pressure', '血压（mmHg）'],
]
const focusedBill = computed(() => data.value.bills.find((row) => row.id === route.query.bill))
const visibleBills = computed(() => focusedBill.value ? [focusedBill.value] : data.value.bills)
const pendingBills = computed(() => visibleBills.value.filter((row) => row.status === 'pending'))
const billTabs = [['all', '全部'], ...Object.entries(billStatus)]
const billRows = computed(() => tab.value === 'all' ? visibleBills.value : visibleBills.value.filter((row) => row.status === tab.value))
const total = computed(() => pendingBills.value.reduce((sum, row) => sum + row.amount, 0))
const timings = computed(() => data.value.schedule)
const days = computed(() => [...new Set(timings.value.map((row) => row.day))].sort())
const doctors = computed(() => [...new Set(timings.value.filter((row) => !filters.department || filters.department === row.department).map((row) => row.doctor))])
const CLINICAL_DEPARTMENTS = ['全科门诊', '内科', '外科', '五官科', '口腔科', '眼科', '皮肤科', '妇科', '儿科', '中医康复', '体检中心']
const bookingDepartments = computed(() => [...new Set([...CLINICAL_DEPARTMENTS, ...timings.value.map((row) => row.department)])])
const bookingRows = computed(() => {
  const rows = new Map()
  const filter = submitted.value
  for (const row of timings.value) {
    if (['day', 'department', 'doctor'].some((key) => filter[key] && filter[key] !== row[key])) continue
    const key = [row.day, row.department, row.doctor].join('|')
    if (!rows.has(key)) rows.set(key, { key, day: row.day, department: row.department, doctor: row.doctor, times: {} })
    rows.get(key).times[row.shift] = row
  }
  return [...rows.values()].filter((row) => !filter.shift || available(row.times[filter.shift]))
})
const myVisits = computed(() => {
  if (tab.value === 'all') return data.value.visits
  const start = new Date(data.value.day + 'T12:00:00Z')
  if (tab.value === 'week') start.setUTCDate(start.getUTCDate() - 7)
  else start.setUTCMonth(start.getUTCMonth() - (tab.value === 'quarter' ? 3 : 1))
  const lower = start.toISOString().slice(0, 10)
  return data.value.visits.filter((row) => row.day >= lower)
})
const reportList = computed(() => data.value.reports.filter((row) => tab.value === 'all' || Boolean(row.viewed) === (tab.value === 'read')))
const report = computed(() => data.value.reports.find((row) => row.id === selectedReport.value) || reportList.value[0])
const vaccineOptions = computed(() => data.value.vaccines.filter((row) => !data.value.vaccinations.some((item) => item.vaccine_id === row.id) && row.day >= data.value.day))
const vaccine = computed(() => data.value.vaccines.find((row) => row.id === vaccineId.value))
const diagnosisHistory = computed(() => [...new Set(data.value.visits.filter((row) => row.status === 'completed' && row.diagnosis).map((row) => row.diagnosis))])

watch(() => props.page, (page) => {
  modal.value = ''
  tab.value = { visits: 'month', reports: 'unread', billing: 'pending', vaccines: 'available' }[page] || ''
}, { immediate: true })
watch(tab, () => { if (props.page === 'reports') selectedReport.value = '' })
watch([() => props.page, () => route.query.bill, () => route.query.report], async ([page, billId, reportId]) => {
  if (page === 'billing' && billId) tab.value = 'all'
  if (page === 'reports' && data.value.reports.some((row) => row.id === reportId)) {
    tab.value = 'all'
    await nextTick()
    selectedReport.value = reportId
  }
}, { immediate: true })

function searchBookings() {
  submitted.value = { ...filters }
}

function openBooking(row) {
  bookingRow.value = row
  shift.value = ['上午', '下午'].find((value) =>
    available(row.times[value]) && (!submitted.value.shift || submitted.value.shift === value)) || ''
  complaint.value = ''
  modal.value = 'booking'
}

async function book() {
  if (await act('book', { id: bookingRow.value.times[shift.value]?.id, complaint: complaint.value }, '预约成功')) {
    modal.value = ''
    go('visits')
  }
}

async function cancelBooking() {
  if (await act('cancel', { id: selectedVisit.value.id }, '预约已取消')) modal.value = ''
}

function exportVisits() {
  downloadCsv('就诊记录', ['就诊时间', '科室', '医生', '主诉', '诊断', '状态'],
    myVisits.value.map((row) => [row.day, row.department, row.doctor, row.complaint, row.diagnosis, visitStatus[row.status]]))
}

function showReceipt(row) {
  const receipt = data.value.receipts.find((item) => item.id === row.receipt_id)
  if (receipt) {
    selectedReceipt.value = receipt
    modal.value = 'receipt'
  } else {
    selectedReceipt.value = row
    modal.value = 'bill-detail'
  }
}

function pay(rows) {
  payment.value = rows
  modal.value = 'pay'
}

async function paid(id) {
  modal.value = ''
  tab.value = 'paid'
  await nextTick()
  const receipt = data.value.receipts.find((row) => row.id === id)
  if (receipt) {
    selectedReceipt.value = receipt
    modal.value = 'receipt'
  }
}

async function viewReport(row, full = false) {
  if (!row) return
  if (row.result && !row.viewed && !await act('view', { id: row.id })) return
  selectedReport.value = row.id
  if (full || !row.result) modal.value = 'report'
}

function openVaccine(id = '') {
  vaccineId.value = id || vaccineOptions.value[0]?.id || ''
  modal.value = 'vaccine'
}

async function saveVaccine(cancel = false) {
  if (await act('vaccination', { id: vaccineId.value, cancel }, cancel ? '预约已取消' : '接种预约成功')) {
    modal.value = ''
    tab.value = cancel ? 'available' : 'records'
  }
}

function editProfile() {
  for (const [key] of fields) profileForm[key] = String(data.value.profile[key] ?? '')
  modal.value = 'profile'
}

async function saveProfile() {
  if (await act('profile', profileForm, '健康档案已更新')) modal.value = ''
}

async function sendConsult() {
  if (await act('consult', consultForm, '问诊已提交')) {
    modal.value = ''
    consultForm.question = ''
  }
}

const preview = reactive({ title: '', html: '', kind: '' })
const checkSheet = (row) => checkPreviewHtml(row, data.value.patient)
const examSheet = (row) => examPreviewHtml(row, data.value.patient, data.value.profile)

function openCheckPreview(row) {
  if (!row?.result) return
  Object.assign(preview, { title: `${row.name}检查报告`, html: checkSheet(row), kind: 'check' })
  modal.value = 'report-preview'
}

const printCheck = (row) => row?.result && printReport(`${row.name}检查报告`, checkPrintHtml(row, data.value.patient))

function openExamPreview(row) {
  Object.assign(preview, { title: '健康体检报告', html: examSheet(row), kind: 'exam' })
  modal.value = 'exam-preview'
}

const printExam = (row) => printReport('健康体检报告', examPrintHtml(row, data.value.patient, data.value.profile))
</script>

<template>
  <section class="portal-hero" :class="{ compact: page === 'booking', 'hero-home': page === 'home' }">
    <div>
      <h1>{{ title }}</h1>
      <p v-if="['home', 'reports'].includes(page)">校园健康服务随时在线</p>
    </div>
    <img v-if="page !== 'booking'" :src="clinic" alt="">
    <PortalTabs v-if="page === 'visits'" v-model="tab" class="hero-tabs" label="就诊时间"
      :options="[['all','全部时间'],['week','近一周'],['month','近一月'],['quarter','近三月']]" />
  </section>

  <template v-if="page === 'home'">
    <nav class="portal-card portal-shortcuts" aria-label="快捷服务">
      <RouterLink v-for="[key, label, icon] in links" :key="label" :to="{ name: 'student', params: { page: key } }">
        <span class="shortcut-icon"><component :is="icon" :size="32" :stroke-width="1.8" /></span>{{ label }}
      </RouterLink>
    </nav>
    <div class="portal-grid equal">
      <PortalCard title="我的账单">
        <template #actions><button class="portal-text-btn" @click="go('billing')">全部账单 <ChevronRight :size="16" /></button></template>
        <ul class="portal-list home-bills">
          <li v-for="row in (pendingBills.length ? pendingBills : data.bills).slice(0, 3)" :key="row.id">
            <div><time>{{ row.day }}</time><span>{{ row.department }} · {{ row.item }}</span></div>
            <strong>{{ cash(row.amount) }}</strong>
            <button v-if="row.status === 'pending'" class="portal-btn primary tiny" @click="pay([row])">立即支付</button>
            <button v-else class="portal-text-btn" @click="showReceipt(row)">{{ billStatus[row.status] }}</button>
          </li>
          <li v-if="!data.bills.length" class="portal-empty">暂无账单</li>
        </ul>
      </PortalCard>
      <PortalCard title="校医院公告">
        <ul class="portal-list notice-list">
          <li v-for="notice in data.notices" :key="notice.id">
            <button @click="selectedNotice = notice; modal = 'notice'"><CirclePlus :size="17" />{{ notice.title }}<ChevronRight :size="16" /></button>
          </li>
        </ul>
      </PortalCard>
    </div>
    <button class="portal-card portal-tip" @click="modal = 'tip'">
      <Info :size="21" /> <span><strong>健康提示</strong>　勤洗手、常通风、出现发热症状请及时就医</span><ChevronRight :size="17" />
    </button>
  </template>

  <template v-else-if="page === 'booking'">
    <form class="portal-card portal-filter" aria-label="预约筛选" @submit.prevent="searchBookings">
      <select v-model="filters.department" aria-label="科室" @change="filters.doctor = ''"><option value="">科室</option><option v-for="name in bookingDepartments" :key="name">{{ name }}</option></select>
      <select v-model="filters.doctor" aria-label="医生"><option value="">医生</option><option v-for="name in doctors" :key="name">{{ name }}</option></select>
      <select v-model="filters.day" aria-label="日期"><option value="">日期</option><option v-for="day in days" :key="day">{{ day }}</option></select>
      <select v-model="filters.shift" aria-label="时间"><option value="">时间</option><option>上午</option><option>下午</option></select>
      <button class="portal-btn primary">查询可预约号源</button>
    </form>
    <div class="portal-grid">
      <PortalCard title="预约挂号">
        <div class="portal-table-wrap"><table class="portal-table">
          <thead><tr><th>科室</th><th>医生</th><th>职称</th><th>日期</th><th>上午</th><th>下午</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="row in bookingRows" :key="row.key">
              <td>{{ row.department }}</td><td>{{ row.doctor }}</td><td>{{ row.doctor === '刘医生' ? '副主任医师' : '主治医师' }}</td>
              <td>{{ row.day }}</td>
              <td :class="{ 'text-teal': available(row.times['上午']) }">{{ available(row.times['上午']) ? '有号' : '无号' }}</td>
              <td :class="{ 'text-teal': available(row.times['下午']) }">{{ available(row.times['下午']) ? '有号' : '无号' }}</td>
              <td><button class="portal-btn primary tiny" :disabled="!available(row.times['上午']) && !available(row.times['下午'])" @click="openBooking(row)">预约</button></td>
            </tr>
            <tr v-if="!bookingRows.length"><td colspan="7" class="portal-empty">没有符合条件的号源</td></tr>
          </tbody>
        </table></div>
      </PortalCard>
      <PortalCard title="就诊须知"><ul class="portal-list advice-list"><li v-for="tip in visitTips" :key="tip"><CirclePlus :size="18" />{{ tip }}</li></ul></PortalCard>
    </div>
  </template>

  <div v-else-if="page === 'visits'" class="portal-grid">
    <PortalCard title="就诊记录">
      <div class="portal-table-wrap"><table class="portal-table">
        <thead><tr><th>就诊时间</th><th>科室</th><th>医生</th><th>主诉</th><th>诊断</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="row in myVisits" :key="row.id">
            <td>{{ row.day }}<small v-if="row.status === 'waiting'">{{ row.shift }}</small></td><td>{{ row.department }}</td>
            <td>{{ row.doctor }}</td><td>{{ row.complaint }}</td><td>{{ row.diagnosis || '—' }}</td>
            <td><span class="portal-status" :class="row.status">{{ visitStatus[row.status] }}</span></td>
            <td><div class="portal-actions"><button class="portal-text-btn" @click="selectedVisitId = row.id; modal = 'visit'">就诊进度</button><button v-if="row.status === 'waiting'" class="portal-text-btn" @click="selectedVisitId = row.id; modal = 'cancel-booking'">取消预约</button></div></td>
          </tr>
          <tr v-if="!myVisits.length"><td colspan="7" class="portal-empty">该时段暂无就诊记录</td></tr>
        </tbody>
      </table></div>
    </PortalCard>
    <PortalCard title="当前就诊提醒">
      <ul class="portal-list advice-list">
        <li v-for="row in data.visits.filter((item) => item.status === 'waiting').slice(0, 3)" :key="row.id"><CalendarDays :size="18" />{{ row.day }} {{ row.shift }} · {{ row.department }} {{ row.doctor }}</li>
        <li v-if="data.profile.followup && data.profile.followup >= data.day"><CalendarDays :size="18" />下次建议复诊　{{ data.profile.followup }}</li>
        <li><CirclePlus :size="18" />携带校园卡与既往病历</li><li><CirclePlus :size="18" />如有发热、咳嗽请提前说明</li>
      </ul>
      <div class="portal-card-actions"><button class="portal-btn primary" :disabled="!myVisits.length" @click="exportVisits">导出就诊记录</button></div>
    </PortalCard>
  </div>

  <template v-else-if="page === 'billing'">
    <p v-if="focusedBill" class="portal-line portal-details"><span>本次查看 · {{ focusedBill.item }}</span><RouterLink class="portal-text-btn" to="/student/billing">查看全部账单</RouterLink></p>
    <PortalCard><PortalTabs v-model="tab" label="账单状态" :options="billTabs" /></PortalCard>
    <div class="portal-grid">
      <PortalCard :title="tab === 'pending' ? '待缴费账单' : '门诊账单'">
        <div class="portal-table-wrap"><table class="portal-table">
          <thead><tr><th>账单编号</th><th>项目</th><th>科室</th><th>费用</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="row in billRows" :key="row.id">
              <td>{{ row.code || row.id }}</td><td>{{ row.item }}</td><td>{{ row.department }}</td><td>{{ cash(row.amount) }}</td>
              <td><span class="portal-status" :class="row.status">{{ billStatus[row.status] }}</span></td>
              <td><button v-if="row.status === 'pending'" class="portal-text-btn" @click="pay([row])">立即支付</button>
                <button v-else class="portal-text-btn" @click="showReceipt(row)">{{ row.receipt_id ? '查看凭证' : '账单详情' }}</button></td>
            </tr>
            <tr v-if="!billRows.length"><td colspan="6" class="portal-empty">暂无对应账单</td></tr>
          </tbody>
        </table></div>
      </PortalCard>
      <PortalCard title="支付信息">
        <div class="portal-copy"><p>合计待支付　<strong>{{ cash(total) }}</strong></p><p>支付方式　校园卡 / 微信 / 支付宝</p></div>
        <div class="portal-card-actions"><button class="portal-btn primary wide" :disabled="!pendingBills.length" @click="pay(pendingBills)">确认支付</button><small>支付后可在缴费记录中查看凭证</small></div>
      </PortalCard>
    </div>
  </template>

  <div v-else-if="page === 'reports'" class="portal-grid report-grid">
    <PortalCard title="检查报告">
      <PortalTabs v-model="tab" label="报告状态" :options="[['all','全部报告'],['unread','待查看'],['read','已查看']]" />
      <div class="report-list">
        <article v-for="row in reportList" :key="row.id" class="report-row" :class="{ chosen: report && report.id === row.id }"
          role="button" tabindex="0" @click="selectedReport = row.id" @keydown.enter="selectedReport = row.id">
          <span class="report-row-main">
            <strong>{{ row.name }}<span v-if="row.result && !row.viewed" class="report-new">新</span></strong>
            <small>{{ row.day }} · {{ row.department }}</small>
          </span>
          <span class="report-chip" :class="row.result ? 'done' : 'pending'">{{ row.result ? '已出报告' : '待审核' }}</span>
          <span class="report-row-actions">
            <button class="portal-text-btn" :disabled="pending" @click.stop="viewReport(row)">查看</button>
            <button class="portal-text-btn" :disabled="!row.result" @click.stop="openCheckPreview(row)">预览</button>
            <button class="portal-text-btn" :disabled="!row.result" @click.stop="printCheck(row)">打印</button>
          </span>
        </article>
        <p v-if="!reportList.length" class="portal-empty">暂无对应报告</p>
      </div>
    </PortalCard>
    <PortalCard title="报告详情">
      <template v-if="report">
        <div class="report-detail-head">
          <div><h3>{{ report.name }}报告</h3><small>{{ report.day }} · {{ report.department }} · 编号 {{ report.id }}</small></div>
          <span class="report-chip" :class="report.result ? 'done' : 'pending'">{{ report.result ? '报告已发布' : '报告待审核' }}</span>
        </div>
        <div class="report-body">
          <h4>检查结果</h4>
          <p class="preline">{{ report.result || '报告待审核，审核完成后可查看结果。' }}</p>
          <h4 v-if="report.remark && report.result">医师备注</h4>
          <p v-if="report.remark && report.result" class="portal-note">{{ report.remark }}</p>
        </div>
        <div class="portal-card-actions report-actions">
          <button class="portal-btn" :disabled="!report.result" @click="openCheckPreview(report)">预览报告</button>
          <button class="portal-btn primary" :disabled="!report.result" @click="printCheck(report)">打印报告</button>
          <button v-if="!report.result" class="portal-btn wide" :disabled="pending" @click="viewReport(report, true)">查看审核状态</button>
        </div>
      </template>
      <p v-else class="portal-empty">暂无报告可查看</p>
    </PortalCard>
  </div>

  <template v-else-if="page === 'vaccines'">
    <PortalTabs v-model="tab" class="portal-under-tabs" label="接种记录" :options="[['available','可预约疫苗'],['records','我的接种记录']]" />
    <div class="portal-grid">
      <PortalCard>
        <div class="portal-table-wrap"><table class="portal-table">
          <thead><tr><th>疫苗名称</th><th>{{ tab === 'available' ? '适用人群' : '状态' }}</th><th>接种时间</th><th>地点</th><th>操作</th></tr></thead>
          <tbody v-if="tab === 'available'">
            <tr v-for="row in data.vaccines" :key="row.id">
              <td><span class="inline-icon"><Leaf :size="17" />{{ row.name }}</span></td><td>{{ row.audience }}</td><td>{{ row.day }}</td><td>{{ row.location }}</td>
              <td><button class="portal-text-btn" :disabled="!vaccineOptions.some((item) => item.id === row.id)" @click="openVaccine(row.id)">
                {{ data.vaccinations.some((item) => item.vaccine_id === row.id) ? '已预约' : row.day < data.day ? '已截止' : '预约' }}
              </button></td>
            </tr>
          </tbody>
          <tbody v-else>
            <tr v-for="row in data.vaccinations" :key="row.vaccine_id">
              <td>{{ data.vaccines.find((item) => item.id === row.vaccine_id)?.name }}</td>
              <td>{{ row.day >= data.day ? '已预约' : '预约日期已过' }}</td><td>{{ row.day }}</td><td>校医院预防接种门诊</td>
              <td><button v-if="row.day >= data.day" class="portal-text-btn" @click="vaccineId = row.vaccine_id; modal = 'cancel-vaccine'">取消预约</button><span v-else>—</span></td>
            </tr>
            <tr v-if="!data.vaccinations.length"><td class="portal-empty" colspan="5">暂无接种预约记录</td></tr>
          </tbody>
        </table></div>
      </PortalCard>
      <PortalCard title="接种须知">
        <ul class="portal-list advice-list"><li v-for="tip in vaccineTips" :key="tip"><CirclePlus :size="18" />{{ tip }}</li></ul>
        <div class="portal-card-actions"><button class="portal-btn primary wide" :disabled="!vaccineOptions.length" @click="openVaccine()">立即预约</button></div>
      </PortalCard>
    </div>
  </template>

  <template v-else-if="page === 'profile'">
    <PortalCard><div class="portal-profile-banner">
      <p><span>姓名</span><strong>{{ data.user.name }}</strong></p>
      <p><span>性别</span><strong>{{ data.profile.gender || '—' }}</strong></p>
      <p><span>年龄</span><strong>{{ data.profile.age ? data.profile.age + '岁' : '—' }}</strong></p>
      <p><span>患者编号</span><strong>{{ data.patient.campus_id }}</strong></p>
      <p><span>过敏史</span><strong>{{ data.profile.allergy || '—' }}</strong></p>
      <p><span>血型</span><strong>{{ data.profile.blood || '—' }}</strong></p>
      <p><span>院系</span><strong>{{ data.profile.faculty || '—' }}</strong></p>
    </div></PortalCard>
    <div class="portal-grid three">
      <PortalCard title="既往病史"><ul class="portal-list advice-list"><li v-for="item in diagnosisHistory" :key="item"><HeartPulse :size="18" />{{ item }}</li><li v-if="!diagnosisHistory.length">暂无既往病史</li></ul></PortalCard>
      <PortalCard title="健康指标"><ul class="portal-list advice-list">
        <li><HeartPulse :size="18" />身高　{{ data.profile.height ? data.profile.height + ' cm' : '—' }}</li>
        <li><HeartPulse :size="18" />体重　{{ data.profile.weight ? data.profile.weight + ' kg' : '—' }}</li>
        <li><HeartPulse :size="18" />血压　{{ data.profile.pressure ? data.profile.pressure + ' mmHg' : '—' }}</li>
      </ul></PortalCard>
      <PortalCard title="健康建议"><ul class="portal-list advice-list"><li v-for="item in ['保持规律作息','适量进行有氧运动','季节交替注意预防感冒']" :key="item"><CirclePlus :size="18" />{{ item }}</li></ul></PortalCard>
    </div>
    <div class="portal-standalone-action"><button class="portal-btn primary" @click="editProfile">更新个人健康信息</button></div>
    <PortalCard title="体检结果与建议"><div class="portal-copy exam-list">
      <article v-for="row in data.exams.filter((exam) => exam.completed)" :key="row.day" class="portal-details exam-card">
        <div class="exam-card-head">
          <div><h3>{{ row.day }} · {{ row.details.package || '健康体检' }}</h3><small>校医院体检中心 · 已完成</small></div>
          <span class="report-chip done">可打印</span>
        </div>
        <div class="exam-metrics">
          <p v-for="[key, label, unit] in [['height','身高','cm'],['weight','体重','kg'],['pressure','血压','mmHg'],['vision','视力',''],['blood_test','血常规',''],['liver','肝功能',''],['ecg','心电图',''],['urine','尿常规',''],['chest','胸部 X 光','']]" :key="key">
            <span>{{ label }}</span><strong>{{ row.details[key] ? row.details[key] + (unit ? ' ' + unit : '') : '—' }}</strong>
          </p>
        </div>
        <p>总体结论　{{ row.conclusion }}</p><p>建议　{{ row.advice }}</p>
        <div class="exam-actions">
          <button class="portal-btn" @click="openExamPreview(row)">预览体检报告</button>
          <button class="portal-btn primary" @click="printExam(row)">打印体检报告</button>
        </div>
      </article>
      <p v-if="!data.exams.some((exam) => exam.completed)">暂无已完成体检</p>
    </div></PortalCard>
  </template>

  <PortalCard v-else-if="page === 'consult'" title="我的问诊">
    <template #actions><button class="portal-btn primary" @click="modal = 'consult'">发起问诊</button></template>
    <div class="portal-copy">
      <p v-if="!data.consults.length" class="portal-empty">暂无在线问诊记录</p>
      <article v-for="row in data.consults" :key="row.id" class="portal-consult">
        <div class="portal-line"><strong>{{ row.department }}</strong><span>{{ row.day }} · {{ row.answer ? '已回复' : '待回复' }}</span></div>
        <p class="preline">{{ row.question }}</p>
        <p v-if="row.answer" class="portal-note preline">医生回复　{{ row.answer }}</p>
      </article>
    </div>
  </PortalCard>

  <PortalCard v-else-if="page === 'account'" title="患者信息">
    <div class="portal-profile-banner">
      <p><span>姓名</span><strong>{{ data.patient.name }}</strong></p>
      <p><span>患者编号</span><strong>{{ data.patient.campus_id }}</strong></p>
      <p><span>患者身份</span><strong>{{ data.patient.identity_label || '—' }}</strong></p>
      <p><span>登录账号</span><strong>{{ data.user.account.slice(0, 3) + '***********' + data.user.account.slice(-4) }}</strong></p>
    </div>
    <div class="portal-card-actions paired">
      <button class="portal-btn" @click="go('profile')">查看健康档案</button>
      <button class="portal-btn" @click="go('receipts')">查看缴费记录</button>
    </div>
  </PortalCard>

  <PortalCard v-else-if="page === 'receipts'" title="缴费记录">
    <div class="portal-table-wrap"><table class="portal-table">
      <thead><tr><th>缴费时间</th><th>项目</th><th>金额</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in data.bills.filter((item) => item.status !== 'pending')" :key="row.id">
        <td>{{ data.receipts.find((item) => item.id === row.receipt_id)?.day || row.day }}</td><td>{{ row.department }} · {{ row.item }}</td><td>{{ cash(row.amount) }}</td><td>{{ billStatus[row.status] }}</td>
        <td><button class="portal-text-btn" @click="showReceipt(row)">{{ row.receipt_id ? '查看凭证' : '账单详情' }}</button></td>
      </tr><tr v-if="!data.bills.some((item) => item.status !== 'pending')"><td colspan="5" class="portal-empty">暂无缴费记录</td></tr></tbody>
    </table></div>
  </PortalCard>

  <PayModal v-if="modal === 'pay'" :rows="payment" @close="modal = ''" @paid="paid" />
  <PortalModal v-else-if="modal === 'booking'" title="确认预约挂号" @close="modal = ''">
    <form class="portal-form" @submit.prevent="book">
      <p>{{ bookingRow.department }} · {{ bookingRow.doctor }} · {{ bookingRow.day }}</p>
      <label>预约时段<select v-model="shift" required><option value="">请选择时段</option><option v-for="time in ['上午','下午'].filter((item) => available(bookingRow.times[item]))" :key="time">{{ time }}</option></select></label>
      <label>主诉<textarea v-model.trim="complaint" required maxlength="300" placeholder="请简要说明就诊原因"></textarea></label>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">确认预约</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="(modal === 'cancel-booking' || modal === 'visit') && selectedVisit" :title="modal === 'visit' ? '就诊进度' : '取消预约'" @close="modal = ''">
    <div class="portal-details">
      <p>{{ selectedVisit.day }} {{ selectedVisit.shift }} · {{ selectedVisit.department }} · {{ selectedVisit.doctor }}</p>
      <p>主诉　{{ selectedVisit.complaint }}</p><p>诊断　{{ selectedVisit.diagnosis || '—' }}</p><p>状态　{{ visitStatus[selectedVisit.status] }}</p>
      <p v-if="visitNote">病史　{{ visitNote.history }}</p><p v-if="visitNote">处理意见　{{ visitNote.plan }}</p>
    </div>
    <div v-if="modal === 'visit'" class="portal-visit-progress">
      <section v-if="visitBills.length" class="portal-details">
        <h3>本次费用</h3>
        <div v-for="bill in visitBills" :key="bill.id" class="portal-visit-step">
          <span><strong>{{ bill.item }}</strong><small>{{ cash(bill.amount) }} · {{ billStatus[bill.status] }}</small></span>
          <RouterLink class="portal-text-btn" :to="{ path: '/student/billing', query: { bill: bill.id } }">{{ bill.status === 'pending' ? '前往缴费' : '查看账单' }}</RouterLink>
        </div>
      </section>
      <section v-if="visitOrders.length" class="portal-details">
        <h3>处方与取药</h3>
        <div v-for="order in visitOrders" :key="order.id" class="portal-visit-step">
          <span><strong>{{ orderState(order) }}</strong>
            <small v-for="item in order.items" :key="item.drug_id">{{ item.name }} × {{ item.quantity }}{{ item.unit }} · {{ item.days }} 天<br>{{ item.instructions }}</small>
            <small v-if="order.status === 'paid' && !order.awaiting_stock && !order.refund_requested_at">取药窗口 · 3号窗口</small>
          </span>
        </div>
      </section>
      <section v-if="visitReports.length" class="portal-details">
        <h3>检查与报告</h3>
        <div v-for="check in visitReports" :key="check.id" class="portal-visit-step">
          <span><strong>{{ check.name }}</strong><small>{{ check.department }} · {{ checkState(check) }}</small></span>
          <RouterLink v-if="check.result" class="portal-text-btn" :to="{ path: '/student/reports', query: { report: check.id } }">查看报告</RouterLink>
          <RouterLink v-else-if="checkState(check) === '检查待缴费'" class="portal-text-btn" :to="{ path: '/student/billing', query: { bill: 'CK-' + check.id } }">缴纳检查费</RouterLink>
        </div>
      </section>
    </div>
    <div v-if="modal === 'cancel-booking'" class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending" @click="cancelBooking">确认取消</button></div>
  </PortalModal>
  <PortalModal v-else-if="modal === 'vaccine' || modal === 'cancel-vaccine'" :title="modal === 'vaccine' ? '预约接种' : '取消接种预约'" @close="modal = ''">
    <form class="portal-form" @submit.prevent="saveVaccine(modal === 'cancel-vaccine')">
      <label v-if="modal === 'vaccine'">疫苗<select v-model="vaccineId" required><option v-for="row in vaccineOptions" :key="row.id" :value="row.id">{{ row.name }}</option></select></label>
      <p v-if="vaccine">{{ vaccine.name }} · {{ vaccine.day }} · {{ vaccine.location }}</p>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending || !vaccineId">{{ modal === 'vaccine' ? '确认预约' : '确认取消' }}</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal === 'report' && report" :title="report.name + '报告'" @close="modal = ''">
    <div class="portal-details"><p>{{ report.day }} · {{ report.department }}</p><p class="preline">{{ report.result || '报告待审核，审核完成后可查看结果。' }}</p><p v-if="report.result && report.remark">{{ report.remark }}</p></div>
    <div v-if="report.result" class="portal-dialog-actions">
      <button class="portal-btn" @click="openCheckPreview(report)">预览完整报告</button>
      <button class="portal-btn primary" @click="printCheck(report)">打印报告</button>
    </div>
  </PortalModal>
  <PortalModal v-else-if="modal === 'report-preview'" :title="preview.title" wide @close="modal = ''">
    <div class="report-preview"><div class="report-preview-sheet" v-html="preview.html"></div></div>
    <div class="portal-dialog-actions">
      <button class="portal-btn" @click="modal = ''">关闭</button>
      <button class="portal-btn primary" @click="printReport(preview.title, preview.html)">打印 / 另存为 PDF</button>
    </div>
  </PortalModal>
  <PortalModal v-else-if="modal === 'exam-preview'" title="健康体检报告预览" wide @close="modal = ''">
    <div class="report-preview"><div class="report-preview-sheet" v-html="preview.html"></div></div>
    <div class="portal-dialog-actions">
      <button class="portal-btn" @click="modal = ''">关闭</button>
      <button class="portal-btn primary" @click="printReport(preview.title, preview.html)">打印 / 另存为 PDF</button>
    </div>
  </PortalModal>
  <PortalModal v-else-if="modal === 'profile'" title="更新个人健康信息" @close="modal = ''">
    <form class="portal-form" @submit.prevent="saveProfile">
      <div class="portal-form-grid"><label v-for="[key, label] in fields" :key="key">{{ label }}<input v-model.trim="profileForm[key]" maxlength="80" :inputmode="['age','height','weight'].includes(key) ? 'decimal' : 'text'"></label></div>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">保存健康信息</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal === 'consult'" title="发起在线问诊" @close="modal = ''">
    <form class="portal-form" @submit.prevent="sendConsult">
      <label>科室<select v-model="consultForm.department"><option v-for="item in data.departments" :key="item">{{ item }}</option></select></label>
      <label>问题<textarea v-model.trim="consultForm.question" required maxlength="1000"></textarea></label>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">提交问诊</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal === 'receipt'" title="缴费凭证" @close="modal = ''">
    <div class="portal-details"><p v-for="(line, index) in receiptLines(selectedReceipt)" :key="index">{{ line }}</p></div>
    <div class="portal-dialog-actions"><button class="portal-btn primary" @click="printDocument('缴费凭证', receiptLines(selectedReceipt))">打印凭证</button></div>
  </PortalModal>
  <PortalModal v-else-if="modal === 'bill-detail'" title="账单详情" @close="modal = ''">
    <div class="portal-details"><p>{{ selectedReceipt.code || selectedReceipt.id }} · {{ selectedReceipt.department }} · {{ selectedReceipt.item }}</p><p>{{ cash(selectedReceipt.amount) }} · {{ billStatus[selectedReceipt.status] }}</p></div>
  </PortalModal>
  <PortalModal v-else-if="modal === 'notice'" :title="selectedNotice.title" @close="modal = ''">
    <p>{{ selectedNotice.text }}</p>
    <div v-if="selectedNotice.to" class="portal-dialog-actions"><button class="portal-btn primary" @click="go(selectedNotice.to)">前往办理</button></div>
  </PortalModal>
  <PortalModal v-else-if="modal === 'tip'" title="健康提示" @close="modal = ''">
    <p>勤洗手、常通风，出现发热症状请及时就医。</p>
    <div class="portal-dialog-actions"><button class="portal-btn primary" @click="go('booking')">预约挂号</button></div>
  </PortalModal>
</template>
