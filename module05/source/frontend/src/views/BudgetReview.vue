<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>预算账号审核</h1>
        <p class="page-sub">
          审核各二级单位提交的预算建账申请；通过后系统按同单位编码段生成 16 位预算账号，写入额度台账；退回需写明理由。
        </p>
      </div>
      <el-tag disable-transitions type="warning" effect="plain">待审核 {{ pending.length }} 笔</el-tag>
    </header>

    <div class="card-grid card-grid-3">
      <div class="stat-card">
        <div class="stat-label">待审核</div>
        <div class="stat-value">{{ pending.length }}</div>
        <div class="stat-hint">需要财务审核岗处理</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">已通过</div>
        <div class="stat-value">{{ approved.length }}</div>
        <div class="stat-hint">已生成预算账号的申请</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">已下达额度</div>
        <div class="stat-value">{{ money(approvedTotal) }}</div>
        <div class="stat-hint">审核通过后写入台账的额度</div>
      </div>
    </div>

    <div class="panel prequota-panel">
      <div class="panel-head">
        <div>
          <h2>部门预额度</h2>
          <p class="prequota-sub">财务下达给各单位的申报上限；部门填写申请时只读展示，不能超过该额度。</p>
        </div>
        <el-button type="primary" plain size="small" @click="openPrequota()">设置预额度</el-button>
      </div>
      <el-table v-loading="prequotaLoading" :data="prequotas" stripe max-height="260"
                empty-text="尚未设置部门预额度">
        <el-table-column prop="unit" label="使用单位" width="105" show-overflow-tooltip />
        <el-table-column prop="year" label="年度" width="72" />
        <el-table-column prop="project" label="项目" width="60" />
        <el-table-column prop="projectName" label="项目名称" min-width="145" show-overflow-tooltip />
        <el-table-column label="预额度" width="120" align="right">
          <template #default="{ row }">{{ money(row.preQuota) }}</template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="setBy" label="设置人" width="85" />
        <el-table-column v-if="!isNarrow" prop="setAt" label="设置时间" width="135" />
        <el-table-column v-if="!isNarrow" prop="remark" label="备注" min-width="135" show-overflow-tooltip />
        <el-table-column label="操作" width="70" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openPrequota(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="panel">
      <div class="panel-head">
        <h2>建账申请</h2>
        <el-radio-group v-model="statusFilter" size="small">
          <el-radio-button label="">全部</el-radio-button>
          <el-radio-button label="待审核">待审核</el-radio-button>
          <el-radio-button label="已通过">已通过</el-radio-button>
          <el-radio-button label="已退回">已退回</el-radio-button>
        </el-radio-group>
      </div>
      <el-table v-loading="loading" :data="shown" stripe empty-text="没有匹配的建账申请">
        <el-table-column prop="id" label="申请单号" width="145" />
        <el-table-column prop="unit" label="使用单位" width="80" show-overflow-tooltip />
        <el-table-column v-if="!isNarrow" prop="project" label="项目" width="55" />
        <el-table-column prop="projectName" label="项目名称" min-width="118" show-overflow-tooltip />
        <el-table-column label="申请 / 预额度" width="150" align="right">
          <template #default="{ row }">
            <div class="amount-stack">
              <span>{{ money(row.quota) }}</span>
              <small>{{ row.preQuota == null ? '未设上限' : '上限 ' + money(row.preQuota) }}</small>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="核定额度" width="90" align="right">
          <template #default="{ row }">
            <span :class="{ 'quota-changed': row.approvedQuota != null && Number(row.approvedQuota) !== Number(row.quota) }">
              {{ row.approvedQuota != null ? money(row.approvedQuota) : '待定' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <el-tag disable-transitions :type="tagType(row.status)" size="small" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="applicant" label="申请人" width="85" />
        <el-table-column label="操作" width="72" align="center">
          <template #default="{ row }">
            <el-button link :type="row.status === '待审核' ? 'primary' : 'info'" @click="open(row)">
              {{ row.status === '待审核' ? '审核' : '查看' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-drawer v-model="visible" :title="current?.status === '待审核' ? '预算账号审核' : '申请详情'"
               :size="isNarrow ? '94vw' : '700px'" direction="rtl" destroy-on-close>
      <div v-if="current">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="申请单号">{{ current.id }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag disable-transitions :type="tagType(current.status)" size="small" effect="plain">{{ current.status }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="使用单位">{{ current.unit }}</el-descriptions-item>
          <el-descriptions-item label="预算年度">{{ current.year }} 年</el-descriptions-item>
          <el-descriptions-item label="项目">{{ current.project }} · {{ current.projectName }}</el-descriptions-item>
          <el-descriptions-item label="申请额度">{{ money(current.quota) }}</el-descriptions-item>
          <el-descriptions-item label="财务预额度">{{ current.preQuota == null ? '未设置' : money(current.preQuota) }}</el-descriptions-item>
          <el-descriptions-item label="核定额度">
            {{ current.approvedQuota != null ? money(current.approvedQuota) : '审核时确定' }}
          </el-descriptions-item>
          <el-descriptions-item label="申请人">{{ current.applicant }}（{{ current.applicantNo }}）</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ current.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="生成账号">{{ current.accountCode || '审核通过后生成' }}</el-descriptions-item>
          <el-descriptions-item label="审核人">{{ current.reviewedBy || '—' }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ current.reviewedAt || '—' }}</el-descriptions-item>
          <el-descriptions-item label="审核意见">{{ current.reviewOpinion || '—' }}</el-descriptions-item>
          <el-descriptions-item label="申请理由" :span="2">{{ current.reason }}</el-descriptions-item>
        </el-descriptions>

        <template v-if="current.status === '待审核'">
          <div class="quota-impact" :class="impactClass">
            <div class="impact-head">
              <span>额度增减提醒</span>
              <el-tag disable-transitions size="small" :type="delta > 0 ? 'success' : (delta < 0 ? 'warning' : 'info')" effect="plain">
                {{ delta > 0 ? '调增' : (delta < 0 ? '调减' : '按申请') }} {{ money(Math.abs(delta)) }}
              </el-tag>
            </div>
            <div class="impact-grid">
              <div><span>本单位已下达</span><b>{{ money(unitQuota) }}</b></div>
              <div><span>已使用</span><b>{{ money(unitUsed) }}</b></div>
              <div><span>当前结存</span><b>{{ money(unitBalance) }}</b></div>
              <div><span>通过后额度</span><b class="after">{{ money(afterQuota) }}</b></div>
              <div><span>通过后结存</span><b :class="afterBalance >= 0 ? 'after' : 'over'">{{ money(afterBalance) }}</b></div>
            </div>
            <p class="impact-tip">
              {{ approvedQuota === 0
                ? '核定额度为 0，通过后预算账号将直接进入冻结状态。'
                : (delta > 0
                  ? `本次将比申请多下达 ${money(delta)}，本单位年度额度合计变为 ${money(afterQuota)}。`
                  : (delta < 0
                    ? `本次将在申请额度基础上调减 ${money(Math.abs(delta))}，请确认项目仍可执行。`
                    : '按申请额度原样下达，不增加也不减少。')) }}
            </p>
          </div>

          <div class="review-hint">
            <div class="hint-title">审核提示</div>
            <ul>
              <li>系统按“年度＋单位编码段＋顺序号”生成 16 位预算账号，使用单位编码段取自该单位已有账号。</li>
              <li>同一单位、同一年度、同一项目只能建账一次；申请额度为 0 时账号建账后为冻结状态。</li>
              <li>通过后不可撤销，请先核对项目、年度与额度；退回时必须填写具体意见。</li>
            </ul>
          </div>
          <el-form label-position="top" class="review-form">
            <el-form-item label="审核结论">
              <el-radio-group v-model="action">
                <el-radio label="pass">通过并生成预算账号</el-radio>
                <el-radio label="back">退回申请单位</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="核定额度">
              <el-input-number v-model="approvedQuota" :min="0" :max="preQuotaLimit" :precision="2" :step="1000"
                               controls-position="right" style="width: 220px" />
              <span class="quota-origin">
                申请额度 {{ money(current.quota) }}<template v-if="current.preQuota != null">，财务预额度 {{ money(current.preQuota) }}</template>
              </span>
            </el-form-item>
            <el-form-item label="审核意见">
              <el-input v-model="opinion" type="textarea" :rows="3" maxlength="200" show-word-limit
                        placeholder="退回时必填，通过时可选填" />
            </el-form-item>
          </el-form>
        </template>

        <h3 class="detail-sub">流转记录</h3>
        <el-timeline class="history-line">
          <el-timeline-item v-for="(h, i) in current.history || []" :key="i" :timestamp="h.time" placement="top">
            <b>{{ h.node }}</b> · {{ h.by }}
            <div v-if="h.opinion" class="history-opinion">{{ h.opinion }}</div>
          </el-timeline-item>
        </el-timeline>
      </div>
      <template #footer>
        <el-button @click="visible = false">关闭</el-button>
        <template v-if="current?.status === '待审核'">
          <el-button type="primary" :loading="busy" @click="submit">提交审核</el-button>
        </template>
      </template>
    </el-drawer>

    <el-dialog v-model="prequotaVisible" title="设置部门预额度" :width="isNarrow ? '94vw' : '560px'" destroy-on-close>
      <el-form :model="prequotaForm" label-position="top">
        <div class="prequota-form-grid">
          <el-form-item label="使用单位">
            <el-input v-model="prequotaForm.unit" maxlength="64" :disabled="prequotaEditing"
                      placeholder="如 教务处" />
          </el-form-item>
          <el-form-item label="预算年度">
            <el-select v-model="prequotaForm.year" style="width: 100%" :disabled="prequotaEditing">
              <el-option v-for="y in years" :key="y" :label="y + ' 年'" :value="y" />
            </el-select>
          </el-form-item>
          <el-form-item label="项目码">
            <el-input v-model="prequotaForm.project" maxlength="4" :disabled="prequotaEditing"
                      placeholder="如 06" />
          </el-form-item>
          <el-form-item label="项目名称">
            <el-input v-model="prequotaForm.projectName" maxlength="80" placeholder="如 教学改革专项" />
          </el-form-item>
        </div>
        <el-form-item label="预额度">
          <el-input-number v-model="prequotaForm.preQuota" :min="0" :precision="2" :step="1000"
                           controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="prequotaForm.remark" type="textarea" :rows="2" maxlength="200"
                    show-word-limit placeholder="预算控制数依据、下达文件等" />
        </el-form-item>
        <div class="prequota-form-note">
          预额度按“使用单位＋预算年度＋项目”生效；部门申报页只读展示，申请额度不得超过该上限。修改预额度时，系统会同步刷新已提交申请上的预额度快照。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="prequotaVisible = false">取消</el-button>
        <el-button type="primary" :loading="prequotaBusy" @click="savePrequota">保存预额度</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ledgerApi } from '../api'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()
const loading = ref(false)
const busy = ref(false)
const rows = ref([])
const accounts = ref([])
const statusFilter = ref('')
const visible = ref(false)
const current = ref(null)
const action = ref('pass')
const opinion = ref('')
const approvedQuota = ref(0)
const prequotas = ref([])
const prequotaLoading = ref(false)
const prequotaVisible = ref(false)
const prequotaBusy = ref(false)
const prequotaEditing = ref(false)
const prequotaForm = reactive({
  unit: '',
  year: 2027,
  project: '',
  projectName: '',
  preQuota: 0,
  remark: ''
})

const years = [2026, 2027, 2028]

const money = (n) => '¥' + Number(n || 0).toFixed(2)
const pending = computed(() => rows.value.filter((r) => r.status === '待审核'))
const approved = computed(() => rows.value.filter((r) => r.status === '已通过'))
const approvedTotal = computed(() => approved.value.reduce((s, r) => s + Number(r.approvedQuota ?? r.quota ?? 0), 0))
const shown = computed(() => (statusFilter.value ? rows.value.filter((r) => r.status === statusFilter.value) : rows.value))

const unitAccounts = computed(() => {
  if (!current.value) return []
  const prefix = `YS${current.value.year}`
  return accounts.value.filter((a) => a.unit === current.value.unit && String(a.code).startsWith(prefix))
})
const unitQuota = computed(() => unitAccounts.value.reduce((s, a) => s + Number(a.quota || 0), 0))
const unitUsed = computed(() => unitAccounts.value.reduce((s, a) => s + Number(a.used || 0), 0))
const unitBalance = computed(() => unitAccounts.value.reduce((s, a) => s + Number(a.balance || 0), 0))
const delta = computed(() => Number(approvedQuota.value || 0) - Number((current.value?.quota || 0)))
const preQuotaLimit = computed(() =>
  current.value?.preQuota == null ? undefined : Number(current.value.preQuota)
)
const afterQuota = computed(() => unitQuota.value + Number(approvedQuota.value || 0))
const afterBalance = computed(() => unitBalance.value + Number(approvedQuota.value || 0))
const impactClass = computed(() => {
  if (delta.value > 0) return 'impact-up'
  if (delta.value < 0) return 'impact-down'
  return 'impact-flat'
})

function tagType(status) {
  if (status === '已通过') return 'success'
  if (status === '已退回') return 'danger'
  return 'warning'
}

async function load() {
  loading.value = true
  prequotaLoading.value = true
  try {
    const [apps, accts, pqs] = await Promise.all([
      ledgerApi.applications(),
      ledgerApi.accounts(),
      ledgerApi.prequotas()
    ])
    rows.value = apps
    accounts.value = accts
    prequotas.value = pqs || []
  } catch (e) {
    ElMessage.error(e.message || '建账申请加载失败')
  } finally {
    loading.value = false
    prequotaLoading.value = false
  }
}

function openPrequota(row) {
  prequotaEditing.value = Boolean(row)
  prequotaForm.unit = row?.unit || ''
  prequotaForm.year = row?.year || 2027
  prequotaForm.project = row?.project || ''
  prequotaForm.projectName = row?.projectName || ''
  prequotaForm.preQuota = Number(row?.preQuota || 0)
  prequotaForm.remark = row?.remark || ''
  prequotaVisible.value = true
}

async function savePrequota() {
  const unit = prequotaForm.unit.trim()
  const project = prequotaForm.project.trim()
  const projectName = prequotaForm.projectName.trim()
  if (!unit) {
    ElMessage.warning('请填写使用单位')
    return
  }
  if (!/^\d{1,4}$/.test(project)) {
    ElMessage.warning('项目码应为 1—4 位数字')
    return
  }
  if (!projectName) {
    ElMessage.warning('请填写项目名称')
    return
  }
  prequotaBusy.value = true
  try {
    await ledgerApi.savePrequota({ ...prequotaForm })
    ElMessage.success('预额度已保存')
    prequotaVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message || '预额度保存失败')
  } finally {
    prequotaBusy.value = false
  }
}

function open(row) {
  current.value = row
  action.value = 'pass'
  opinion.value = ''
  approvedQuota.value = Number(row.quota || 0)
  if (row.preQuota != null && approvedQuota.value > Number(row.preQuota)) {
    approvedQuota.value = Number(row.preQuota)
  }
  visible.value = true
}

async function submit() {
  if (action.value === 'back' && !opinion.value.trim()) {
    ElMessage.warning('退回时必须填写审核意见')
    return
  }
  if (action.value === 'pass' && current.value?.preQuota != null &&
      Number(approvedQuota.value) > Number(current.value.preQuota)) {
    ElMessage.warning(`核定额度不能超过财务预额度 ${money(current.value.preQuota)}`)
    return
  }
  const text = action.value === 'pass'
    ? `通过并生成预算账号（核定额度 ${money(approvedQuota.value)}，较申请${delta.value >= 0 ? '调增' : '调减'} ${money(Math.abs(delta.value))}）`
    : '退回申请单位'
  await ElMessageBox.confirm(`确认${text}？`, '预算审核确认', { type: 'warning' })
  busy.value = true
  try {
    const res = await ledgerApi.reviewApplication(current.value.id, action.value, opinion.value, approvedQuota.value)
    ElMessage.success(
      action.value === 'pass'
        ? `已通过，生成预算账号 ${res.accountCode}`
        : '已退回申请单位'
    )
    visible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message || '审核提交失败')
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.prequota-panel {
  margin-bottom: 18px;
}

.prequota-sub {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 12px;
  line-height: 1.5;
}

.prequota-form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 18px;
}

.prequota-form-note {
  margin-top: 2px;
  padding: 10px 12px;
  border: 1px dashed #bfdbfe;
  border-radius: 6px;
  color: #475569;
  font-size: 12.5px;
  line-height: 1.7;
  background: #f8fbff;
}

.amount-stack {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  line-height: 1.25;
  white-space: nowrap;
}

.amount-stack small {
  color: #94a3b8;
  font-size: 11px;
}

.review-hint {
  margin: 16px 0 4px;
  padding: 12px 14px;
  border: 1px dashed #fcd34d;
  border-radius: 6px;
  background: #fffbeb;
  color: #713f12;
  font-size: 12.5px;
  line-height: 1.7;
}

.hint-title {
  font-weight: 600;
  margin-bottom: 4px;
}

.review-hint ul {
  margin: 0;
  padding-left: 18px;
}

.detail-sub {
  margin: 20px 0 12px;
  font-size: 14px;
  color: var(--navy);
}

.history-line {
  padding-left: 4px;
}

.history-opinion {
  margin-top: 3px;
  color: #64748b;
  font-size: 12.5px;
}

.quota-changed { color: #b45309; font-weight: 600; }
.quota-impact {
  margin: 16px 0 4px;
  padding: 13px 15px;
  border-radius: 7px;
  border: 1px solid #dbe7f3;
  background: #f8fbff;
}
.quota-impact.impact-up { border-color: #bbf7d0; background: #f0fdf4; }
.quota-impact.impact-down { border-color: #fde68a; background: #fffbeb; }
.quota-impact.impact-flat { border-color: #dbe7f3; background: #f8fbff; }
.impact-head { display: flex; align-items: center; justify-content: space-between; font-size: 13px; font-weight: 600; color: var(--navy); }
.impact-grid { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 10px; margin-top: 11px; }
.impact-grid span { display: block; font-size: 11px; color: #94a3b8; margin-bottom: 3px; }
.impact-grid b { font-size: 15px; color: #334155; font-variant-numeric: tabular-nums; }
.impact-grid .after { color: #15803d; }
.impact-grid .over { color: #dc2626; }
.impact-tip { margin: 10px 0 0; font-size: 12px; color: #64748b; line-height: 1.6; }
.quota-origin { margin-left: 12px; color: #94a3b8; font-size: 12px; }
@media (max-width: 760px) {
  .impact-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .quota-origin { display: block; margin: 6px 0 0; }
  .prequota-form-grid { grid-template-columns: 1fr; }
}
</style>
