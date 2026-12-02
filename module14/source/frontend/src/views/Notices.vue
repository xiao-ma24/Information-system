<template>
  <div class="page">
    <el-row v-if="isInternal" :gutter="16">
      <el-col v-for="c in cards" :key="c.label" :xs="12" :md="5">
        <div class="stat" :style="{ borderTopColor: c.color }">
          <div class="stat-label">{{ c.label }}</div>
          <div class="stat-value num-strong" :style="{ color: c.color }">{{ c.value }}</div>
        </div>
      </el-col>
    </el-row>

    <div class="panel">
      <div class="filter-bar">
        <el-select v-if="isInternal" v-model="query.status" placeholder="全部状态" clearable>
          <el-option v-for="(v, k) in NOTICE_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
        <el-select v-model="query.type" placeholder="全部类型" clearable>
          <el-option v-for="t in NOTICE_TYPES" :key="t" :label="t" :value="t" />
        </el-select>
        <el-date-picker
          v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
          range-separator="至" start-placeholder="发布日期起" end-placeholder="发布日期止"
          style="width: 250px"
        />
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <span class="spacer"></span>
        <el-checkbox v-if="isDeptAdmin" v-model="onlyMine">只看我的</el-checkbox>
        <el-button v-if="isDeptAdmin" type="success" :icon="Plus" @click="openCreate">新建公告</el-button>
      </div>

      <el-table :data="displayedRows" v-loading="loading" stripe style="width: 100%" empty-text="暂无公告">
        <el-table-column prop="title" label="标题" min-width="240" show-overflow-tooltip />
        <el-table-column prop="notice_type" label="类型" width="90" />
        <el-table-column prop="publisher_name" label="发布人" width="100" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag :value="row.notice_status" :map="NOTICE_STATUS" />
          </template>
        </el-table-column>
        <el-table-column label="发布时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.published_at) }}</template>
        </el-table-column>
        <el-table-column prop="reviewer_name" label="审核人" width="100">
          <template #default="{ row }">{{ row.reviewer_name || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看正文</el-button>
            <el-button v-if="canEdit(row)" link type="warning" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canSubmit(row)"
              link type="primary" @click="onSubmit(row)"
            >提交审核</el-button>
            <el-button
              v-if="row.notice_status === 1 && isOffice"
              link type="success" @click="openReview(row)"
            >审核</el-button>
            <el-button
              v-if="row.notice_status === 2 && isOffice"
              link type="warning" @click="onWithdraw(row)"
            >撤回</el-button>
            <el-button
              v-if="isOffice && row.notice_status !== 2"
              link type="danger" @click="onDelete(row)"
            >删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 正文预览 -->
    <el-dialog v-model="detailVisible" :title="current?.title" width="760px" top="6vh" @closed="clearPreview">
      <el-descriptions v-if="current" :column="2" border size="small" class="meta">
        <el-descriptions-item label="类型">{{ current.notice_type }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <StatusTag :value="current.notice_status" :map="NOTICE_STATUS" />
        </el-descriptions-item>
        <el-descriptions-item label="发布人">{{ current.publisher_name }}</el-descriptions-item>
        <el-descriptions-item label="审核人">{{ current.reviewer_name || '—' }}</el-descriptions-item>
        <el-descriptions-item label="发布时间">{{ formatDateTime(current.published_at) }}</el-descriptions-item>
        <el-descriptions-item label="审核意见">{{ current.review_opinion || '—' }}</el-descriptions-item>
      </el-descriptions>

      <div class="viewer">
        <template v-if="current?.file_path">
          <el-alert v-if="textError || previewError" :title="textError || previewError" type="error" show-icon :closable="false" />
          <template v-else-if="isText(current.file_type)">
            <pre v-if="textBody !== null" class="notice-text">{{ textBody }}</pre>
            <div v-else class="notice-text muted">正文加载中…</div>
          </template>
          <img v-else-if="isImage(current.file_type) && previewUrl" :src="previewUrl" class="evidence" alt="正文" />
          <iframe v-else-if="isInlineAttachment(current.file_type) && previewUrl" :src="previewUrl" class="frame" title="正文" />
          <div v-else-if="previewLoading" class="notice-text muted">正文加载中…</div>
          <div class="file-tip">
            正文文件：<code>{{ current.file_name }}</code>
            <el-link v-if="!isInlineAttachment(current.file_type)" type="primary" @click="onDownload(current)">下载附件</el-link>
          </div>
        </template>
        <el-empty v-else description="该公告还没有绑定正文文件" :image-size="70" />
      </div>
    </el-dialog>

    <!-- 新建公告 -->
    <el-dialog v-model="createVisible" :title="editingId ? '编辑公告' : '新建公告'" width="560px" destroy-on-close>
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-width="90px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="createForm.title" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="类型" prop="noticeType">
          <el-select v-model="createForm.noticeType" style="width: 100%">
            <el-option v-for="t in NOTICE_TYPES" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="正文文件" prop="contentFileId">
          <el-upload :auto-upload="false" :show-file-list="false" accept=".pdf,.txt,.md,.jpg,.jpeg,.png,.doc,.docx" :on-change="onUploadContent" style="margin-right:8px"><el-button size="small">上传本机文件</el-button></el-upload>
          <el-select v-model="createForm.contentFileId" filterable style="width: 100%" placeholder="选择已上传的正文文件">
            <el-option v-for="f in files" :key="f.file_id" :label="`${f.file_name}（${f.file_type}）`" :value="f.file_id" />
          </el-select>
          <div class="muted small">可直接上传本机文件，也可以从已有文件中选择</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">保存为草稿</el-button>
      </template>
    </el-dialog>

    <!-- 审核 -->
    <el-dialog v-model="reviewVisible" title="审核公告" width="480px">
      <p class="muted">{{ current?.title }}</p>
      <el-form label-width="80px">
        <el-form-item label="审核结果">
          <el-radio-group v-model="reviewForm.pass">
            <el-radio :value="true">通过并发布</el-radio>
            <el-radio :value="false">退回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input v-model="reviewForm.opinion" type="textarea" :rows="3"
                    :placeholder="reviewForm.pass ? '选填' : '退回时必填'" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitReview">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import StatusTag from '../components/StatusTag.vue'
import { fileApi, noticeApi } from '../api'
import { attachmentUrl, isInlineAttachment, redirectToLogin } from '../utils/deployment'
import { useAttachmentPreview } from '../utils/attachmentPreview'
import { INTERNAL_ROLES, NOTICE_STATUS, NOTICE_TYPES } from '../utils/dict'
import { formatDateTime } from '../utils/format'
import { session } from '../utils/session'

const user = computed(() => session.user)
const isInternal = computed(() => INTERNAL_ROLES.includes(user.value?.role))
const isDeptAdmin = computed(() => user.value?.role === '部门管理员')
/** 办公室：审核与撤回 */
const isOffice = computed(() => user.value?.department === '办公室' && user.value?.role !== '系统管理员')

const loading = ref(false)
const submitting = ref(false)
const rows = ref([])
const onlyMine = ref(false)
const displayedRows = computed(() => onlyMine.value ? rows.value.filter(r => r.publisher_id === user.value?.personId) : rows.value)
const files = ref([])
const stats = ref({})
const query = reactive({ status: null, type: '' })
/** 时间范围：[起, 止]，null 表示不限 */
const dateRange = ref(null)

const cards = computed(() => [
  { label: '草稿', value: stats.value.draft ?? 0, color: '#909399' },
  { label: '待审核', value: stats.value.pending ?? 0, color: '#e6a23c' },
  { label: '已发布', value: stats.value.published ?? 0, color: '#67c23a' },
  { label: '已退回', value: stats.value.rejected ?? 0, color: '#f56c6c' },
  { label: '已撤回', value: stats.value.withdrawn ?? 0, color: '#c0c4cc' }
])

function canSubmit(row) {
  if (!isDeptAdmin.value) return false
  if (row.notice_status !== 0 && row.notice_status !== 3) return false
  return row.publisher_id === user.value?.personId
}

function isImage(type) {
  return ['png', 'jpg', 'jpeg', 'gif', 'webp'].includes(String(type || '').toLowerCase())
}

function isText(type) {
  return ['txt', 'md', 'text', 'log'].includes(String(type || '').toLowerCase())
}

/** 纯文本正文直接读进来渲染，不再用 iframe（iframe 会加载成另一个页面） */
const textBody = ref(null)
const textError = ref('')
const { previewUrl, previewError, previewLoading, clearPreview, loadPreview, downloadAttachment } = useAttachmentPreview()

async function onDownload(file) {
  try {
    await downloadAttachment(file.file_path, file.file_name)
  } catch (e) {
    ElMessage.error(`下载失败：${e.message}`)
  }
}

async function loadText(path) {
  textBody.value = null
  textError.value = ''
  try {
    const res = await fetch(attachmentUrl(path))
    if (res.status === 401) redirectToLogin()
    if (!res.ok) throw new Error(`HTTP ${res.status}`)
    textBody.value = await res.text()
  } catch (e) {
    textError.value = `正文文件读取失败：${e.message}`
  }
}

async function load() {
  loading.value = true
  try {
    rows.value = (await noticeApi.list({
      status: isInternal.value ? (query.status ?? undefined) : undefined,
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
    files.value = (await noticeApi.files()) || []
    if (isInternal.value) stats.value = await noticeApi.statistics()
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
    current.value = await noticeApi.detail(row.notice_id)
    detailVisible.value = true
    if (isText(current.value?.file_type)) loadText(current.value.file_path)
    else {
      textBody.value = null
      textError.value = ''
      if (isInlineAttachment(current.value?.file_type)) loadPreview(current.value.file_path)
    }
  } catch (e) {
    ElMessage.error(e.message)
  }
}

// ---------------- 新建 ----------------
const createVisible = ref(false)
const createRef = ref(null)
const createForm = reactive({ title: '', noticeType: '通知', contentFileId: null })
const editingId = ref(null)
const createRules = {
  title: [{ required: true, message: '请填写标题', trigger: 'blur' }],
  noticeType: [{ required: true, message: '请选择类型', trigger: 'change' }],
  contentFileId: [{ required: true, message: '请选择正文文件', trigger: 'change' }]
}

async function onUploadContent(file) {
  try {
    const r = await fileApi.upload(file.raw)
    files.value.unshift({ file_id: r.file_id, file_name: r.file_name, file_type: r.file_type })
    createForm.contentFileId = r.file_id
    ElMessage.success('已上传：' + r.file_name)
  } catch (e) { ElMessage.error(e.message) }
}

function openCreate() {
  editingId.value = null
  createForm.title = ''
  createForm.noticeType = '通知'
  createForm.contentFileId = null
  createVisible.value = true
}

async function openEdit(row) {
  editingId.value = row.notice_id
  createForm.title = row.title
  createForm.noticeType = row.notice_type || '通知'
  createForm.contentFileId = row.content_file_id || null
  createVisible.value = true
}

function canEdit(row) {
  if (!(row.notice_status === 0 || row.notice_status === 3)) return false
  return isOffice.value || row.publisher_id === user.value?.personId
}

async function submitCreate() {
  const ok = await createRef.value.validate().catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    if (editingId.value) {
      await noticeApi.update(editingId.value, { ...createForm })
      ElMessage.success('已保存修改')
    } else {
      await noticeApi.create({ ...createForm })
      ElMessage.success('已保存为草稿')
    }
    createVisible.value = false
    load()
    loadMeta()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

// ---------------- 提交 / 审核 / 撤回 / 删除 ----------------
async function onSubmit(row) {
  try {
    await ElMessageBox.confirm(`确认提交《${row.title}》送审？`, '提交审核', { type: 'info' })
    await noticeApi.submit(row.notice_id)
    ElMessage.success('已提交审核')
    load()
    loadMeta()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作失败')
  }
}

const reviewVisible = ref(false)
const reviewForm = reactive({ pass: true, opinion: '' })

function openReview(row) {
  current.value = row
  reviewForm.pass = true
  reviewForm.opinion = ''
  reviewVisible.value = true
}

async function submitReview() {
  if (!reviewForm.pass && !reviewForm.opinion.trim()) {
    ElMessage.warning('退回时必须填写审核意见')
    return
  }
  submitting.value = true
  try {
    await noticeApi.review(current.value.notice_id, { ...reviewForm })
    ElMessage.success(reviewForm.pass ? '已通过并发布' : '已退回')
    reviewVisible.value = false
    load()
    loadMeta()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function onWithdraw(row) {
  try {
    await ElMessageBox.confirm(`确认撤回《${row.title}》？`, '撤回确认', { type: 'warning' })
    await noticeApi.withdraw(row.notice_id)
    ElMessage.success('已撤回')
    load()
    loadMeta()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作失败')
  }
}

async function onDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除《${row.title}》？`, '删除确认', { type: 'warning' })
    await noticeApi.remove(row.notice_id)
    ElMessage.success('已删除')
    load()
    loadMeta()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作失败')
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
  padding: 14px 16px;
  margin-bottom: 16px;
}
.stat-label { color: #606266; font-size: 13px; }
.stat-value { font-size: 26px; line-height: 1.3; margin-top: 4px; }
.spacer { flex: 1; }
.meta { margin-bottom: 12px; }
.viewer { margin-top: 8px; }
.frame { width: 100%; height: 420px; border: 1px solid #ebeef5; border-radius: 6px; }
.notice-text {
  max-height: 60vh;
  overflow: auto;
  margin: 0;
  padding: 16px 18px;
  background: #fafbfc;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  font-family: "Microsoft YaHei", "PingFang SC", sans-serif;
  font-size: 14px;
  line-height: 1.9;
  white-space: pre-wrap;
  word-break: break-word;
  color: #303133;
}
.evidence { max-width: 100%; border-radius: 6px; border: 1px solid #ebeef5; }
.file-tip { margin-top: 8px; font-size: 12px; color: #909399; display: flex; gap: 12px; align-items: center; }
.small { font-size: 12px; }
</style>
