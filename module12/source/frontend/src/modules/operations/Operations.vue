<script setup>
import { computed, reactive, ref } from 'vue'
import { ElDialog, ElMessageBox } from 'element-plus'
import { Activity, CalendarDays, ClipboardList, Plus, Stethoscope, Users } from 'lucide-vue-next'
import PageHeading from '../../components/PageHeading.vue'
import MetricCards from '../../components/MetricCards.vue'
import { state, submit, timestamp, today } from '../../clinic.js'

const show = ref(false)
const busy = ref(false)
const tab = ref('schedules')
const entry = reactive({ day: '', shift: '上午', department: '全科门诊', doctor: '', capacity: 20 })
const available = computed(() => state.schedules.filter((item) => !item.closed && item.day === state.overview.day))
const metrics = computed(() => [
  { label: '今日开放排班', value: available.value.length, unit: '班', icon: CalendarDays, color: 'teal' },
  { label: '今日剩余号源', value: available.value.reduce((total, item) => total + item.capacity - item.booked, 0), unit: '号', icon: Users, color: 'blue' },
  { label: '今日接诊中', value: state.overview.visits.active, unit: '人', icon: Stethoscope, color: 'mint' },
  { label: '最近操作记录', value: state.audit.length, unit: '条', icon: Activity, color: 'amber' },
])

function openSchedule() {
  Object.assign(entry, { day: today(), shift: '上午', department: '全科门诊', doctor: '', capacity: 20 })
  show.value = true
}

async function createSchedule() {
  busy.value = true
  try {
    if (await submit('/operations/schedules', entry, '排班已添加')) {
      show.value = false
      tab.value = 'schedules'
    }
  } finally { busy.value = false }
}

async function closeSchedule(item) {
  try {
    await ElMessageBox.confirm(`关闭 ${item.doctor} 医生 ${item.day} ${item.shift} 的新增挂号？已挂号患者仍可就诊。`,
      '关闭新增挂号', { confirmButtonText: '确认关闭', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  await submit(`/operations/schedules/${item.id}/close`, {}, '新增挂号已关闭')
}
</script>

<template>
  <PageHeading title="运营管理" description="管理门诊排班和号源，查询系统操作记录。">
    <button class="button primary" @click="openSchedule"><Plus :size="17" /> 新增排班</button>
  </PageHeading>
  <MetricCards :items="metrics" />
  <section class="surface data-panel">
    <div class="table-toolbar"><div class="toolbar-tabs" aria-label="运营工作区">
      <button :class="{ chosen: tab === 'schedules' }" :aria-pressed="tab === 'schedules'" @click="tab = 'schedules'"><CalendarDays :size="17" /> 医生排班</button>
      <button :class="{ chosen: tab === 'audit' }" :aria-pressed="tab === 'audit'" @click="tab = 'audit'"><ClipboardList :size="17" /> 操作记录</button>
    </div></div>
    <div v-if="tab === 'schedules'" class="table-scroll"><table class="data-table">
      <thead><tr><th>医生</th><th>科室</th><th>日期</th><th>时段</th><th>已挂号 / 号源</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="item in state.schedules" :key="item.id">
        <td><strong>{{ item.doctor }}</strong></td><td>{{ item.department }}</td><td>{{ item.day }}</td><td>{{ item.shift }}</td><td>{{ item.booked }} / {{ item.capacity }}</td>
        <td><span class="status-tag" :class="item.closed ? 'completed' : 'active'">{{ item.closed ? '已关闭' : '可挂号' }}</span></td>
        <td><button v-if="!item.closed" class="text-link" @click="closeSchedule(item)">关闭挂号</button><span v-else>—</span></td>
      </tr></tbody>
    </table><div v-if="!state.schedules.length" class="empty-state">暂无排班</div></div>
    <div v-else class="table-scroll"><table class="data-table">
      <thead><tr><th>时间</th><th>操作岗位</th><th>操作</th><th>对象</th></tr></thead>
      <tbody><tr v-for="item in state.audit" :key="item.id"><td>{{ timestamp(item.created_at) }}</td><td>{{ item.actor }}</td><td>{{ item.action }}</td><td>{{ item.target }}</td></tr></tbody>
    </table></div>
  </section>

  <ElDialog v-model="show" title="新增医生排班" width="min(480px, 92vw)">
    <form class="field-grid" @submit.prevent="createSchedule">
      <label>医生姓名<input v-model="entry.doctor" maxlength="40" required /></label>
      <label>科室<input v-model="entry.department" maxlength="40" required /></label>
      <label>日期<input v-model="entry.day" type="date" :min="today()" required /></label>
      <label>时段<select v-model="entry.shift" aria-label="时段"><option>上午</option><option>下午</option></select></label>
      <label class="span-two">号源数量<input v-model.number="entry.capacity" type="number" min="1" max="300" required /></label>
      <div class="form-actions span-two"><button type="button" class="button" @click="show = false">取消</button><button type="submit" class="button primary" :disabled="busy">保存排班</button></div>
    </form>
  </ElDialog>
</template>
