<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CalendarDays, FileText, Plus, Upload } from 'lucide-vue-next'
import { actions, day, displayTime, key, label, options, request, role, roleLabel, session, teachingPost, types, workflows } from '../api'
import Overlay from '../components/Overlay.vue'
import Pager from '../components/Pager.vue'
import Status from '../components/Status.vue'

const props = defineProps({ type: { type: String, required: true } })
const descriptions = {
  LEAVE: '提交请假、跟踪审批进度并在返岗后办理销假。',
  TRAINING: '登记培训，上传结业证明并查询认定学时。',
  ABROAD: '办理出国境申请、出境登记和归国核验。',
  MOVE: '按批准的日期办理调岗、离职、退休及返聘。',
}
const cloudTables = { LEAVE: 't_leave', TRAINING: 't_training', ABROAD: 't_abroad', MOVE: 't_movement' }
const stage = ref('')
const items = ref([])
const total = ref(0)
const page = ref(1)
const error = ref('')
const issue = ref('')
const loading = ref(false)
const busy = ref(false)
const selected = ref(null)
const editing = ref(false)
const currentAction = ref('')
const requestKey = ref('')
const actionKey = ref('')
const employee = ref('')
const plans = ref([])
const trips = ref([])
const payload = ref({})
const extra = ref({})
const opinion = ref('')
const file = ref(null)
const apiBase = import.meta.env.BASE_URL
const route = useRoute()
const router = useRouter()
const approvalNode = code => code === 'VERIFY' ? '核验人员' : roleLabel(code)
const travelStatus = { SUBMIT: '待学院工作人员审核', APPR: '已批准', OUT: '出国境中', BACK: '已归国', RETURN: '退回补正',
  CANCEL: '已撤回', REJECT: '已驳回' }
const evidence = item => {
  if (typeof item.evidence === 'string') { try { return JSON.parse(item.evidence) } catch { return {} } }
  return item.evidence || {}
}
const chosenPlan = computed(() => plans.value.find(plan => String(plan.plan_id) === String(payload.value.planId)))
const approvalLabel = computed(() => props.type === 'MOVE' && currentAction.value === 'APPROVE' ? '批准异动' : actions[currentAction.value])
const fields = computed(() => {
  if (!selected.value) return {}
  const p = selected.value.payload
  const summary = {
    办理人: selected.value.emp_name + ' · ' + selected.value.emp_id, 申请时机构: selected.value.org_name,
    业务单号: selected.value.biz_id, 当前环节: selected.value.current_node && approvalNode(selected.value.current_node), 更新时间: displayTime(selected.value.updated_at),
  }
  if (props.type === 'LEAVE') Object.assign(summary, { 假别: label('LEAVE_TYPE', p.leaveType),
    开始时间: displayTime(p.startTime), 结束时间: displayTime(p.endTime), 事由: p.reason,
    核定天数: p.days, 规则版本: p.ruleVersion, 实际返岗: p.actualEnd && displayTime(p.actualEnd), 实际请假天数: p.actualDays })
  if (props.type === 'LEAVE' && p.extension) Object.assign(summary, { 拟延期至: displayTime(p.extension.endTime), 延期后总天数: p.extension.days, 延期原因: p.extension.reason })
  if (props.type === 'TRAINING') {
    const plan = plans.value.find(plan => String(plan.plan_id) === String(p.planId))
    const details = p.name ? p : { name: plan?.name, trainType: plan?.train_type, startDate: plan?.start_date }
    Object.assign(summary, { 培训名称: details.name, 培训类型: label('TRAIN_TYPE', details.trainType),
      开始日期: details.startDate, 结业日期: p.finishDate, 认定学时: p.realHour, 规则版本: p.ruleVersion })
  }
  if (props.type === 'ABROAD') Object.assign(summary, { 出国境类别: label('ABROAD_TYPE', p.abroadType), 国家或地区: p.country,
    计划出境日: p.startDate, 预计归国日: p.endDate, 关联培训单号: p.trainingId, 模拟批件号: p.approvalDoc,
    实际出境日期: p.departDate, 实际归国日期: p.backDate })
  if (props.type === 'MOVE') Object.assign(summary, { 异动类型: label('MOVE_TYPE', p.moveType), 生效日期: p.effectDate, 异动原因: p.reason,
    目标机构: session.reference.organizations.find(org => org.org_id === p.targetOrg)?.org_name, 目标岗位: label('POST', p.targetPost),
    实际执行时间: p.appliedAt && displayTime(p.appliedAt) })
  return summary
})
const canCreate = computed(() => props.type !== 'MOVE' || role('HR'))
const needOpinion = computed(() => ['RETURN','REJECT','CLOSE_VERIFY','VERIFY','EXTEND','EXT_APPROVE','EXT_RETURN','EXT_REJECT','CORRECT_HOURS','CONFIRM_PERMIT'].includes(currentAction.value)
  || (props.type === 'ABROAD' && currentAction.value === 'APPROVE')
  || (props.type === 'MOVE' && currentAction.value === 'APPROVE'))
const reviewResult = computed(() => props.type === 'LEAVE'
  ? selected.value?.history.findLast(item => ['APPROVE','RETURN','REJECT'].includes(item.action_code))
  : null)
const showOpinion = computed(() => props.type !== 'LEAVE'
  || ['APPROVE','RETURN','REJECT','CLOSE_VERIFY','CLOSE_REQUEST','EXTEND','EXT_APPROVE','EXT_RETURN','EXT_REJECT'].includes(currentAction.value))
const opinionLabel = computed(() => {
  if (currentAction.value === 'EXTEND') return '延期原因（至少10字）'
  if (currentAction.value === 'CORRECT_HOURS') return '更正原因及依据（必填）'
  if (props.type === 'LEAVE' && currentAction.value === 'CLOSE_REQUEST') return '提前返岗说明（如适用）'
  const label = props.type === 'LEAVE' ? '审核意见' : '处理意见'
  return needOpinion.value ? label + '（必填）' : label
})

async function load(next = 1) {
  error.value = ''
  loading.value = true
  try {
    const data = await request('/cases?' + new URLSearchParams({ type: props.type, status: stage.value, page: next }))
    items.value = data.items
    total.value = data.total
    page.value = next
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}
async function loadPlans() {
  const id = employee.value.trim().toUpperCase()
  issue.value = ''
  plans.value = []
  if (!/^E[0-9]{9}$/.test(id)) return
  try {
    const items = await request('/training-plans?' + new URLSearchParams({ empId: id }))
    if (id === employee.value.trim().toUpperCase()) plans.value = items
  } catch (e) {
    if (id === employee.value.trim().toUpperCase()) issue.value = e.message
  }
}
watch(employee, () => {
  if (props.type === 'TRAINING' && editing.value && !selected.value) payload.value.planId = ''
})
async function begin(row = null) {
  issue.value = ''
  currentAction.value = ''
  if (row) selected.value = row
  payload.value = row ? Object.fromEntries(Object.entries(row.payload).filter(([field]) =>
    ({ LEAVE:['leaveType','startTime','endTime','reason'], TRAINING:['planId'],
      ABROAD:['abroadType','country','startDate','endDate','trainingId'],
      MOVE:['moveType','effectDate','reason','handover','assets','targetOrg','targetPost','targetTeacherType'] })[props.type].includes(field))) : {}
  if (!row) {
    selected.value = null
    employee.value = props.type === 'MOVE' ? '' : session.user.emp_id
    payload.value = {
      LEAVE: { leaveType: '01', startTime: day() + 'T08:00', endTime: day() + 'T18:00' },
      TRAINING: { planId: '' },
      ABROAD: { abroadType: '01', startDate: day(), endDate: day(7) },
      MOVE: { moveType: 'POST', effectDate: day(), handover: '1', assets: '01' },
    }[props.type]
  }
  if (row) employee.value = row.emp_id
  requestKey.value = key()
  editing.value = true
  if (props.type === 'TRAINING') await loadPlans()
  if (props.type === 'ABROAD') {
    try { trips.value = await request('/training-plans/overseas') }
    catch (e) { issue.value = e.message }
  }
}
async function save() {
  busy.value = true
  issue.value = ''
  try {
    if (props.type === 'ABROAD' && payload.value.abroadType !== '03') delete payload.value.trainingId
    if (props.type === 'MOVE' && !['POST','REHIRE'].includes(payload.value.moveType)) {
      delete payload.value.targetOrg
      delete payload.value.targetPost
    }
    if (props.type === 'MOVE' && !teachingPost(payload.value.targetPost)) delete payload.value.targetTeacherType
    selected.value = editing.value && selected.value
      ? await request('/cases/' + selected.value.case_id, { method: 'PUT', body: { expectedVersion: selected.value.expected_version, payload: payload.value } })
      : await request('/cases', { method:'POST', body:{ type: props.type, empId: employee.value.trim().toUpperCase(), payload: payload.value, requestKey: requestKey.value } })
    editing.value = false
    await load(page.value)
  } catch (e) { issue.value = e.message }
  finally { busy.value = false }
}
async function open(id) {
  issue.value = ''
  try {
    selected.value = await request('/cases/' + id)
    if (props.type === 'TRAINING' && selected.value.status === 'DRAFT') {
      employee.value = selected.value.emp_id
      await loadPlans()
    }
    editing.value = false
    currentAction.value = ''
    file.value = null
  } catch (e) { (selected.value ? issue : error).value = e.message }
}
function beginAction(action) {
  issue.value = ''
  currentAction.value = action
  actionKey.value = key()
  opinion.value = ''
  extra.value = { EXTEND: { endTime: selected.value.payload.endTime }, CORRECT_HOURS: {finishDate:selected.value.payload.finishDate,hours:selected.value.payload.realHour}, CLOSE_REQUEST: { actualEnd: day() + 'T12:00' }, VERIFY: { finishDate: day() },
    DEPART: { departDate: day() }, BACK: { backDate: day() } }[action] || {}
  if (props.type === 'LEAVE' && action === 'SUBMIT') return apply()
}
async function apply() {
  busy.value = true
  issue.value = ''
  try {
    selected.value = await request('/cases/' + selected.value.case_id + '/actions', {
      method: 'POST', body: { action: currentAction.value, expectedVersion: selected.value.expected_version,
        opinion: showOpinion.value ? opinion.value : undefined, data: extra.value, requestKey: actionKey.value },
    })
    currentAction.value = ''
    await load(page.value)
  } catch (e) { issue.value = e.message }
  finally {
    if (props.type === 'LEAVE' && currentAction.value === 'SUBMIT') currentAction.value = ''
    busy.value = false
  }
}
async function upload(event) {
  if (!file.value) return
  busy.value = true
  issue.value = ''
  try {
    const form = new FormData()
    form.set('file', file.value)
    await request('/cases/' + selected.value.case_id + '/attachments', { method: 'POST', body: form })
    event.target.reset()
    await open(selected.value.case_id)
  } catch (e) { issue.value = e.message }
  finally { busy.value = false }
}
function close() {
  if (editing.value && selected.value) {
    editing.value = false
    issue.value = ''
    return
  }
  editing.value = false
  selected.value = null
  currentAction.value = ''
  if (route.query.case) router.replace({ path: route.path })
}
onMounted(async () => {
  await load()
  if (route.query.case) await open(route.query.case)
})
</script>
<template>
  <header class="page-heading"><div><h1>{{ types[type] }}</h1><p>{{ descriptions[type] }}</p></div>
    <div class="inline-options">
      <RouterLink v-if="session.reference?.cloud_sync" :to="{ path: '/cloud', query: { table: cloudTables[type] } }" class="button">查看云端记录</RouterLink>
      <RouterLink v-if="type === 'TRAINING' && role('HR')" to="/training-plans" class="button">管理培训名单</RouterLink>
      <button v-if="canCreate" class="button primary" @click="begin()"><Plus :size="17" /> {{ type === 'TRAINING' ? '申请培训' : '新建办理' }}</button>
    </div>
  </header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <section class="panel">
    <div class="panel-heading"><div><h2>办理记录</h2><p>共 {{ total }} 条</p></div></div>
    <div class="filters"><label>办理状态<select v-model="stage" @change="load()"><option value="">全部状态</option>
      <option v-for="state in ['DRAFT','PENDING','APPROVED','RETURNED','CLOSE_PENDING','REGISTERED','OUT','SCHEDULED','CLOSED','REJECTED','CANCELLED']" :key="state" :value="state">{{ workflows[state] }}</option>
    </select></label></div>
    <div class="table-wrap"><table>
      <thead><tr><th>业务单号</th><th>办理人</th><th>申请时机构</th><th>办理状态</th><th>当前环节</th><th>更新时间</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in items" :key="row.case_id"><td>{{ row.biz_id }}</td><td>{{ row.emp_name }}</td><td>{{ row.org_name }}</td>
        <td><Status :state="row.status" /></td><td>{{ row.current_node ? approvalNode(row.current_node) : '—' }}</td><td>{{ displayTime(row.updated_at) }}</td>
        <td><button class="button" @click="open(row.case_id)">查看办理</button></td></tr></tbody>
    </table></div>
    <div v-if="!items.length" class="empty"><CalendarDays :size="28" :stroke-width="1.45" /> {{ loading ? '正在查询办理记录…' : '暂无符合条件的办理记录' }}</div>
    <Pager :page="page" :total="total" @change="load" />
  </section>
  <Overlay v-if="editing || selected" :title="editing ? (selected ? '修改草稿' : '新建' + types[type]) : types[type] + '办理详情'" :busy="busy" wide @close="close">
    <form v-if="editing" @submit.prevent="save">
      <div class="fields">
        <label v-if="!selected && (type === 'MOVE' || (type === 'TRAINING' && role('HR','COLLEG')))">办理对象工号
          <input v-model="employee" pattern="E[0-9]{9}" maxlength="10" required
            @input="type === 'TRAINING' && loadPlans()"></label>
        <template v-if="type === 'LEAVE'">
          <label>假别<select v-model="payload.leaveType"><option v-for="item in options('LEAVE_TYPE')" :key="item.code" :value="item.code">{{ item.name }}</option></select></label>
          <p class="caption">起止时间使用 08:00、12:00 或 18:00。保存后可上传材料。</p>
          <label>开始时间<input v-model="payload.startTime" type="datetime-local"></label>
          <label>结束时间<input v-model="payload.endTime" type="datetime-local"></label>
          <label class="span">请假事由<textarea v-model="payload.reason" maxlength="200" placeholder="正式提交时填写 10–200 字" /></label>
        </template>
        <template v-if="type === 'TRAINING'">
          <label class="span">已发布培训
            <select v-model="payload.planId" required><option value="" disabled>请选择培训</option>
              <option v-for="plan in plans" :key="plan.plan_id" :value="String(plan.plan_id)" :disabled="!!plan.train_id">
                {{ plan.name }} · {{ plan.start_date }}{{ plan.train_id ? '（已登记）' : '' }}
              </option>
            </select>
          </label>
          <p v-if="!plans.length" class="hint span">该工号当前没有可申请的已发布名单。</p>
          <p v-else-if="chosenPlan" class="caption span">类别 {{ label('TRAIN_TYPE', chosenPlan.train_type) }} · 开始日期 {{ chosenPlan.start_date }}</p>
          <p v-if="selected && !selected.payload.planId && selected.payload.name" class="caption span">
            原草稿为「{{ selected.payload.name }}」。请从已发布名单选择培训后提交。
          </p>
        </template>
        <template v-if="type === 'ABROAD'">
          <label>出国境类型<select v-model="payload.abroadType"><option v-for="item in options('ABROAD_TYPE')" :key="item.code" :value="item.code">{{ item.name }}</option></select></label>
          <label v-if="payload.abroadType === '03'">关联本人境外培训
            <select v-model="payload.trainingId" required><option value="" disabled>请选择培训记录</option>
              <option v-for="trip in trips" :key="trip.train_id" :value="trip.train_id">{{ trip.train_name }} · {{ trip.train_id }}</option>
            </select>
          </label>
          <p v-if="payload.abroadType === '03' && !trips.length" class="hint span">请先在「培训学时」提交名单内的境外培训申请。</p>
          <label>国家或地区<input v-model="payload.country" maxlength="30"></label>
          <label>计划出境日期<input v-model="payload.startDate" type="date"></label>
          <label>预计归国日期<input v-model="payload.endDate" type="date"></label>
        </template>
        <template v-if="type === 'MOVE'">
          <label>异动类型<select v-model="payload.moveType"><option v-for="item in options('MOVE_TYPE')" :key="item.code" :value="item.code">{{ item.name }}</option></select></label>
          <label>批准生效日期<input v-model="payload.effectDate" type="date"></label>
          <template v-if="['POST','REHIRE'].includes(payload.moveType)">
            <label>目标机构<select v-model="payload.targetOrg"><option v-for="org in session.reference.organizations" :key="org.org_id" :value="org.org_id">{{ org.org_name }}</option></select></label>
            <label>目标岗位<select v-model="payload.targetPost"><option v-for="item in options('POST')" :key="item.code" :value="item.code">{{ item.name }}</option></select></label>
            <label v-if="teachingPost(payload.targetPost)">目标岗位类型<select v-model="payload.targetTeacherType" required><option v-for="item in options('TEACHER_TYPE')" :key="item.code" :value="item.code">{{ item.name }}</option></select></label>
          </template>
          <template v-if="['EXIT','RETIRE'].includes(payload.moveType)">
            <label>工作交接<select v-model="payload.handover"><option value="0">未完成</option><option value="1">已完成</option><option value="2">经核验不适用</option></select></label>
            <label>资产归还<select v-model="payload.assets"><option value="00">未归还</option><option value="01">已归还</option><option value="02">经核验不适用</option></select></label>
          </template>
          <label class="span">异动原因<textarea v-model="payload.reason" maxlength="100" /></label>
        </template>
      </div>
      <p v-if="issue" class="error" role="alert">{{ issue }}</p>
      <div class="form-actions"><button class="button primary" :disabled="busy">保存草稿</button></div>
    </form>
    <template v-else>
      <div class="inline-options"><Status :state="selected.status" />
        <button class="button" @click="open(selected.case_id)" :disabled="busy">刷新状态</button>
        <button v-if="selected.editable" class="button" :disabled="busy" @click="begin(selected)">修改草稿</button>
      </div>
      <dl class="detail-grid"><div v-for="(value, field) in fields" :key="field"><dt>{{ field }}</dt><dd>{{ value ?? '—' }}</dd></div></dl>
      <section v-if="type === 'TRAINING' && selected.payload.trainType === '04'">
        <h3 class="subheading">关联出国境办理</h3>
        <ul v-if="selected.travel.length" class="item-list">
          <li v-for="trip in selected.travel" :key="trip.abroad_id">
            <RouterLink class="record-link" :to="{ path: '/abroad', query: { case: trip.case_id } }">{{ trip.abroad_id }}</RouterLink>
            · {{ travelStatus[trip.apply_status] }}<span v-if="trip.actual_back_date"> · 归国日期 {{ trip.actual_back_date }}</span>
          </li>
        </ul>
        <p v-else class="muted">暂无已提交的关联出国申请。</p>
      </section>
      <h3 class="subheading">证明材料</h3>
      <p v-if="type === 'TRAINING' && selected.status === 'REGISTERED' && selected.uploadable" class="caption">
        结业后上传证明，由人事处工作人员认定学时。
      </p>
      <ul v-if="selected.attachments.length" class="item-list">
        <li v-for="asset in selected.attachments" :key="asset.attachment_id">
          <a :href="apiBase + 'api/v1/cases/' + selected.case_id + '/attachments/' + asset.attachment_id" class="record-link">
            <FileText :size="15" /> {{ asset.file_name }}</a>
          <small>{{ asset.byte_size }} 字节 · {{ displayTime(asset.created_at) }}</small>
        </li>
      </ul>
      <p v-else class="muted">暂无附件。</p>
      <form v-if="selected.uploadable" class="form-actions" @submit.prevent="upload">
        <label>演示附件<input type="file" accept=".pdf,.png,.jpg,.jpeg,.txt" required @change="file = $event.target.files[0]"></label>
        <button class="button" :disabled="busy || !file"><Upload :size="16" /> 上传</button>
      </form>
      <section v-if="reviewResult" aria-label="审核结果">
        <h3 class="subheading">审核结果</h3>
        <dl class="detail-grid">
          <div><dt>最近一次审核结论</dt><dd><Status :state="reviewResult.to_status" /></dd></div>
          <div><dt>审核人</dt><dd>{{ reviewResult.operator_name || '系统' }}</dd></div>
          <div><dt>审核时间</dt><dd>{{ displayTime(reviewResult.acted_at) }}</dd></div>
          <div><dt>审核意见</dt><dd>{{ reviewResult.opinion || '未填写' }}</dd></div>
        </dl>
      </section>
      <div v-if="selected.available_actions.length && !currentAction" class="form-actions">
        <button v-for="name in selected.available_actions" :key="name" class="button" :class="{ primary: ['SUBMIT','APPROVE','VERIFY','CLOSE_VERIFY'].includes(name) }"
          :disabled="busy" @click="beginAction(name)">{{ type === 'LEAVE' && name === 'SUBMIT' ? '提交请假申请' : actions[name] }}</button>
      </div>
      <form v-if="currentAction && !(type === 'LEAVE' && currentAction === 'SUBMIT')" @submit.prevent="apply">
        <h3 class="subheading">{{ approvalLabel }}</h3>
        <div class="fields">
          <p v-if="currentAction === 'CLOSE_VERIFY'" class="caption span">请先上传准假后的返岗证明。</p>
          <label v-if="currentAction === 'CLOSE_REQUEST'">实际返岗时间<input v-model="extra.actualEnd" type="datetime-local" required></label>
          <label v-if="currentAction === 'EXTEND'">延期结束时间<input v-model="extra.endTime" type="datetime-local" required></label>
          <p v-if="['EXTEND','EXT_RETURN','EXT_REJECT'].includes(currentAction)" class="caption span">延期未批准时仍按原准假区间执行；退回或驳回后可重新申请，原批准及延期历史保留。</p>
          <p v-if="currentAction === 'CORRECT_HOURS'" class="caption span">请先上传本次更正依据。保存后统计只累计更正后的有效学时，历史保留前后值。</p>
          <template v-if="['VERIFY','CORRECT_HOURS'].includes(currentAction)">
            <label>结业日期<input v-model="extra.finishDate" type="date" required></label>
            <label>核验原始学时<input v-model="extra.hours" type="number" min="0" max="999.5" step="0.1" required></label>
          </template>
          <label v-if="currentAction === 'CONFIRM_PERMIT' && type === 'ABROAD'">模拟批件文号<input v-model="extra.approvalDoc" maxlength="30" required></label>
          <label v-if="currentAction === 'DEPART'">实际出境日<input v-model="extra.departDate" type="date" required></label>
          <label v-if="currentAction === 'BACK'">实际归国日<input v-model="extra.backDate" type="date" required></label>
          <label v-if="showOpinion" class="span">{{ opinionLabel }}<textarea v-model="opinion" :required="needOpinion" maxlength="500" /></label>
        </div>
        <div class="form-actions"><button class="button primary" :disabled="busy">{{ approvalLabel }}</button>
          <button class="button" type="button" :disabled="busy" @click="currentAction = ''; issue = ''">取消</button></div>
      </form>
      <p v-if="issue" class="error" role="alert">{{ issue }}</p>
      <h3 class="subheading">处理历史</h3>
      <ol class="item-list"><li v-for="item in selected.history" :key="item.action_id">
        <strong>{{ actions[item.action_code] || item.action_code }}</strong> · {{ item.operator_name || '系统' }} · {{ displayTime(item.acted_at) }}
        <small v-if="item.opinion">{{ item.opinion }}</small>
        <p v-if="item.action_code === 'CORRECT_HOURS'" class="caption">认定学时 {{ evidence(item).before?.real_hour }} → {{ evidence(item).after?.real_hour }}；结业日期 {{ evidence(item).before?.finish_date }} → {{ evidence(item).after?.finish_date }}</p>
        <p v-if="item.action_code === 'EXT_APPROVE'" class="caption">批准结束时间 {{ displayTime(evidence(item).before?.end_time) }} → {{ displayTime(evidence(item).after?.end_time) }}；天数 {{ evidence(item).before?.days }} → {{ evidence(item).after?.days }}</p>
      </li></ol>
    </template>
  </Overlay>
</template>

