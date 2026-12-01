<script setup>
import { computed, reactive, ref, watch } from 'vue'
import PortalCard from './PortalCard.vue'
import PortalModal from './PortalModal.vue'
import { act, available, data, pending } from './store'

const first = data.value.schedule.find((row) => row.id === 'portal-int-am') || data.value.schedule[0]
const filter = reactive({ department: first?.department || '内科', day: first?.day || data.value.day, doctor: first?.doctor || '' })
const modal = ref('')
const entry = reactive({ department: '', day: '', doctor: '', shift: '上午', capacity: 15 })
const adjustment = reactive({ id: '', quantity: 1, request_id: '' })
const shifts = ['上午', '下午']
const weekdays = ['星期一','星期二','星期三','星期四','星期五','星期六','星期日']
const doctors = computed(() => [...new Set(data.value.schedule.filter((row) => row.department === filter.department).map((row) => row.doctor))])
const calendar = computed(() => {
  if (!filter.day) return []
  const date = new Date(filter.day + 'T12:00:00Z')
  const days = []
  const position = (date.getUTCDay() + 6) % 7
  date.setUTCDate(date.getUTCDate() - position)
  for (const [index, label] of weekdays.entries()) {
    days.push({ day: date.toISOString().slice(0, 10), label, index })
    date.setUTCDate(date.getUTCDate() + 1)
  }
  return days
})
const daySchedules = computed(() => data.value.schedule.filter((row) =>
  row.department === filter.department && row.day === filter.day && (!filter.doctor || filter.doctor === row.doctor)))
const sum = (key) => daySchedules.value.reduce((total, row) => total + row[key], 0)
const remaining = computed(() => daySchedules.value.reduce((total, row) => total + available(row), 0))
const slot = computed(() => daySchedules.value.find((row) => row.id === adjustment.id))
const audit = computed(() => data.value.quotaLog.filter((row) => daySchedules.value.some((item) => item.id === row.schedule_id)))

watch(() => filter.department, () => { if (!doctors.value.includes(filter.doctor)) filter.doctor = '' })

function calendarRows(day, shift) {
  return data.value.schedule.filter((row) => row.day === day && row.shift === shift && row.department === filter.department)
}

function selectDay(day, doctor = '') {
  filter.day = day
  filter.doctor = doctor
}

function openNew() {
  Object.assign(entry, { department: filter.department, doctor: filter.doctor, day: filter.day || data.value.day, shift: '上午', capacity: 15 })
  modal.value = 'new'
}

async function add() {
  if (await act('schedule', entry, '排班已新增')) {
    Object.assign(filter, { department: entry.department, day: entry.day, doctor: entry.doctor })
    modal.value = ''
  }
}

function openAdjustment(action) {
  adjustment.id = daySchedules.value.find((row) => !row.closed)?.id || ''
  adjustment.quantity = 1
  adjustment.request_id = crypto.randomUUID()
  modal.value = action
}

async function adjust() {
  if (await act('quota', { ...adjustment, action: modal.value }, modal.value === 'freeze' ? '号源已冻结' : '号源已释放')) modal.value = ''
}
</script>

<template>
  <header class="staff-heading"><h1>排班与号源管理</h1><button class="portal-btn primary" @click="openNew">新增排班</button></header>
  <div class="portal-grid staff-grid">
    <PortalCard title="排班表">
      <div class="portal-filter schedule-filter">
        <label>科室选择<select v-model="filter.department"><option v-for="name in data.departments" :key="name">{{ name }}</option></select></label>
        <label>日期<input type="date" v-model="filter.day"></label>
        <label>医生<select v-model="filter.doctor"><option value="">全部医生</option><option v-for="name in doctors" :key="name">{{ name }}</option></select></label>
      </div>
      <div class="portal-table-wrap"><table class="portal-table schedule-table">
        <thead><tr><th>时段</th><th v-for="item in calendar" :key="item.day" :class="{ 'row-selected': item.day === filter.day }"><button class="portal-text-btn" @click="selectDay(item.day)">{{ item.label }}<small>{{ item.day.slice(5) }}</small></button></th></tr></thead>
        <tbody>
          <tr v-for="shift in [...shifts,'夜间']" :key="shift">
            <th scope="row">{{ shift }}</th>
            <td v-for="item in calendar" :key="item.day" :class="{ 'row-selected': item.day === filter.day }">
              <button v-for="row in calendarRows(item.day, shift)" :key="row.id" class="portal-text-btn calendar-entry" @click="selectDay(item.day, row.doctor)">{{ row.doctor }}<small>{{ row.closed ? '已关闭' : '余 ' + available(row) }}</small></button>
              <span v-if="!calendarRows(item.day, shift).length" class="portal-muted">停诊</span>
            </td>
          </tr>
        </tbody>
      </table></div>
    </PortalCard>
    <div class="portal-stack">
      <PortalCard title="号源设置">
        <div class="portal-copy">
          <p>当日开放号源　<strong>{{ sum('capacity') - sum('frozen') }}</strong></p>
          <p>已预约　<strong>{{ sum('booked') }}</strong></p>
          <p>剩余号源　<strong>{{ remaining }}</strong></p>
          <p>冻结号源　<strong>{{ sum('frozen') }}</strong></p>
          <p v-if="daySchedules.length" class="portal-note">{{ daySchedules.map((row) => row.shift + ' ' + row.capacity + ' 个').join(' / ') }}</p>
        </div>
        <div class="portal-card-actions paired">
          <button class="portal-btn primary" :disabled="!daySchedules.some((row) => !row.closed)" @click="openAdjustment('release')">释放号源</button>
          <button class="portal-btn" :disabled="!remaining" @click="openAdjustment('freeze')">冻结号源</button>
        </div>
      </PortalCard>
      <PortalCard title="号源调整记录">
        <ul class="portal-list advice-list">
          <li v-for="row in audit.slice(0, 8)" :key="row.id"><span>{{ row.day }}</span><span>{{ row.action }}</span><strong>{{ row.quantity }}</strong></li>
          <li v-if="!audit.length" class="portal-empty">暂无调整记录</li>
        </ul>
      </PortalCard>
    </div>
  </div>

  <PortalModal v-if="modal === 'new'" title="新增排班" @close="modal = ''">
    <form class="portal-form" @submit.prevent="add">
      <div class="portal-form-grid">
        <label>科室<select v-model="entry.department"><option v-for="name in data.departments" :key="name">{{ name }}</option></select></label>
        <label>医生<input v-model.trim="entry.doctor" required maxlength="40"></label>
        <label>日期<input type="date" v-model="entry.day" :min="data.day" required></label>
        <label>时段<select v-model="entry.shift"><option v-for="shift in shifts" :key="shift">{{ shift }}</option></select></label>
        <label>号源数<input type="number" v-model.number="entry.capacity" min="1" max="300" required></label>
      </div>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending">保存排班</button></div>
    </form>
  </PortalModal>
  <PortalModal v-else-if="modal" :title="modal === 'freeze' ? '冻结号源' : '释放号源'" @close="modal = ''">
    <form class="portal-form" @submit.prevent="adjust">
      <label>排班<select v-model="adjustment.id" required><option v-for="row in daySchedules.filter((item) => !item.closed)" :key="row.id" :value="row.id">{{ row.shift }} · {{ row.doctor }} · 剩余 {{ available(row) }}</option></select></label>
      <label>号源数量<input type="number" v-model.number="adjustment.quantity" min="1" :max="modal === 'freeze' ? available(slot) : 300" required></label>
      <p v-if="modal === 'release'" class="portal-note">优先恢复冻结的号源，超出冻结数量的部分将增加该时段容量。</p>
      <div class="portal-dialog-actions"><button class="portal-btn primary" :disabled="pending || !slot || (modal === 'freeze' && !available(slot))">{{ modal === 'freeze' ? '确认冻结' : '确认释放' }}</button></div>
    </form>
  </PortalModal>
</template>
