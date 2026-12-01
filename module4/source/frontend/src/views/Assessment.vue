<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ClipboardCheck, Plus, RefreshCcw } from 'lucide-vue-next'
import { actions, day, displayTime, key, metrics, request, role, session } from '../api'
import Overlay from '../components/Overlay.vue'
import Status from '../components/Status.vue'
import Pager from '../components/Pager.vue'

const rows = ref([])
const batches = ref([])
const selected = ref(null)
const currentTab = ref('得分')
const headingTabs = ['得分','来源依据','适用规则','处理记录']
const resultId = ref(null)
const creating = ref(false)
const form = ref({})
const route = useRoute()
const router = useRouter()
const ruleChoices = ref([])
const busy = ref(false)
const error = ref('')
const modalError = ref('')
const notice = ref('')
const missing = ref([])
const action = ref('')
const detailForm = ref({})
const year = ref('')
const batchFilter = ref('')
const page = ref(1)
const total = ref(0)
const grades = { A: 'A 优秀', B: 'B 合格', C: 'C 基本合格', D: 'D 不合格' }
const scoreColumns = { teach_score:'教学', research_score:'科研', service_score:'公共服务', attend_score:'考勤', duty_score:'履职' }
const profileNames = { TEACHING:'教学为主', TEACH_RESEARCH:'教学科研', RESEARCH:'科研为主', ADMIN:'行政', SUPPORT:'教辅（示例）', DUAL:'双肩挑（示例）' }
const weights = computed(() => selected.value?.rule.payload.profiles[selected.value.workflow.profile] || {})
const opinionNeeded = computed(() => ['OBJECT','RESOLVE','PROPOSE','APPROVE','START_REVISION','REMIND','DELIVER_REVIEW'].includes(action.value))
const score = value => value == null ? '—' : Number(value).toFixed(2)

async function load(next = 1) {
  error.value = ''
  try {
    const params = new URLSearchParams({ page: next })
    if (year.value) params.set('year', year.value)
    if (batchFilter.value) params.set('batchId', batchFilter.value)
    const pending = [request('/assess-results?' + params)]
    if (role('HR','COLLEG','LEAD')) pending.push(request('/assess-batches?size=100'))
    const [results, plans] = await Promise.all(pending)
    rows.value = results.items
    batches.value = plans?.items || []
    total.value = results.total
    page.value = next
  } catch (e) { error.value = e.message }
}
async function select(id, reset = true) {
  try {
    selected.value = await request('/assess-results/' + id)
    resultId.value = id
    if (reset) currentTab.value = '得分'
    action.value = ''
    modalError.value = ''
  } catch (e) { (selected.value ? modalError : error).value = e.message }
}
function beginBatch() {
  modalError.value = ''
  form.value = { year: day().slice(0,4), orgId: '010000', ruleId: '', members: 'E202600004\nE202600005\nE202600006\nE202600007 DUAL' }
  creating.value = true
}
watch([creating, () => form.value.year], async ([show, value]) => {
  if (!show) return
  ruleChoices.value = []
  form.value.ruleId = ''
  if (!/^20[0-9]{2}$/.test(value)) return
  try {
    const result = await request('/assessment-rules?' + new URLSearchParams({ year: value, size: 100 }))
    if (creating.value && form.value.year === value) ruleChoices.value = result.items
  } catch (e) { modalError.value = e.message }
})
async function freeze() {
  busy.value = true
  modalError.value = ''
  try {
    const members = form.value.members.split(/\r?\n/).map(line => line.trim()).filter(Boolean)
      .map(line => { const [empId, profile] = line.split(/\s+/); return { empId, profile } })
    const output = await request('/assess-batches', { method:'POST', body:{ year:form.value.year, orgId:form.value.orgId,
      ruleId: form.value.ruleId || null, members } })
    notice.value = '已冻结批次 ' + output.batch_no + '，共 ' + output.roster_size + ' 人，按同年度同学院统一控制 A 级名额。'
    creating.value = false
    batchFilter.value = output.batch_id
    await load()
  } catch (e) { modalError.value = e.message }
  finally { busy.value = false }
}
async function calculate(id) {
  busy.value = true
  notice.value = ''
  missing.value = []
  try {
    const output = await request('/assess-batches/' + id + '/calculate', { method:'POST' })
    notice.value = '计分完成 ' + output.calculated + ' 人，缺项 ' + output.missing.length + ' 人，已处理 ' + output.skipped + ' 人。'
    missing.value = output.missing
    batchFilter.value = id
    await load()
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
function beginAction(name) {
  action.value = name
  modalError.value = ''
  detailForm.value = { requestKey: key(), grade: selected.value.workflow.proposed_grade || 'B', opinion: '', eligible: true, veto: false, tieConfirmed: false }
}
async function submit() {
  busy.value = true
  modalError.value = ''
  try {
    const body = { action:action.value, expectedVersion:selected.value.expected_version,
      requestKey:detailForm.value.requestKey, opinion:detailForm.value.opinion }
    if (['PROPOSE','APPROVE'].includes(action.value)) body.grade = detailForm.value.grade
    if (action.value === 'PROPOSE') Object.assign(body, { eligible:detailForm.value.eligible, veto:detailForm.value.veto })
    if (action.value === 'APPROVE') body.tieConfirmed = detailForm.value.tieConfirmed
    selected.value = await request('/assess-results/' + resultId.value + '/actions', { method:'POST', body })
    action.value = ''
    await load(page.value)
  } catch (e) { modalError.value = e.message }
  finally { busy.value = false }
}
function closeResult() {
  selected.value = null
  if (route.query.result) router.replace({ path: route.path })
}
onMounted(async () => {
  await load()
  if (route.query.result) await select(route.query.result)
})
</script>
<template>
  <header class="page-heading"><div><h1>年度考核</h1><p>核对计分依据，跟踪审定、公示及归档记录。</p></div>
    <div v-if="session.reference?.cloud_sync || role('HR')" class="inline-options">
      <RouterLink v-if="session.reference?.cloud_sync" :to="{ path: '/cloud', query: { table: 't_assess_result' } }" class="button">查看云端考核</RouterLink>
      <RouterLink v-if="role('HR')" to="/assessment-rules" class="button">管理考核规则</RouterLink>
      <button v-if="role('HR')" class="button primary" @click="beginBatch"><Plus :size="17" /> 新建考核批次</button>
    </div></header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <p v-if="notice" class="success" role="status">{{ notice }}</p>
  <ul v-if="missing.length" class="item-list">
    <li v-for="item in missing" :key="item.emp_id">{{ item.emp_id }} 缺少 {{ item.metrics.map(metric => metrics[metric]).join('、') }}</li>
  </ul>
  <section v-if="role('HR','COLLEG','LEAD')" class="panel">
    <div class="panel-heading"><h2>考核批次</h2></div>
    <div class="table-wrap"><table>
      <thead><tr><th>批次号</th><th>考核年度</th><th>机构</th><th>规则版本</th><th>参评人数</th><th>本批次名额参考</th><th>操作</th></tr></thead>
      <tbody><tr v-for="batch in batches" :key="batch.batch_id"><td>{{ batch.batch_no }}</td><td>{{ batch.assess_year }}</td>
        <td>{{ batch.org_name }}</td><td>{{ batch.version_no }}</td><td>{{ batch.roster_size }}</td><td>{{ batch.quota_a }}</td>
        <td class="inline-options"><button class="button" @click="batchFilter = batch.batch_id; load()">查看结果</button>
          <button v-if="role('HR')" class="button" :disabled="busy" @click="calculate(batch.batch_id)"><RefreshCcw :size="14" /> 计算得分</button></td></tr></tbody>
    </table></div>
    <p v-if="!batches.length" class="empty">暂无考核批次。</p>
  </section>
  <section class="panel">
    <div class="panel-heading"><div><h2>考核结果</h2><p>共 {{ total }} 条</p></div></div>
    <form class="filters" @submit.prevent="load()">
      <label>年度<input v-model="year" maxlength="4" pattern="20[0-9]{2}" placeholder="全部年度"></label>
      <button class="button">查询</button><button type="button" class="button" @click="year = ''; batchFilter = ''; load()">重置筛选</button>
    </form>
    <div class="table-wrap"><table>
      <thead><tr><th>年度</th><th>姓名</th><th>综合得分</th><th>等级</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in rows" :key="row.result_id"><td>{{ row.assess_year }}</td><td>{{ row.emp_name }}</td>
        <td>{{ score(row.total_score) }}</td><td>{{ grades[row.grade] || '—' }}</td><td><Status :state="row.status" /></td>
        <td><button class="button" @click="select(row.result_id)">查看依据</button></td></tr></tbody>
    </table></div>
    <div v-if="!rows.length" class="empty"><ClipboardCheck :size="28" /> 暂无符合条件的结果</div>
    <Pager :page="page" :total="total" @change="load" />
  </section>
  <Overlay v-if="creating" title="冻结考核名单" :busy="busy" @close="creating = false">
    <form @submit.prevent="freeze">
      <div class="fields">
        <label>年度<input v-model="form.year" required pattern="20[0-9]{2}" maxlength="4"></label>
        <label>参评机构<select v-model="form.orgId" required><option v-for="org in session.reference.organizations" :key="org.org_id" :value="org.org_id">{{ org.org_name }}</option></select></label>
        <label class="span">考核规则
          <select v-model="form.ruleId"><option value="">最近已生效版本</option>
            <option v-for="rule in ruleChoices" :key="rule.rule_id" :value="rule.rule_id">{{ rule.version_no }} · {{ rule.effective_from }}</option>
          </select>
        </label>
        <label class="span">参评名单<textarea v-model="form.members" rows="6" required /></label>
      </div>
      <p class="caption">每行一个工号。双肩挑在工号后加空格和 DUAL，并须先在人事档案登记有效行政任职批准依据。请在学院开始评议前完整冻结该年度名单；同学院跨批次共用名额。</p>
      <p v-if="modalError" class="error" role="alert">{{ modalError }}</p>
      <div class="form-actions"><button class="button primary" :disabled="busy">保存并冻结</button></div>
    </form>
  </Overlay>
  <Overlay v-if="selected" :title="selected.emp_name + ' · ' + selected.assess_year + ' 年度考核'" :busy="busy" wide @close="closeResult">
    <div class="inline-options"><Status :state="selected.status" /><span class="muted">批次 {{ selected.batch_no }} · 修订 {{ selected.current_revision }}</span>
      <button class="button" :disabled="busy" @click="select(resultId, false)">刷新结果</button></div>
    <p v-if="selected.source_changed" class="hint">来源已更正。未归档结果须由人事重新计分，再重新核对和评议；异议须先完成复核答复。</p>
    <p v-if="selected.quota" class="caption">名额口径：{{ selected.assess_year }} 年 · {{ selected.quota.org_name }} · 冻结 {{ selected.quota.roster_size }} 人 · A 级上限 {{ selected.quota.quota_a }} 人（跨批次共用）。</p>
    <nav class="tab-row" aria-label="考核详情">
      <button v-for="tab in headingTabs" :key="tab" class="button" :class="{ selected: tab === currentTab }"
        :aria-pressed="tab === currentTab" @click="currentTab = tab">{{ tab }}</button>
    </nav>
    <div v-if="currentTab === '得分'">
      <p v-if="selected.workflow.missing?.length" class="hint">待补数据：{{ selected.workflow.missing.map(metric => metrics[metric]).join('、') }}</p>
      <dl class="detail-grid">
        <div><dt>综合得分</dt><dd>{{ score(selected.total_score) }}</dd></div>
        <div><dt>审定等级</dt><dd>{{ grades[selected.grade] || '—' }}</dd></div>
        <template v-for="(name, column) in scoreColumns" :key="column"><div v-if="selected[column] != null"><dt>{{ name }}</dt><dd>{{ score(selected[column]) }}</dd></div></template>
        <div v-if="selected.workflow.publication_until"><dt>公示截止</dt><dd>{{ displayTime(selected.workflow.publication_until) }}</dd></div>
      </dl>
    </div>
    <div v-else-if="currentTab === '来源依据'">
      <ul v-if="selected.sources.length" class="item-list"><li v-for="item in selected.sources" :key="item.trace_id">
        <strong>{{ metrics[item.metric_code] }}</strong> · 原始值 {{ item.payload.value }} · {{ item.source_record }} / {{ item.source_version }}
        <small>{{ item.source_system }} · {{ displayTime(item.acquired_at) }} · {{ item.trace_id }}</small>
      </li></ul>
      <p v-else class="hint">当前修订尚未形成完整来源依据。</p>
    </div>
    <div v-else-if="currentTab === '适用规则'">
      <p class="hint">{{ selected.rule.version_no }} · {{ profileNames[selected.workflow.profile] }} · 课程示例</p>
      <p v-if="selected.workflow.appointment" class="caption">行政任职：{{ selected.workflow.appointment.position_name }} · {{ selected.workflow.appointment.approval_ref }} · {{ selected.workflow.appointment.valid_from }} 至 {{ selected.workflow.appointment.valid_to }}</p>
      <dl class="detail-grid"><div v-for="(weight, metric) in weights" :key="metric"><dt>{{ metrics[metric] }}</dt><dd>{{ (weight * 100).toFixed(1).replace(/\.0$/, '') }}%</dd></div></dl>
    </div>
    <div v-else>
      <ul class="item-list"><li v-for="(item,index) in selected.actions" :key="index">
        <strong>{{ actions[item.action_code] || item.action_code }}</strong> · {{ item.operator_name || '系统' }} · {{ displayTime(item.acted_at) }}
        <small v-if="item.opinion">{{ item.opinion }}</small>
      </li></ul>
      <h3 class="subheading">归档修订</h3>
      <details v-for="history in selected.history" :key="history.revision" class="hint">
        <summary>修订 {{ history.revision }} · {{ score(history.payload.result.total_score) }} · {{ grades[history.payload.result.grade] }}</summary>
        <p class="caption">{{ history.payload.rule_version }} · {{ displayTime(history.archived_at) }}</p>
        <ul class="item-list"><li v-for="item in history.payload.sources" :key="item.trace_id">{{ metrics[item.metric_code] }} · {{ item.payload.value }} · {{ item.source_record }} / {{ item.source_version }}</li></ul>
      </details>
      <p v-if="!selected.history.length" class="muted">暂无归档修订。</p>
    </div>
    <div v-if="!action" class="form-actions"><button v-for="name in selected.available_actions" :key="name"
      class="button primary" :disabled="busy" @click="beginAction(name)">{{ name === 'APPROVE' ? '审定等级' : actions[name] }}</button></div>
    <form v-if="action" @submit.prevent="submit">
      <h3 class="subheading">{{ action === 'APPROVE' ? '审定等级' : actions[action] }}</h3>
      <div class="fields">
        <label v-if="['PROPOSE','APPROVE'].includes(action)">等级<select v-model="detailForm.grade"><option v-for="(name, grade) in grades" :key="grade" :value="grade">{{ name }}</option></select></label>
        <div v-if="action === 'PROPOSE'">
          <label class="checkbox"><input type="checkbox" v-model="detailForm.eligible">满足 A 级资格</label>
          <label class="checkbox"><input type="checkbox" v-model="detailForm.veto">存在一票否决项</label>
        </div>
        <label v-if="action === 'APPROVE' && detailForm.grade === 'A'" class="checkbox"><input type="checkbox" v-model="detailForm.tieConfirmed">已人工审定名额边界的并列情况</label>
        <p v-if="action === 'DELIVER_REVIEW'" class="caption span">先记录催办，再填写送达凭证编号、送达方式及授权继续办理依据。本操作记录人事复核，不代替本人确认；存在未处理异议时不可办理。</p>
        <label class="span">{{ action === 'RESOLVE' ? '复核答复与送达说明' : action === 'DELIVER_REVIEW' ? '送达或授权继续办理依据（至少10字）' : action === 'REMIND' ? '催办方式与说明' : '处理意见' }}<textarea v-model="detailForm.opinion" :required="opinionNeeded" maxlength="500" /></label>
      </div>
      <div class="form-actions"><button class="button primary" :disabled="busy">确认办理</button><button type="button" class="button" @click="action = ''; modalError = ''">取消</button></div>
    </form>
    <p v-if="modalError" class="error" role="alert">{{ modalError }}</p>
  </Overlay>
</template>

