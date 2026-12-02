<template>
  <div class="page">
    <el-row v-if="isOffice" :gutter="16">
      <el-col v-for="c in cards" :key="c.label" :xs="12" :md="6">
        <div class="stat" :style="{ borderTopColor: c.color }">
          <div class="stat-label">{{ c.label }}</div>
          <div class="stat-value num-strong" :style="{ color: c.color }">{{ c.value }}</div>
        </div>
      </el-col>
    </el-row>

    <div class="panel">
      <div class="filter-bar">
        <el-select v-model="query.status" placeholder="全部状态" clearable>
          <el-option v-for="(v, k) in COMPLAINT_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
        <el-select v-model="query.type" placeholder="全部类型" clearable>
          <el-option v-for="t in COMPLAINT_TYPES" :key="t" :label="t" :value="t" />
        </el-select>
        <el-date-picker
          v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
          range-separator="至" start-placeholder="投诉日期起" end-placeholder="投诉日期止"
          style="width: 250px"
        />
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <span class="spacer"></span>
        <el-button v-if="isSelfOnly" type="success" :icon="Plus" @click="openCreate">提交投诉</el-button>
      </div>

      <el-table :data="rows" v-loading="loading" stripe style="width: 100%" empty-text="暂无投诉">
        <el-table-column prop="complaint_no" label="投诉单号" width="160" />
        <el-table-column prop="complainant_name" label="投诉人" width="90" />
        <el-table-column prop="complaint_target" label="投诉对象" min-width="160" show-overflow-tooltip />
        <el-table-column prop="complaint_type" label="类型" width="100" />
        <el-table-column prop="responsible_dept" label="责任部门" width="130" show-overflow-tooltip />
        <el-table-column prop="handler_name" label="处理人" width="90">
          <template #default="{ row }">{{ row.handler_name || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <StatusTag :value="row.complaint_status" :map="COMPLAINT_STATUS" />
          </template>
        </el-table-column>
        <el-table-column label="投诉时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.complained_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.complaint_status === 0 && isOffice"
              link type="primary" @click="openAssign(row)"
            >分派</el-button>
            <el-button
              v-if="row.complaint_status === 1 && canClose(row)"
              link type="success" @click="openClose(row)"
            >办结</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="投诉详情" width="760px" top="6vh" @closed="clearPreview">
      <el-descriptions v-if="current" :column="2" border size="small">
        <el-descriptions-item label="投诉单号">{{ current.complaint_no }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <StatusTag :value="current.complaint_status" :map="COMPLAINT_STATUS" />
        </el-descriptions-item>
        <el-descriptions-item label="投诉人">{{ current.complainant_name }}</el-descriptions-item>
        <el-descriptions-item label="投诉时间">{{ formatDateTime(current.complained_at) }}</el-descriptions-item>
        <el-descriptions-item label="投诉对象">{{ current.complaint_target }}</el-descriptions-item>
        <el-descriptions-item label="投诉类型">{{ current.complaint_type }}</el-descriptions-item>
        <el-descriptions-item label="责任部门">{{ current.responsible_dept }}</el-descriptions-item>
        <el-descriptions-item label="处理人">{{ current.handler_name || '—' }}</el-descriptions-item>
        <el-descriptions-item label="处理结果" :span="2">{{ current.result || '—' }}</el-descriptions-item>
        <el-descriptions-item label="办结时间" :span="2">{{ formatDateTime(current.closed_at) }}</el-descriptions-item>
      </el-descriptions>

      <div v-if="current?.file_path" class="evidence-box">
        <div class="evidence-title">投诉证据</div>
        <el-alert v-if="previewError" :title="previewError" type="error" show-icon :closable="false" />
        <img v-else-if="isImage(current.file_type) && previewUrl" :src="previewUrl" class="evidence" alt="证据" />
        <iframe v-else-if="isInlineAttachment(current.file_type) && previewUrl" :src="previewUrl" class="frame" title="证据" />
        <div v-else-if="previewLoading" class="muted">证据加载中…</div>
        <div class="file-tip">
          <code>{{ current.file_name }}</code>
          <el-link type="primary" @click="onDownload(current)">
            下载附件
          </el-link>
        </div>
      </div>

      <el-divider content-position="left">流转记录</el-divider>
      <el-timeline v-if="current?.traces?.length">
        <el-timeline-item
          v-for="t in current.traces" :key="t.trace_id"
          :timestamp="formatDateTime(t.created_at)" placement="top"
          :type="t.action === 'CLOSE' ? 'success' : t.action === 'ASSIGN' ? 'primary' : 'info'"
        >
          <b>{{ actionText(t.action) }}</b>
          <span class="muted">　{{ statusText(t.from_status) }} → {{ statusText(t.to_status) }}</span>
          <div class="muted small">{{ t.operator_name }}：{{ t.opinion || '—' }}</div>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无流转记录" :image-size="60" />
    </el-dialog>

    <!-- 提交投诉 -->
    <el-dialog v-model="createVisible" title="提交投诉" width="560px" destroy-on-close>
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-width="90px">
        <el-form-item label="投诉对象" prop="complaintTarget">
          <el-input v-model="createForm.complaintTarget" maxlength="100"
                    placeholder="如 第二食堂3号窗口 / 1号楼宿管值班室" />
        </el-form-item>
        <el-form-item label="投诉类型" prop="complaintType">
          <el-select v-model="createForm.complaintType" style="width: 100%">
            <el-option v-for="t in COMPLAINT_TYPES" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="证据文件" prop="contentFileId">
          <el-upload :auto-upload="false" :show-file-list="false" accept=".jpg,.jpeg,.png,.pdf,.txt,.doc,.docx" :on-change="onUploadEvidence" style="margin-right:8px"><el-button size="small">上传本机文件</el-button></el-upload>
          <el-select v-model="createForm.contentFileId" filterable style="width: 100%" placeholder="选择证据文件">
            <el-option v-for="f in files" :key="f.file_id" :label="`${f.file_name}（${f.file_type}）`" :value="f.file_id" />
          </el-select>
          <div class="muted small">投诉必须附上正文或证据文件</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">提交</el-button>
      </template>
    </el-dialog>

    <!-- 分派 -->
    <el-dialog v-model="assignVisible" title="分派投诉" width="480px">
      <p class="muted">{{ current?.complaint_no }} · {{ current?.complaint_target }}</p>
      <el-form label-width="90px">
        <el-form-item label="责任部门">
          <el-select v-model="assignForm.responsibleDept" style="width: 100%" @change="assignForm.handlerId = null">
            <el-option v-for="d in DEPTS" :key="d" :label="d" :value="d" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理人">
          <el-select v-model="assignForm.handlerId" filterable style="width: 100%" placeholder="选择处理人">
            <el-option v-for="p in deptHandlers" :key="p.person_id" :label="`${p.name} · ${p.department}`" :value="p.person_id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAssign">确认分派</el-button>
      </template>
    </el-dialog>

    <!-- 办结 -->
    <el-dialog v-model="closeVisible" title="办结投诉" width="480px">
      <p class="muted">{{ current?.complaint_no }}</p>
      <el-input v-model="closeResult" type="textarea" :rows="4" maxlength="500" show-word-limit
                placeholder="填写处理结果与整改情况" />
      <template #footer>
        <el-button @click="closeVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitClose">确认办结</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import StatusTag from '../components/StatusTag.vue'
import { complaintApi, metaApi, noticeApi } from '../api'
import { isInlineAttachment } from '../utils/deployment'
import { useAttachmentPreview } from '../utils/attachmentPreview'
import { COMPLAINT_STATUS, COMPLAINT_TYPES } from '../utils/dict'
import { formatDateTime } from '../utils/format'
import { session } from '../utils/session'

const DEPTS = ['物业服务中心', '饮食中心', '运行保障中心', '车辆管理中心', '住宿服务中心']
const { previewUrl, previewError, previewLoading, clearPreview, loadPreview, downloadAttachment } = useAttachmentPreview()

async function onDownload(file) {
  try {
    await downloadAttachment(file.file_path, file.file_name)
  } catch (e) {
    ElMessage.error(`下载失败：${e.message}`)
  }
}

const user = computed(() => session.user)
const isSelfOnly = computed(() => ['学生', '教职工'].includes(user.value?.role))
const isOffice = computed(() => user.value?.department === '办公室' && user.value?.role !== '系统管理员')

const loading = ref(false)
const submitting = ref(false)
const rows = ref([])
const files = ref([])
const handlers = ref([])
const stats = ref({})
const query = reactive({ status: null, type: '' })
/** 时间范围：[起, 止]，null 表示不限 */
const dateRange = ref(null)

const cards = computed(() => [
  { label: '待受理', value: stats.value.pending ?? 0, color: '#e6a23c' },
  { label: '处理中', value: stats.value.doing ?? 0, color: '#409eff' },
  { label: '已办结', value: stats.value.closed ?? 0, color: '#67c23a' },
  { label: '累计', value: stats.value.total ?? 0, color: '#909399' }
])

function isImage(type) {
  return ['png', 'jpg', 'jpeg', 'gif', 'webp'].includes(String(type || '').toLowerCase())
}

function actionText(a) {
  return { CREATE: '提交投诉', ASSIGN: '分派', FEEDBACK: '处理反馈', REOPEN: '重新打开', CLOSE: '办结' }[a] || a
}

function statusText(s) {
  if (s === null || s === undefined) return '—'
  return COMPLAINT_STATUS[s]?.label || s
}

/** 处理人本人可以办结 */
function canClose(row) {
  // 办结只归处理人本人；办公室只负责分派，不显示办结按钮
  return row.handler_id != null && row.handler_id === user.value?.personId
}

async function load() {
  loading.value = true
  try {
    rows.value = (await complaintApi.list({
      status: query.status ?? undefined,
      type: query.type || undefined,
      dateFrom: dateRange.value?.[0],
      dateTo: dateRange.value?.[1]
    })) || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function loadMeta() {
  try {
    if (isOffice.value) stats.value = await complaintApi.statistics()
    files.value = (await noticeApi.files()) || []
    const ps = (await metaApi.persons()) || []
    handlers.value = ps.filter((p) => p.person_category === '后勤员工')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

// ---------------- 详情 ----------------
const detailVisible = ref(false)
const current = ref(null)

async function openDetail(row) {
  try {
    clearPreview()
    current.value = await complaintApi.detail(row.complaint_id)
    detailVisible.value = true
    if (isInlineAttachment(current.value?.file_type)) loadPreview(current.value.file_path)
  } catch (e) {
    ElMessage.error(e.message)
  }
}

// ---------------- 提交 ----------------
const createVisible = ref(false)
const createRef = ref(null)
const createForm = reactive({ complaintTarget: '', complaintType: '服务态度', contentFileId: null })
const createRules = {
  complaintTarget: [{ required: true, message: '请填写投诉对象', trigger: 'blur' }],
  complaintType: [{ required: true, message: '请选择类型', trigger: 'change' }],
  contentFileId: [{ required: true, message: '请选择证据文件', trigger: 'change' }]
}

async function onUploadEvidence(file) {
  try {
    const r = await fileApi.upload(file.raw)
    files.value.unshift({ file_id: r.file_id, file_name: r.file_name, file_type: r.file_type })
    createForm.contentFileId = r.file_id
    ElMessage.success('已上传：' + r.file_name)
  } catch (e) { ElMessage.error(e.message) }
}

function openCreate() {
  createForm.complaintTarget = ''
  createForm.complaintType = '服务态度'
  createForm.contentFileId = null
  createVisible.value = true
}

async function submitCreate() {
  const ok = await createRef.value.validate().catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    const d = await complaintApi.create({ ...createForm })
    ElMessage.success(`投诉已提交：${d.complaint_no}`)
    createVisible.value = false
    load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

// ---------------- 分派 ----------------
const assignVisible = ref(false)
const assignForm = reactive({ responsibleDept: '物业服务中心', handlerId: null })
const deptHandlers = computed(() => handlers.value.filter(p => p.department === assignForm.responsibleDept))

function openAssign(row) {
  current.value = row
  assignForm.responsibleDept = row.responsible_dept && DEPTS.includes(row.responsible_dept)
    ? row.responsible_dept : '物业服务中心'
  assignForm.handlerId = null
  assignVisible.value = true
}

async function submitAssign() {
  if (!assignForm.handlerId) {
    ElMessage.warning('请指定处理人')
    return
  }
  submitting.value = true
  try {
    await complaintApi.assign(current.value.complaint_id, { ...assignForm })
    ElMessage.success('已分派')
    assignVisible.value = false
    load()
    loadMeta()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

// ---------------- 办结 ----------------
const closeVisible = ref(false)
const closeResult = ref('')

function openClose(row) {
  current.value = row
  closeResult.value = ''
  closeVisible.value = true
}

async function submitClose() {
  if (!closeResult.value.trim()) {
    ElMessage.warning('请填写处理结果')
    return
  }
  submitting.value = true
  try {
    await complaintApi.close(current.value.complaint_id, { result: closeResult.value })
    ElMessage.success('已办结')
    closeVisible.value = false
    load()
    loadMeta()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  load()
  loadMeta()
})
</script>

<style scoped>
.stat {
  background: #fff;
  border-radius: 8px;
  border-top: 3px solid #409eff;
  box-shadow: var(--lg-shadow);
  padding: 16px;
  margin-bottom: 16px;
}
.stat-label { color: #606266; font-size: 13px; }
.stat-value { font-size: 28px; line-height: 1.2; margin-top: 4px; }
.spacer { flex: 1; }
.evidence-box { margin-top: 14px; }
.evidence-title { font-weight: 600; margin-bottom: 8px; }
.evidence { max-width: 100%; border-radius: 6px; border: 1px solid #ebeef5; }
.frame { width: 100%; height: 360px; border: 1px solid #ebeef5; border-radius: 6px; }
.file-tip { margin-top: 8px; font-size: 12px; color: #909399; display: flex; gap: 12px; align-items: center; }
.small { font-size: 12px; }
</style>
