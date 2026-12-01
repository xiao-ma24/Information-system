<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElDialog, ElMessage } from 'element-plus'
import {
  ArrowRight, CalendarDays, Check, ClipboardList, Clock3, Package, Pill, Plus,
  Search, ShieldAlert, ShieldCheck, Stethoscope, Trash2, TriangleAlert, Users,
} from 'lucide-vue-next'
import PageHeading from '../../components/PageHeading.vue'
import MetricCards from '../../components/MetricCards.vue'
import { api, prescriptionStatus, refresh, state, submit, ticket, timestamp, visitStatus } from '../../clinic.js'

const selectedId = ref('')
const queueFilter = ref('all')
const keyword = ref('')
const showRegister = ref(false)
const register = reactive({ name: '', campus_id: '', external_id: '', schedule_id: '', complaint: '' })
const busy = ref(false)
const restrictions = ref([])
const restrictionError = ref(false)
const recentPrescriptions = ref([])
const recentLoading = ref(false)
const items = ref([])
const requestId = ref(crypto.randomUUID())
const note = ref('')
const showNote = ref(false)
const showRecent = ref(false)
const duplicate = reactive({ open: false, message: '', warnings: [], recent: [] })

const visit = computed(() => state.visits.find((entry) => entry.id === selectedId.value))
const availableSchedules = computed(() => state.schedules.filter((item) => !item.closed && item.booked < item.capacity))
const queue = computed(() => state.visits.filter((entry) => queueFilter.value === 'all' || entry.status === queueFilter.value))
const visitPrescriptions = computed(() => state.prescriptions.filter((entry) => entry.encounter_id === selectedId.value))
const catalog = computed(() => state.drugs.filter((drug) =>
  `${drug.name} ${drug.specification}`.toLowerCase().includes(keyword.value.trim().toLowerCase())))
const catalogById = computed(() => new Map(state.drugs.map((drug) => [drug.id, drug])))
const restrictionsByGroup = computed(() => new Map([...restrictions.value].reverse().map((item) => [item.drug_group, item])))
const stockIssues = computed(() => items.value.filter((item) => item.quantity > (catalogById.value.get(item.drug_id)?.stock || 0)))
const maxDays = computed(() => items.value.reduce((max, item) => Math.max(max, Number(item.days) || 0), 0))
const active = computed(() => visit.value?.status === 'active')
const metrics = computed(() => [
  { label: '今日挂号', value: state.overview.visits.total, unit: '人', icon: CalendarDays, color: 'teal' },
  { label: '当前候诊', value: state.overview.visits.waiting, unit: '人', icon: Users, color: 'blue' },
  { label: '待取药处方', value: state.overview.pickup, unit: '张', icon: Pill, color: 'mint', to: { name: 'pharmacy' } },
  { label: '低库存药品', value: state.overview.low, unit: '种', icon: TriangleAlert, color: 'amber', to: { name: 'pharmacy', query: { tab: 'stock' } } },
])

watch(() => state.visits, () => {
  if (!visit.value) selectedId.value = state.visits[0]?.id || ''
}, { immediate: true })

watch(selectedId, () => {
  restrictions.value = []
  items.value = []
  requestId.value = crypto.randomUUID()
  note.value = ''
})

watch([() => visit.value?.patient_id, () => state.version], async ([patientId], _, cleanup) => {
  if (!patientId) {
    restrictions.value = []
    recentPrescriptions.value = []
    return
  }
  let current = true
  cleanup(() => { current = false })
  recentLoading.value = true
  try {
    const [limits, recents] = await Promise.all([
      api(`/clinical/patients/${patientId}/restrictions`),
      api(`/clinical/patients/${patientId}/recent-prescriptions?days=90`).catch(() => []),
    ])
    if (current) {
      restrictions.value = limits
      recentPrescriptions.value = recents
      restrictionError.value = false
    }
  } catch {
    if (current) restrictionError.value = true
  } finally {
    if (current) recentLoading.value = false
  }
}, { immediate: true })

function openRegistration() {
  Object.assign(register, { name: '', campus_id: '', external_id: '', schedule_id: availableSchedules.value[0]?.id || '', complaint: '' })
  showRegister.value = true
}

async function registerVisit() {
  busy.value = true
  try {
    if (await submit('/clinical/encounters', register, '挂号成功')) {
      showRegister.value = false
      queueFilter.value = 'all'
      const patient = state.visits.find((row) => row.campus_id === register.campus_id.trim() && row.schedule_id === register.schedule_id)
      if (patient) selectedId.value = patient.id
    }
  } finally { busy.value = false }
}

async function visitAction(action, message) {
  busy.value = true
  try {
    if (await submit(`/clinical/encounters/${selectedId.value}/actions`, { action, diagnosis: note.value }, message)) {
      showNote.value = false
    }
  } finally { busy.value = false }
}

function addDrug(drug) {
  if (items.value.some((item) => catalogById.value.get(item.drug_id)?.drug_group === drug.drug_group)) {
    ElMessage.warning('同张处方已添加同种药品')
    return
  }
  const inCourse = restrictionsByGroup.value.has(drug.drug_group)
  if (inCourse) {
    ElMessage.warning(`${drug.name} 仍在疗程内，已加入处方草稿；提交时会弹出近期处方提醒，由您确认是否继续开立`)
  }
  items.value.push({ drug_id: drug.id, quantity: 1, days: null, instructions: '', duplicate: inCourse })
}

async function sendPrescription(confirmDuplicate = false) {
  busy.value = true
  try {
    await api('/clinical/prescriptions', {
      encounter_id: selectedId.value, request_id: requestId.value, items: items.value, confirm_duplicate: confirmDuplicate,
    })
    ElMessage.success(confirmDuplicate ? '已按您的判断确认，处方继续提交审方' : '处方已提交药房审核')
    duplicate.open = false
    items.value = []
    requestId.value = crypto.randomUUID()
    await refresh()
  } catch (error) {
    if (error.code === 'DUPLICATE_MEDICATION') {
      const names = (error.data?.warnings || []).map((warning) => warning.name).join('、')
      duplicate.message = names
        ? `该患者近期已开立相同药品：${names}。请核对下方近期处方记录，确认确实需要重复用药后再继续。`
        : error.message
      duplicate.warnings = error.data?.warnings || []
      duplicate.recent = error.data?.recent || []
      duplicate.open = true
      return
    }
    ElMessage.error(error.message || '处方提交失败，请重试')
    await refresh()
  } finally {
    busy.value = false
  }
}

function closeDuplicate() {
  duplicate.open = false
}
</script>

<template>
  <PageHeading title="医生工作台" description="管理今日门诊、开立处方并查询药房库存。">
    <button class="button primary" @click="openRegistration"><Plus :size="17" /> 新建挂号</button>
  </PageHeading>
  <MetricCards :items="metrics" />

  <div class="clinical-grid">
    <section class="surface queue-panel">
      <div class="section-bar">
        <h2><ClipboardList :size="18" /> 就诊队列</h2>
        <span class="neutral-count">{{ state.visits.length }}</span>
      </div>
      <div class="queue-tabs" aria-label="按就诊状态筛选">
        <button v-for="tab in [{ id: 'all', name: '全部' }, { id: 'waiting', name: '候诊' }, { id: 'completed', name: '已就诊' }]"
          :key="tab.id" :class="{ chosen: queueFilter === tab.id }" :aria-pressed="queueFilter === tab.id"
          @click="queueFilter = tab.id">{{ tab.name }}</button>
      </div>
      <div class="queue-list">
        <button v-for="entry in queue" :key="entry.id" class="queue-entry" :class="{ selected: entry.id === selectedId }"
          :aria-pressed="entry.id === selectedId" @click="selectedId = entry.id">
          <span class="queue-num">{{ ticket(entry) }}</span>
          <span class="queue-person"><strong>{{ entry.name }}</strong><small>{{ entry.department }} · {{ entry.shift }}</small></span>
          <span class="status-tag" :class="entry.status">{{ visitStatus[entry.status] }}</span>
        </button>
        <div v-if="!queue.length" class="empty-state">暂无就诊记录</div>
      </div>
      <div class="queue-foot"><Clock3 :size="14" /> 按接诊状态与号序排列</div>
    </section>

    <section class="surface consultation">
      <div class="section-bar"><h2><Stethoscope :size="18" /> 门诊接诊</h2><span v-if="visit" class="visit-number">{{ ticket(visit) }} · {{ visit.department }}</span></div>
      <template v-if="visit">
        <div class="patient-banner">
          <span class="avatar patient-avatar">{{ visit.name[0] }}</span>
          <div class="patient-text"><div><strong>{{ visit.name }}</strong><span class="status-tag" :class="visit.status">{{ visitStatus[visit.status] }}</span></div><small>患者编号 {{ visit.campus_id }} <span>·</span> {{ visit.doctor }} 医生</small></div>
          <div class="patient-buttons">
            <button v-if="visit.status === 'waiting'" class="button plain" :disabled="busy" @click="visitAction('cancel', '挂号已取消')">退号</button>
            <button v-if="visit.status === 'waiting'" class="button primary" :disabled="busy" @click="visitAction('start', '已开始接诊')">开始接诊</button>
            <button v-if="active" class="button" @click="showNote = true"><Check :size="15" /> 完成就诊</button>
          </div>
        </div>
        <div class="complaint"><span>主诉</span><strong>{{ visit.complaint }}</strong></div>
        <div v-if="visit.diagnosis" class="complaint"><span>诊断与病历</span><strong>{{ visit.diagnosis }}</strong></div>
        <div class="prescription-area">
          <div class="prescription-main">
            <div class="subheading"><h3><Pill :size="17" /> 开立处方</h3></div>
            <div v-if="restrictionError" class="safety-callout warning"><ShieldAlert :size="19" /><div><strong>近期处方暂时无法查询</strong><p>提交处方时服务端仍会校验。</p></div></div>
            <div v-else-if="restrictionsByGroup.size" class="safety-callout warning">
              <ShieldAlert :size="19" />
              <div><strong>近期重复用药提醒（可确认后继续）</strong>
                <p v-for="restriction in restrictionsByGroup.values()" :key="restriction.drug_group">
                  {{ restriction.name }} · 上次 {{ restriction.days }} 天疗程，可至 {{ timestamp(restriction.expires_at) }} 结束
                </p>
                <p class="safety-hint">是否继续开立由医生判断，提交处方时会再次弹窗确认。</p>
              </div>
            </div>
            <div v-else class="safety-callout safe"><ShieldCheck :size="19" /><div><strong>近 90 天无同类处方</strong></div></div>
            <div class="recent-strip">
              <div><strong>患者近期处方记录</strong><small>{{ recentLoading ? '加载中…' : `近 90 天共 ${recentPrescriptions.length} 张处方` }}</small></div>
              <button type="button" class="button plain" :disabled="recentLoading || !recentPrescriptions.length" @click="showRecent = true">查看记录</button>
            </div>
            <form v-if="active && items.length" class="draft" @submit.prevent="sendPrescription">
              <div v-for="(item, index) in items" :key="item.drug_id" class="draft-item">
                <div class="draft-heading">
                  <div><strong>{{ catalogById.get(item.drug_id)?.name }}</strong><small>剩余 {{ catalogById.get(item.drug_id)?.stock }} {{ catalogById.get(item.drug_id)?.unit }}</small></div>
                  <button type="button" class="icon-button" aria-label="移除药品" @click="items.splice(index, 1)"><Trash2 :size="15" /></button>
                </div>
                <div class="field-grid">
                  <label>数量<input v-model.number="item.quantity" type="number" min="1" max="10000" required /></label>
                  <label>疗程（天）<input v-model.number="item.days" type="number" min="1" max="365" required /></label>
                  <label class="span-two">用法用量<input v-model="item.instructions" maxlength="300" required placeholder="输入医生确定的用法用量" /></label>
                </div>
                <p v-if="item.quantity > catalogById.get(item.drug_id)?.stock" class="field-error">所开数量超过库房剩余量</p>
                <p v-else-if="item.duplicate || restrictionsByGroup.has(catalogById.get(item.drug_id)?.drug_group)" class="field-hint">近期已开立同种药品，提交时需医生二次确认</p>
              </div>
              <div class="rx-audit">
                <div class="rx-audit-head"><strong><ShieldCheck :size="16" /> 处方审核</strong><small>提交前自检，提交后由药师复核</small></div>
                <ul>
                  <li><span>药品与疗程</span><em>{{ items.length }} 项，最长 {{ maxDays }} 天</em></li>
                  <li><span>重复用药</span><em :class="{ warn: restrictionsByGroup.size }">{{ restrictionsByGroup.size ? `近 90 天有 ${restrictionsByGroup.size} 项同类用药` : '未发现' }}</em></li>
                  <li><span>库存校验</span><em :class="{ warn: stockIssues.length }">{{ stockIssues.length ? `${stockIssues.length} 项超出库存` : '库存可满足' }}</em></li>
                  <li><span>过敏史</span><em>请对照患者档案核对</em></li>
                </ul>
                <p>药师审核意见会记录在处方上，可在“本次处方”查看。</p>
              </div>
              <button class="button primary" :disabled="busy" type="submit">提交审方 <ArrowRight :size="16" /></button>
            </form>
            <div v-else class="prescription-empty">
              <span class="empty-icon"><ClipboardList :size="21" /></span>
              <strong>{{ active ? '处方中还没有药品' : visit.status === 'waiting' ? '接诊后可开立处方' : '本次就诊已完成' }}</strong>
              <small v-if="active">从实时库存列表选择药品</small>
            </div>
            <div v-if="visitPrescriptions.length" class="issued-list">
              <h4>本次处方</h4>
              <RouterLink v-for="record in visitPrescriptions" :key="record.id" :to="{ name: 'pharmacy' }">
                <div class="issued-main"><span>{{ record.items.map((item) => item.name).join('、') }}</span><small v-if="record.code">处方号 {{ record.code }}</small></div>
                <span class="status-tag" :class="record.status">{{ prescriptionStatus[record.status] }}</span>
                <em v-if="record.review_note">审方意见：{{ record.review_note }}</em>
              </RouterLink>
            </div>
          </div>
          <div class="live-stock">
            <div class="subheading"><h3><Package :size="17" /> 实时库存</h3><span class="connection live-label" :class="{ offline: !state.online }"><span></span>{{ state.online ? '实时同步' : '重连中' }}</span></div>
            <label class="search-field"><Search :size="16" /><input v-model="keyword" aria-label="搜索药品" placeholder="搜索药品名称或规格" /></label>
            <ul class="stock-list">
              <li v-for="drug in catalog" :key="drug.id">
                <div class="stock-drug"><strong>{{ drug.name }}</strong><small>{{ drug.specification }}</small></div>
                <span class="stock-count" :class="{ low: drug.stock <= drug.threshold }">{{ drug.stock }}<small> {{ drug.unit }}</small></span>
                <button v-if="active" class="icon-button add-drug" type="button" :disabled="drug.stock === 0"
                  :aria-label="`添加${drug.name}`" :title="restrictionsByGroup.has(drug.drug_group) ? '疗程内限制购药' : '添加到处方'"
                  @click="addDrug(drug)"><ShieldAlert v-if="restrictionsByGroup.has(drug.drug_group)" :size="16" /><Plus v-else :size="17" /></button>
              </li>
            </ul>
            <div v-if="!catalog.length" class="empty-state compact">没有匹配的药品</div>
            <RouterLink class="text-link" :to="{ name: 'pharmacy', query: { tab: 'stock' } }">查看药房库存 <ArrowRight :size="14" /></RouterLink>
          </div>
        </div>
      </template>
      <div v-else class="empty-state">暂无今日门诊。可新建挂号，或在综合运营中添加今日排班。</div>
    </section>
  </div>

  <ElDialog v-model="showRegister" title="新建挂号" width="min(460px, 92vw)" :close-on-click-modal="!busy">
    <form class="field-grid" @submit.prevent="registerVisit">
      <label>患者姓名<input v-model="register.name" maxlength="40" required /></label>
      <label>患者编号<input v-model="register.campus_id" maxlength="24" required /></label>
      <label class="span-two">学号/工号（可选，用于与全校人员库对齐）<input v-model="register.external_id" maxlength="20" placeholder="如 B202470824 或 E200500027" /></label>
      <label class="span-two">排班<select v-model="register.schedule_id" aria-label="排班" required>
        <option disabled value="">请选择排班</option>
        <option v-for="entry in availableSchedules" :key="entry.id" :value="entry.id">{{ entry.day }} · {{ entry.shift }} · {{ entry.department }} · {{ entry.doctor }}（余 {{ entry.capacity - entry.booked }} 号）</option>
      </select></label>
      <label class="span-two">主诉<textarea v-model="register.complaint" maxlength="300" required /></label>
      <p v-if="!availableSchedules.length" class="span-two field-error">暂无可挂号排班，可在综合运营中添加。</p>
      <div class="form-actions span-two"><button class="button" type="button" @click="showRegister = false">取消</button><button class="button primary" type="submit" :disabled="busy || !availableSchedules.length">确认挂号</button></div>
    </form>
  </ElDialog>

  <ElDialog v-model="showNote" title="完成就诊" width="min(460px, 92vw)" :close-on-click-modal="!busy">
    <form class="field-grid" @submit.prevent="visitAction('complete', '病历已保存，就诊结束')">
      <label class="span-two">诊断与病历<textarea v-model="note" maxlength="300" required /></label>
      <div class="form-actions span-two"><button class="button" type="button" @click="showNote = false">取消</button><button class="button primary" type="submit" :disabled="busy">完成就诊</button></div>
    </form>
  </ElDialog>
  <ElDialog v-model="showRecent" :title="`${visit?.name || '患者'} · 近 90 天处方记录`" width="min(720px, 94vw)">
    <div class="recent-table">
      <table>
        <thead><tr><th>开立时间</th><th>科室 / 医生</th><th>药品与疗程</th><th>状态</th></tr></thead>
        <tbody>
          <tr v-for="row in recentPrescriptions" :key="row.id">
            <td>{{ row.created_text || timestamp(row.created_at) }}</td>
            <td>{{ row.department }} · {{ row.doctor }}</td>
            <td><span v-for="item in row.items" :key="item.drug_id" class="recent-drug">{{ item.name }} × {{ item.quantity }}{{ item.unit }} / {{ item.days }} 天</span></td>
            <td><span class="status-tag" :class="row.status">{{ row.status_label || prescriptionStatus[row.status] }}</span></td>
          </tr>
          <tr v-if="!recentPrescriptions.length"><td colspan="4" class="empty-state">近 90 天没有处方记录</td></tr>
        </tbody>
      </table>
    </div>
    <template #footer><button class="button plain" @click="showRecent = false">关闭</button></template>
  </ElDialog>

  <ElDialog v-model="duplicate.open" title="近期重复用药提醒" width="min(680px, 94vw)" :close-on-click-modal="false">
    <div class="duplicate-alert">
      <TriangleAlert :size="20" />
      <div><strong>系统检测到该患者近期已开立相同药品</strong><p>{{ duplicate.message }}</p></div>
    </div>
    <div class="recent-table">
      <table>
        <thead><tr><th>开立时间</th><th>药品与疗程</th><th>上次疗程预计结束</th><th>状态</th></tr></thead>
        <tbody>
          <tr v-for="warning in duplicate.warnings" :key="warning.drug_group + warning.drug_id">
            <td>{{ timestamp(warning.paid_at) }}</td>
            <td><strong>{{ warning.name }}</strong><small>{{ warning.days }} 天疗程</small></td>
            <td>{{ warning.expires_text || timestamp(warning.expires_at) }}</td>
            <td><span class="status-tag active">疗程内</span></td>
          </tr>
          <tr v-if="!duplicate.warnings.length"><td colspan="4" class="empty-state">无重复用药</td></tr>
        </tbody>
      </table>
    </div>
    <details class="recent-details">
      <summary>展开该患者近 90 天全部处方（{{ duplicate.recent.length }} 张）</summary>
      <ul>
        <li v-for="row in duplicate.recent" :key="row.id">
          <span>{{ row.created_text }} · {{ row.department }} · {{ row.doctor }}</span>
          <span>{{ row.items.map((item) => `${item.name} ${item.days} 天`).join('、') }}</span>
          <em>{{ row.status_label }}</em>
        </li>
        <li v-if="!duplicate.recent.length">暂无记录</li>
      </ul>
    </details>
    <template #footer>
      <button class="button plain" :disabled="busy" @click="closeDuplicate">返回修改</button>
      <button class="button primary" :disabled="busy" @click="sendPrescription(true)">我已知悉，仍然开立</button>
    </template>
  </ElDialog>
</template>
