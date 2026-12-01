<script setup>
import { computed, onMounted, ref } from 'vue'
import { Download, IdCard, Plus, Search } from 'lucide-vue-next'
import { day, displayTime, key, label, options, request, role, session, teachingPost } from '../api'
import Overlay from '../components/Overlay.vue'
import Pager from '../components/Pager.vue'

const props = defineProps({ own: Boolean })
const me = ref()
const items = ref([])
const total = ref(0)
const page = ref(1)
const query = ref('')
const selected = ref(null)
const creating = ref(false)
const credential = ref(null)
const exporting = ref(false)
const correction = ref(null)
const correctionHistory = ref(null)
const appointments = ref(null)
const appointmentForm = ref({})
const revokeReasons = ref({})
const busy = ref(false)
const loading = ref(true)
const error = ref('')
const modalError = ref('')
const form = ref({})
const correctionFields = { emp_name: '姓名', post_level: '岗位等级', title_code: '职称代码', edu_level: '最高学历',
  phone: '联系电话', work_date: '参加工作日期', birth_date: '出生日期' }
const fields = computed(() => {
  const profile = props.own ? me.value : selected.value
  if (!profile) return {}
  const rows = {
    工号: profile.emp_id, 姓名: profile.emp_name, 所属机构: profile.org_name, 岗位类别: label('POST', profile.post_type),
    岗位类型: label('TEACHER_TYPE', profile.teacher_type), 岗位等级: profile.post_level, 职称代码: profile.title_code, 最高学历: profile.edu_level,
    参加工作日期: profile.work_date, 在职状态: label('EMP_STATUS', profile.emp_status),
    当前活动: [profile.active_leave && '请假中', profile.active_abroad && '出国境中'].filter(Boolean).join('、') || '—',
  }
  if ('phone' in profile) rows.联系电话 = profile.phone
  if ('birth_date' in profile) rows.出生日期 = profile.birth_date
  if ('salary' in profile) {
    const financeStatus = profile.finance_payroll_status
    const wageLabel = financeStatus ? '最近月度应发工资' : '最近月度实发工资'
    if (profile.salary != null) {
      rows[wageLabel] = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' }).format(profile.salary)
    } else {
      const pending = { ERROR: '暂未取得财务工资', PENDING: '等待首次同步' }
      rows[wageLabel] = pending[financeStatus] || '待财务提供'
    }
    rows.工资期间 = profile.salary_period
    if (financeStatus === 'ERROR' && profile.salary != null) rows.工资同步状态 = '财务同步暂不可用，当前显示上次结果'
  }
  return rows
})
async function load(nextPage = 1) {
  error.value = ''
  loading.value = true
  try {
    if (props.own) me.value = await request('/employees/me')
    else {
      const data = await request('/employees?' + new URLSearchParams({ q: query.value.trim(), page: nextPage }))
      items.value = data.items
      total.value = data.total
      page.value = nextPage
    }
  } catch (issue) { error.value = issue.message }
  finally { loading.value = false }
}
function begin() {
  form.value = { postType: '01', teacherType: '02', orgId: '', workDate: day(), effectiveDate: day(), requestKey: key() }
  modalError.value = ''
  creating.value = true
}
async function save() {
  busy.value = true
  modalError.value = ''
  try {
    const data = { ...form.value }
    if (!teachingPost(data.postType)) data.teacherType = null
    if (!data.birthDate) data.birthDate = null
    credential.value = await request('/employees', { method: 'POST', body: data })
    creating.value = false
    await load()
  } catch (issue) { modalError.value = issue.message }
  finally { busy.value = false }
}
async function detail(id) {
  error.value = ''
  try { selected.value = await request('/employees/' + id) }
  catch (issue) { error.value = issue.message }
}
function beginCorrection() {
  const person = selected.value
  modalError.value = ''
  correction.value = { id: person.emp_id, expectedVersion: person.edit_version, empName: person.emp_name,
    phone: person.phone || '', postLevel: person.post_level || '', titleCode: person.title_code || '',
    education: person.edu_level || '', workDate: person.work_date, birthDate: person.birth_date || '', reason: '' }
}
async function saveCorrection() {
  busy.value = true
  modalError.value = ''
  try {
    const { id, ...data } = correction.value
    data.birthDate ||= null
    selected.value = await request('/employees/' + id, { method: 'PATCH', body: data })
    correction.value = null
    await load(page.value)
  } catch (e) { modalError.value = e.message }
  finally { busy.value = false }
}
async function showCorrections() {
  modalError.value = ''
  try { correctionHistory.value = await request('/employees/' + selected.value.emp_id + '/corrections') }
  catch (e) { modalError.value = e.message }
}
async function showAppointments() {
  modalError.value = ''
  try {
    appointments.value = await request('/employees/' + selected.value.emp_id + '/appointments')
    appointmentForm.value = { validFrom: day(), validTo: day().slice(0,4) + '-12-31' }
  } catch (e) { modalError.value = e.message }
}
async function saveAppointment() {
  busy.value = true
  modalError.value = ''
  try {
    await request('/employees/' + selected.value.emp_id + '/appointments', { method:'POST',body:appointmentForm.value })
    await showAppointments()
  } catch (e) { modalError.value = e.message }
  finally { busy.value = false }
}
async function revokeAppointment(entry) {
  busy.value = true
  modalError.value = ''
  try {
    await request('/employees/' + selected.value.emp_id + '/appointments/' + entry.appointment_id + '/revoke', { method:'POST',body:{reason:revokeReasons.value[entry.appointment_id]} })
    appointments.value = await request('/employees/' + selected.value.emp_id + '/appointments')
  } catch (e) { modalError.value = e.message }
  finally { busy.value = false }
}
async function download() {
  busy.value = true
  modalError.value = ''
  try {
    const response = await request('/employees/export' + (query.value.trim() ? '?' + new URLSearchParams({ q: query.value.trim() }) : ''), { raw: true })
    const url = URL.createObjectURL(await response.blob())
    const element = document.createElement('a')
    element.href = url
    element.download = '教职工名册.xlsx'
    element.click()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    exporting.value = false
  } catch (issue) { modalError.value = issue.message }
  finally { busy.value = false }
}
onMounted(() => load())
</script>
<template>
  <header class="page-heading">
    <div><h1>{{ own ? '我的档案' : '人员档案' }}</h1><p>{{ own ? '查看个人基本信息、在职状态及最近月度工资。' : '按工号或姓名查找授权范围内的教职工。' }}</p></div>
    <div class="inline-options" v-if="!own">
      <RouterLink v-if="session.reference?.cloud_sync" :to="{ path: '/cloud', query: { table: 't_employee' } }" class="button">查看云端名册</RouterLink>
      <button class="button" @click="modalError = ''; exporting = true"><Download :size="16" /> 导出名册</button>
      <button v-if="role('HR')" class="button primary" @click="begin"><Plus :size="17" /> 人员建档</button>
    </div>
  </header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <section v-if="own" class="panel">
    <div class="panel-heading"><h2><IdCard :size="19" /> 基本资料</h2></div>
    <div class="panel-body">
      <dl v-if="me" class="detail-grid"><div v-for="(value, field) in fields" :key="field"><dt>{{ field }}</dt><dd>{{ value ?? '—' }}</dd></div></dl>
      <p v-else-if="loading" class="muted">正在查询本人档案…</p>
    </div>
  </section>
  <section v-else class="panel">
    <div class="panel-heading"><div><h2>教职工名册</h2><p>符合查询条件 {{ total }} 人</p></div></div>
    <form class="filters" @submit.prevent="load()">
      <label>姓名或工号<input v-model="query" maxlength="30" placeholder="搜索姓名或工号"></label>
      <button class="button"><Search :size="16" /> 查询</button>
      <button class="button" type="button" @click="query = ''; load()">重置</button>
    </form>
    <div class="table-wrap"><table>
      <thead><tr><th>工号</th><th>姓名</th><th>所属机构</th><th>岗位类别</th><th>在职状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="person in items" :key="person.emp_id">
        <td>{{ person.emp_id }}</td><td>{{ person.emp_name }}</td><td>{{ person.org_name }}</td>
        <td>{{ label('POST', person.post_type) }}</td><td>{{ label('EMP_STATUS', person.emp_status) }}</td>
        <td><button class="button" @click="detail(person.emp_id)">查看档案</button></td>
      </tr></tbody>
    </table></div>
    <div v-if="!items.length" class="empty">{{ loading ? '正在查询…' : '暂无符合条件的人员' }}</div>
    <Pager :page="page" :total="total" @change="load" />
  </section>
  <Overlay v-if="selected && !correction && !correctionHistory && !appointments" :title="selected.emp_name + '的档案'" @close="selected = null">
    <dl class="detail-grid"><div v-for="(value, field) in fields" :key="field"><dt>{{ field }}</dt><dd>{{ value ?? '—' }}</dd></div></dl>
    <p v-if="modalError" class="error" role="alert">{{ modalError }}</p>
    <div v-if="selected.edit_version != null" class="form-actions">
      <button class="button primary" @click="beginCorrection">更正档案</button>
      <button class="button" @click="showCorrections">更正记录</button>
      <button v-if="teachingPost(selected.post_type)" class="button" @click="showAppointments">行政任职依据</button>
    </div>
  </Overlay>
  <Overlay v-if="appointments" title="行政任职依据" :busy="busy" @close="appointments = null; modalError = ''">
    <p class="caption">由人事核对任职批准文件后登记。双肩挑模板按考核基准日核验有效期，并冻结依据副本。</p>
    <ol class="item-list"><li v-for="entry in appointments" :key="entry.appointment_id">
      <strong>{{ entry.position_name }} · {{ entry.approval_ref }}</strong>
      <small>{{ entry.valid_from }} 至 {{ entry.valid_to }} · {{ entry.revoked_at ? '已撤销：' + entry.revoke_reason : '已登记' }}</small>
      <form v-if="!entry.revoked_at" @submit.prevent="revokeAppointment(entry)" class="inline-options">
        <label>撤销原因<input v-model="revokeReasons[entry.appointment_id]" minlength="3" maxlength="250" required></label>
        <button class="button" :disabled="busy">撤销依据</button>
      </form>
    </li></ol>
    <form @submit.prevent="saveAppointment">
      <div class="fields">
        <label>行政任职名称<input v-model="appointmentForm.position" minlength="2" maxlength="80" required></label>
        <label>任职批准依据编号<input v-model="appointmentForm.approvalRef" minlength="3" maxlength="120" required></label>
        <label>有效开始日<input v-model="appointmentForm.validFrom" type="date" required></label>
        <label>有效结束日<input v-model="appointmentForm.validTo" type="date" required></label>
      </div>
      <p v-if="modalError" class="error" role="alert">{{ modalError }}</p>
      <div class="form-actions"><button class="button primary" :disabled="busy">登记任职依据</button></div>
    </form>
  </Overlay>
  <Overlay v-if="correction" title="更正人员档案" :busy="busy" @close="correction = null; modalError = ''">
    <form @submit.prevent="saveCorrection">
      <div class="fields">
        <label>姓名<input v-model="correction.empName" maxlength="30" required></label>
        <label>联系电话<input v-model="correction.phone" maxlength="20"></label>
        <label>岗位等级<input v-model="correction.postLevel" maxlength="4"></label>
        <label>职称代码<input v-model="correction.titleCode" maxlength="4"></label>
        <label>最高学历<input v-model="correction.education" maxlength="10"></label>
        <label>参加工作日期<input v-model="correction.workDate" type="date" :max="day()" required></label>
        <label>出生日期<input v-model="correction.birthDate" type="date"></label>
        <label class="span">更正原因<textarea v-model="correction.reason" minlength="3" maxlength="200" required /></label>
      </div>
      <p v-if="modalError" class="error" role="alert">{{ modalError }}</p>
      <div class="form-actions"><button class="button primary" :disabled="busy">保存更正</button></div>
    </form>
  </Overlay>
  <Overlay v-if="correctionHistory" title="档案更正记录" @close="correctionHistory = null">
    <p v-if="!correctionHistory.length" class="empty">暂无更正记录。</p>
    <ol v-else class="item-list"><li v-for="entry in correctionHistory" :key="entry.audit_id">
      <strong>{{ entry.operator_name || '系统' }} · {{ displayTime(entry.occurred_at) }}</strong>
      <p>{{ entry.details.reason }}</p>
      <small v-for="(change, field) in entry.details.changes" :key="field">
        {{ correctionFields[field] || field }}　{{ change.before ?? '空' }} → {{ change.after ?? '空' }}
      </small>
    </li></ol>
  </Overlay>
  <Overlay v-if="creating" title="人员建档与账号开通" :busy="busy" @close="creating = false">
    <p class="hint">填写已有入职批准依据。核验号使用 DEMO- 开头的虚构编码，建档后会生成一次性显示的临时密码。</p>
    <form @submit.prevent="save">
      <div class="fields">
        <label>姓名<input v-model="form.empName" required maxlength="30"></label>
        <label>虚构身份核验号<input v-model="form.identityCode" required maxlength="37" placeholder="DEMO-2026-XXXX"></label>
        <label>入职批准依据编号<input v-model="form.approvalRef" required maxlength="64" placeholder="例 DEMO-JOIN-001"></label>
        <label>所属机构<select v-model="form.orgId" required><option value="">请选择</option><option v-for="org in session.reference.organizations" :key="org.org_id" :value="org.org_id">{{ org.org_name }}</option></select></label>
        <label>岗位类别<select v-model="form.postType" required><option v-for="item in options('POST')" :key="item.code" :value="item.code">{{ item.name }}</option></select></label>
        <label v-if="teachingPost(form.postType)">教师岗位类型<select v-model="form.teacherType" required><option v-for="item in options('TEACHER_TYPE')" :key="item.code" :value="item.code">{{ item.name }}</option></select></label>
        <label>参加工作日期<input type="date" v-model="form.workDate" required></label>
        <label>入职生效日期<input type="date" v-model="form.effectiveDate" required></label>
        <label>出生日期<input type="date" v-model="form.birthDate"></label>
        <label>最高学历<input v-model="form.education" maxlength="10"></label>
        <label>岗位等级<input v-model="form.postLevel" maxlength="4"></label>
        <label>职称代码<input v-model="form.titleCode" maxlength="4"></label>
        <label>联系电话<input v-model="form.phone" maxlength="20"></label>
      </div>
      <p v-if="modalError" class="error" role="alert">{{ modalError }}</p>
      <div class="form-actions"><button class="button primary" :disabled="busy">建档并开通账号</button></div>
    </form>
  </Overlay>
  <Overlay v-if="credential" title="账号已开通" @close="credential = null">
    <dl class="detail-grid"><div><dt>登录账号 / 工号</dt><dd>{{ credential.login_name }}</dd></div>
      <div><dt>临时密码</dt><dd>{{ credential.temporary_password || '首次办理已生成，请向经办人核对。' }}</dd></div></dl>
    <p class="caption">请记录临时密码。新账号首次登录须修改密码。</p>
    <div class="form-actions"><button class="button primary" @click="credential = null">完成</button></div>
  </Overlay>
  <Overlay v-if="exporting" title="确认导出名册" :busy="busy" @close="exporting = false">
    <p>将导出当前筛选和授权范围中的 {{ total }} 条记录。</p>
    <p v-if="modalError" class="error" role="alert">{{ modalError }}</p>
    <div class="form-actions"><button class="button primary" :disabled="busy || total > 5000" @click="download">下载 XLSX</button></div>
    <p v-if="total > 5000" class="caption">单次限 5000 条，请缩小筛选范围。</p>
  </Overlay>
</template>

