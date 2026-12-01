<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>预算建账申请</h1>
        <p class="page-sub">
          按“年度＋使用单位＋项目”提交预算账号建账申请；财务审核通过后生成 16 位预算账号并写入额度台账，退回会记录审核意见。财务预额度由财务人员设置，本部门只能查看且申请额度不得超过上限。
        </p>
      </div>
      <el-button type="primary" @click="openCreate">新建申请</el-button>
    </header>

    <div class="card-grid card-grid-3">
      <div class="stat-card">
        <div class="stat-label">申请总数</div>
        <div class="stat-value">{{ rows.length }}</div>
        <div class="stat-hint">本部门全部建账申请</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">待财务审核</div>
        <div class="stat-value">{{ pending.length }}</div>
        <div class="stat-hint">提交后等待财务审核岗处理</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">已通过额度</div>
        <div class="stat-value">{{ money(approvedQuota) }}</div>
        <div class="stat-hint">审核通过后下达的预算额度</div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <h2>申请记录</h2>
        <el-radio-group v-model="statusFilter" size="small">
          <el-radio-button label="">全部</el-radio-button>
          <el-radio-button label="待审核">待审核</el-radio-button>
          <el-radio-button label="已通过">已通过</el-radio-button>
          <el-radio-button label="已退回">已退回</el-radio-button>
        </el-radio-group>
      </div>
      <el-table v-loading="loading" :data="shown" stripe empty-text="还没有建账申请">
        <el-table-column prop="id" label="申请单号" min-width="135" show-overflow-tooltip />
        <el-table-column prop="project" label="项目" width="65" />
        <el-table-column prop="projectName" label="项目名称" min-width="120" show-overflow-tooltip />
        <el-table-column label="申请额度" width="105" align="right">
          <template #default="{ row }">{{ money(row.quota) }}</template>
        </el-table-column>
        <el-table-column label="预额度" width="100" align="right">
          <template #default="{ row }">{{ row.preQuota == null ? '—' : money(row.preQuota) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <el-tag disable-transitions :type="tagType(row.status)" size="small" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="createdAt" label="提交时间" width="140" />
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="createVisible" title="新建预算账号申请" :width="isNarrow ? '94vw' : '640px'" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="form-grid">
          <el-form-item label="使用单位">
            <el-input :model-value="auth.user?.dept" disabled />
          </el-form-item>
          <el-form-item label="预算年度" prop="year">
            <el-select v-model="form.year" style="width: 100%" @change="loadPreQuota">
              <el-option v-for="y in years" :key="y" :label="y + ' 年'" :value="y" />
            </el-select>
          </el-form-item>
          <el-form-item label="项目码" prop="project">
            <el-input v-model="form.project" maxlength="4" placeholder="如 04" @blur="loadPreQuota" />
          </el-form-item>
          <el-form-item label="项目名称" prop="projectName">
            <el-input v-model="form.projectName" maxlength="80" placeholder="如 实验设备购置" />
          </el-form-item>
        </div>
        <el-form-item label="财务预额度">
          <el-input :model-value="preQuota == null ? '未设置（请先联系财务）' : money(preQuota)" disabled />
          <div class="field-note" :class="{ 'field-note-warn': preQuota == null }">
            该额度由财务人员设置，部门只读；申请额度不得超过此上限。
          </div>
        </el-form-item>
        <el-form-item label="申请额度" prop="quota">
          <el-input-number v-model="form.quota" :min="0" :max="preQuota == null ? 0 : preQuota" :precision="2" :step="1000" :disabled="preQuota == null" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="申请理由" prop="reason">
          <el-input v-model="form.reason" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="说明项目用途、预算测算依据等" />
        </el-form-item>
        <div class="form-note">
          提交后由财务审核岗审核。审核通过自动生成 16 位预算账号并建账；申请额度为 0 时账号建账后为冻结状态。财务预额度由财务端维护，本页只读展示。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="submit">提交申请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="预算账号申请详情" :width="isNarrow ? '94vw' : '700px'" destroy-on-close>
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
          <el-descriptions-item label="申请人">{{ current.applicant }}（{{ current.applicantNo }}）</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ current.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="生成账号">{{ current.accountCode || '审核通过后生成' }}</el-descriptions-item>
          <el-descriptions-item label="审核人">{{ current.reviewedBy || '—' }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ current.reviewedAt || '—' }}</el-descriptions-item>
          <el-descriptions-item label="审核意见">{{ current.reviewOpinion || '—' }}</el-descriptions-item>
          <el-descriptions-item label="申请理由" :span="2">{{ current.reason }}</el-descriptions-item>
        </el-descriptions>

        <h3 class="detail-sub">流转记录</h3>
        <el-timeline class="history-line">
          <el-timeline-item v-for="(h, i) in current.history || []" :key="i" :timestamp="h.time" placement="top">
            <b>{{ h.node }}</b> · {{ h.by }}
            <div v-if="h.opinion" class="history-opinion">{{ h.opinion }}</div>
          </el-timeline-item>
        </el-timeline>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ledgerApi } from '../api'
import { auth } from '../store/auth'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()
const loading = ref(false)
const busy = ref(false)
const rows = ref([])
const statusFilter = ref('')
const createVisible = ref(false)
const detailVisible = ref(false)
const current = ref(null)
const formRef = ref()
const preQuota = ref(null)

const years = [2026, 2027, 2028]
const form = reactive({ year: 2027, project: '', projectName: '', quota: 0, reason: '' })
const rules = {
  year: [{ required: true, message: '请选择预算年度', trigger: 'change' }],
  project: [
    { required: true, message: '请填写项目码', trigger: 'blur' },
    { pattern: /^\d{1,4}$/, message: '项目码应为 1—4 位数字', trigger: 'blur' }
  ],
  projectName: [{ required: true, message: '请填写项目名称', trigger: 'blur' }],
  quota: [{ required: true, message: '请填写申请额度', trigger: 'change' }],
  reason: [{ required: true, message: '请填写申请理由', trigger: 'blur' }]
}

const money = (n) => '¥' + Number(n || 0).toFixed(2)
const pending = computed(() => rows.value.filter((r) => r.status === '待审核'))
const approvedQuota = computed(() =>
  rows.value.filter((r) => r.status === '已通过').reduce((s, r) => s + Number(r.quota || 0), 0)
)
const shown = computed(() => (statusFilter.value ? rows.value.filter((r) => r.status === statusFilter.value) : rows.value))

function tagType(status) {
  if (status === '已通过') return 'success'
  if (status === '已退回') return 'danger'
  return 'warning'
}

async function load() {
  loading.value = true
  try {
    rows.value = await ledgerApi.applications()
  } catch (e) {
    ElMessage.error(e.message || '申请列表加载失败')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.year = 2027
  form.project = ''
  form.projectName = ''
  form.quota = 0
  form.reason = ''
  preQuota.value = null
  createVisible.value = true
}

async function loadPreQuota() {
  const project = form.project.trim()
  if (!/^\d{1,4}$/.test(project)) {
    preQuota.value = null
    return
  }
  try {
    const res = await ledgerApi.prequota(form.year, project)
    preQuota.value = res?.preQuota == null ? null : Number(res.preQuota)
  } catch (e) {
    preQuota.value = null
  }
  if (preQuota.value == null) {
    form.quota = 0
  } else if (Number(form.quota) > preQuota.value) {
    form.quota = preQuota.value
    ElMessage.warning(`申请额度已自动压减到财务预额度 ${money(preQuota.value)}`)
  }
}

function openDetail(row) {
  current.value = row
  detailVisible.value = true
}

async function submit() {
  await formRef.value.validate()
  if (preQuota.value == null) {
    ElMessage.warning('该单位该年度该项目尚未设置财务预额度，请联系财务人员设置后再申报')
    return
  }
  if (Number(form.quota) > preQuota.value) {
    ElMessage.warning(`申请额度不能超过财务预额度 ${money(preQuota.value)}`)
    return
  }
  busy.value = true
  try {
    await ledgerApi.apply({ ...form })
    ElMessage.success('申请已提交，等待财务审核')
    createVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message || '提交失败')
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 18px;
}

.form-note {
  margin-top: 2px;
  padding: 10px 12px;
  border: 1px dashed #bfdbfe;
  border-radius: 6px;
  color: #475569;
  font-size: 12.5px;
  line-height: 1.7;
  background: #f8fbff;
}

.field-note {
  margin-top: 5px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.6;
}

.field-note-warn {
  color: #b45309;
}

.detail-sub {
  margin: 22px 0 12px;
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

@media (max-width: 720px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
