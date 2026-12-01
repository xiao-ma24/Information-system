<script setup>
import { computed, reactive, ref, watch } from 'vue'
import PortalCard from './PortalCard.vue'
import PortalModal from './PortalModal.vue'
import { act, data, pending } from './store'

const actualDay = data.value.day
const day = ref(actualDay)
const query = ref('')
const selectedId = ref(data.value.patients.find((row) => row.campus_id === '20230101')?.id || '')
const chosen = computed(() => data.value.patients.find((row) => row.id === selectedId.value))
const showPatients = ref(false)
const candidates = computed(() => data.value.patients.filter((row) => [row.name, row.campus_id].some((value) => value.includes(query.value))))
const record = ref(null)
const current = computed(() => data.value.exams.find((row) => row.patient_id === selectedId.value && row.day === day.value))
const form = reactive({ details: {}, conclusion: '', advice: '' })
const allFields = [
  ['height','身高','160–175 cm','cm'], ['weight','体重','45–60 kg','kg'], ['pressure','血压','90–140 / 60–90','mmHg'],
  ['vision','视力','4.8–5.1','—'], ['blood_test','血常规','无明显异常','—'],
  ['liver','肝功能','结合检验结果','—'], ['ecg','心电图','结合检查结果','—'],
  ['urine','尿常规','结合检验结果','—'], ['chest','胸部 X 光','结合影像结果','—'],
]
const fields = computed(() => {
  const items = current.value?.details.items
  const requested = items?.flatMap((item) => ({ general: ['height','weight','pressure'], blood: ['blood_test'] }[item] || [item]))
  return allFields.filter(([key], index) => requested ? requested.includes(key) : index < 5)
})
const recordFields = computed(() => allFields.filter(([key]) => record.value?.details[key]))

watch([selectedId, day], () => {
  form.details = Object.fromEntries(allFields.map(([key]) => [key, current.value?.details[key] || '']))
  form.conclusion = current.value?.conclusion || ''
  form.advice = current.value?.advice || ''
}, { immediate: true })

function search() {
  if (candidates.value.length === 1) selectedId.value = candidates.value[0].id
  else showPatients.value = true
}

function pick(row) {
  selectedId.value = row.id
  query.value = ''
  showPatients.value = false
}

async function save(field) {
  await act('exam', { patient_id: selectedId.value, day: day.value, field, ...form }, field ? '检查结果已保存' : '体检记录已保存')
}
</script>

<template>
  <header class="staff-heading"><h1>体检信息录入</h1></header>
  <PortalCard title="患者体检登记">
    <div class="portal-copy"><label>待录入预约<select aria-label="待录入体检预约" @change="selectedId = $event.target.selectedOptions[0].dataset.patient || selectedId; day = $event.target.value || day"><option value="">选择患者预约</option><option v-for="row in data.exams.filter((exam) => !exam.completed)" :key="row.patient_id + row.day" :value="row.day" :data-patient="row.patient_id">{{ row.name }} · {{ row.day }} · {{ row.details.package }}</option></select></label></div>
    <form class="portal-filter exam-filter" @submit.prevent="search">
      <label>患者编号 / 姓名<input v-model.trim="query" placeholder="输入患者编号或姓名"></label>
      <label>体检日期<input type="date" v-model="day" required></label>
      <button class="portal-btn primary">查询患者</button>
    </form>
    <div v-if="chosen" class="portal-profile-banner short">
      <p><span>姓名</span><strong>{{ chosen.name }}</strong></p><p><span>患者编号</span><strong>{{ chosen.campus_id }}</strong></p>
      <p><span>性别</span><strong>{{ chosen.profile.gender || '—' }}</strong></p><p><span>年龄</span><strong>{{ chosen.profile.age || '—' }}</strong></p>
      <p><span>院系</span><strong>{{ chosen.profile.faculty || '—' }}</strong></p>
    </div>
  </PortalCard>
  <div class="portal-grid staff-grid">
    <PortalCard title="体检项目录入">
      <div class="portal-table-wrap"><table class="portal-table">
        <thead><tr><th>项目</th><th>检查结果</th><th>参考值</th><th>单位</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="[key, label, range, unit] in fields" :key="key">
            <th scope="row">{{ label }}</th><td><input class="portal-cell-input" v-model.trim="form.details[key]" :aria-label="label + '检查结果'" maxlength="100"></td>
            <td>{{ range }}</td><td>{{ unit }}</td><td><button class="portal-text-btn" :disabled="pending || !chosen || !day || !form.details[key]" @click="save(key)">保存</button></td>
          </tr>
        </tbody>
      </table></div>
    </PortalCard>
    <div class="portal-stack">
      <PortalCard title="体检结论">
        <form class="portal-form portal-copy" @submit.prevent="save()">
          <label>总体结论<input v-model.trim="form.conclusion" required maxlength="300"></label>
          <label>建议<textarea v-model.trim="form.advice" required maxlength="300"></textarea></label>
          <button class="portal-btn primary wide" :disabled="pending || !chosen || !day || fields.some(([key]) => !form.details[key])">保存录入</button>
        </form>
      </PortalCard>
      <PortalCard title="近期体检记录">
        <ul class="portal-list notice-list">
          <li v-for="row in data.exams.filter((item) => item.completed).slice(0, 6)" :key="row.patient_id + row.day">
            <button @click="record = row"><span>{{ row.day }}</span><strong>{{ row.name }}</strong><span class="text-teal">已录入</span></button>
          </li>
          <li v-if="!data.exams.some((item) => item.completed)" class="portal-empty">暂无记录</li>
        </ul>
      </PortalCard>
    </div>
  </div>

  <PortalModal v-if="showPatients" title="选择患者" @close="showPatients = false">
    <ul class="portal-list notice-list"><li v-for="row in candidates" :key="row.id"><button @click="pick(row)">{{ row.name }} · {{ row.campus_id }}</button></li></ul>
    <p v-if="!candidates.length" class="portal-empty">未找到匹配患者</p>
  </PortalModal>
  <PortalModal v-if="record" title="体检记录" @close="record = null">
    <div class="portal-details"><p>{{ record.name }} · {{ record.day }}</p><p v-for="[key, label, , unit] in recordFields" :key="key">{{ label }}　{{ record.details[key] }} {{ unit === '—' ? '' : unit }}</p><p>总体结论　{{ record.conclusion }}</p><p>建议　{{ record.advice }}</p></div>
    <div class="portal-dialog-actions"><button class="portal-btn primary" @click="selectedId = record.patient_id; day = record.day; record = null">载入记录</button></div>
  </PortalModal>
</template>
