<template>
  <el-dialog
    v-model="visible"
    title="资产报废管理"
    width="1080px"
    top="6vh"
    destroy-on-close
    @open="loadAll"
  >
    <!-- 统计 -->
    <el-row :gutter="12" class="stat-row">
      <el-col :span="6">
        <div class="stat-card warn">
          <div class="stat-num">{{ stat.pending || 0 }}</div>
          <div class="stat-name">待审核</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card ok">
          <div class="stat-num">{{ stat.passed || 0 }}</div>
          <div class="stat-name">已通过</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-num">{{ stat.rejected || 0 }}</div>
          <div class="stat-name">已驳回</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card danger">
          <div class="stat-num">{{ stat.scrappedAssets || 0 }}</div>
          <div class="stat-name">已报废资产</div>
        </div>
      </el-col>
    </el-row>

    <!-- 操作栏 -->
    <div class="toolbar">
      <el-radio-group v-model="auditFilter" size="small" @change="loadScraps">
        <el-radio-button label="">全部</el-radio-button>
        <el-radio-button label="0">待审核</el-radio-button>
        <el-radio-button label="1">已通过</el-radio-button>
        <el-radio-button label="2">已驳回</el-radio-button>
      </el-radio-group>

      <el-input
        v-model="keyword"
        placeholder="搜索资产名称/编号"
        size="small"
        clearable
        style="width: 200px"
        @keyup.enter="loadScraps"
      />
      <el-button size="small" @click="loadScraps">查询</el-button>

      <div class="spacer" />
      <span class="role-hint">报废申请由设备使用人提交，此处仅供审批</span>
    </div>

    <!-- 报废记录列表 -->
    <el-table
      :data="records"
      v-loading="loading"
      border
      stripe
      size="small"
      empty-text="暂无报废记录"
      style="margin-top: 12px"
    >
      <el-table-column label="资产" min-width="180">
        <template #default="{ row }">
          <div class="asset-cell">
            <span class="asset-name">{{ row.assetName }}</span>
            <span class="asset-no">{{ row.assetNo }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="原值" width="110" align="right">
        <template #default="{ row }">
          {{ row.origValue ? Number(row.origValue).toLocaleString() + ' 元' : '—' }}
        </template>
      </el-table-column>
      <el-table-column prop="scrapReason" label="报废原因" min-width="200" show-overflow-tooltip />
      <el-table-column label="申请人" width="105">
        <template #default="{ row }">{{ row.applyEmpName }}</template>
      </el-table-column>
      <el-table-column label="申请时间" width="155">
        <template #default="{ row }">{{ fmtTime(row.applyTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="statusTag(row.auditStatus)">
            {{ row.auditStatusText }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="审批" min-width="170">
        <template #default="{ row }">
          <div v-if="row.auditStatus === '0'" class="muted">待处理</div>
          <div v-else>
            <div class="auditor">{{ row.auditorName || '—' }}</div>
            <div class="audit-opinion">{{ row.auditOpinion || '—' }}</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140" align="center" fixed="right">
        <template #default="{ row }">
          <template v-if="row.auditStatus === '0'">
            <el-button link type="success" size="small" @click="openAudit(row, true)">通过</el-button>
            <el-button link type="danger" size="small" @click="openAudit(row, false)">驳回</el-button>
          </template>
          <span v-else class="muted">已处理</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="page"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next"
        small
        @current-change="loadScraps"
      />
    </div>

    <!-- ============ 审批弹窗 ============ -->
    <el-dialog
      v-model="auditVisible"
      :title="auditPass ? '批准报废' : '驳回报废'"
      width="520px"
      append-to-body
    >
      <el-descriptions :column="1" border size="small" class="audit-info">
        <el-descriptions-item label="资产">
          {{ current.assetName }}（{{ current.assetNo }}）
        </el-descriptions-item>
        <el-descriptions-item label="原值">
          {{ current.origValue ? Number(current.origValue).toLocaleString() + ' 元' : '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="申请人">{{ current.applyEmpName }}</el-descriptions-item>
        <el-descriptions-item label="报废原因">{{ current.scrapReason }}</el-descriptions-item>
      </el-descriptions>

      <el-form label-width="80px">
        <el-form-item label="审批意见" :required="!auditPass">
          <el-input
            v-model="auditOpinion"
            type="textarea"
            :rows="3"
            :placeholder="auditPass ? '可选，填写审批说明' : '驳回时必填，至少 2 个字'"
          />
        </el-form-item>
      </el-form>

      <el-alert v-if="auditPass" type="warning" :closable="false" show-icon>
        <template #title>
          批准后该资产状态将变更为「报废」，且无法再被借用
        </template>
      </el-alert>

      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button :type="auditPass ? 'success' : 'danger'" :loading="submitting" @click="submitAudit">
          确认{{ auditPass ? '批准' : '驳回' }}
        </el-button>
      </template>
    </el-dialog>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { scrapStat, pageScraps, auditScrap } from '@/api/scrap'

const props = defineProps({
  modelValue: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const visible = ref(false)
watch(() => props.modelValue, (v) => { visible.value = v })
watch(visible, (v) => { emit('update:modelValue', v) })

// ---- 列表 ----
const stat = ref({})
const records = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const auditFilter = ref('')
const keyword = ref('')
const loading = ref(false)

// ---- 审批 ----
const auditVisible = ref(false)
const auditPass = ref(true)
const auditOpinion = ref('')
const current = ref({})

const submitting = ref(false)

function statusTag(s) {
  return s === '0' ? 'warning' : s === '1' ? 'success' : 'danger'
}

function fmtTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').substring(0, 16)
}

async function loadAll() {
  await Promise.all([loadStat(), loadScraps()])
}

async function loadStat() {
  try {
    const res = await scrapStat()
    stat.value = res.data || {}
  } catch (e) { /* 拦截器已提示 */ }
}

async function loadScraps() {
  loading.value = true
  try {
    const res = await pageScraps({
      auditStatus: auditFilter.value || undefined,
      keyword: keyword.value || undefined,
      pageNum: page.value,
      pageSize: pageSize.value
    })
    records.value = res.data.records || []
    total.value = res.data.total || 0
  } catch (e) {
    records.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

// ---- 申请 ----
// ---- 审批 ----
function openAudit(row, pass) {
  current.value = row
  auditPass.value = pass
  auditOpinion.value = ''
  auditVisible.value = true
}

async function submitAudit() {
  if (!auditPass.value && (!auditOpinion.value || auditOpinion.value.trim().length < 2)) {
    return ElMessage.warning('驳回时必须填写审批意见')
  }

  submitting.value = true
  try {
    const res = await auditScrap(current.value.scrapId, auditPass.value, auditOpinion.value)
    ElMessage.success(res.data?.message || (auditPass.value ? '已批准报废' : '已驳回报废'))
    auditVisible.value = false
    await loadAll()
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.stat-row {
  margin-bottom: 14px;
}

.stat-card {
  text-align: center;
  padding: 14px 10px;
  background: #f5f7fa;
  border-radius: 8px;
  border: 1px solid #ebeef5;
}

.stat-card.warn { background: #fdf6ec; border-color: #faecd8; }
.stat-card.ok { background: #f0f9eb; border-color: #e1f3d8; }
.stat-card.danger { background: #fef0f0; border-color: #fde2e2; }

.stat-num {
  font-size: 26px;
  font-weight: 600;
  color: #303133;
  line-height: 1.2;
}
.stat-card.warn .stat-num { color: #e6a23c; }
.stat-card.ok .stat-num { color: #67c23a; }
.stat-card.danger .stat-num { color: #f56c6c; }

.stat-name {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
}
.spacer { flex: 1; }
.role-hint { font-size: 12px; color: #909399; }

.asset-cell { display: flex; flex-direction: column; }
.asset-name { font-size: 13px; font-weight: 500; }
.asset-no { font-size: 11px; color: #909399; }

.auditor { font-size: 12px; color: #606266; }
.audit-opinion { font-size: 11px; color: #909399; line-height: 1.4; }

.muted { color: #c0c4cc; font-size: 12px; }

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.opt-row {
  display: flex;
  justify-content: space-between;
  gap: 16px;
}
.opt-sub { font-size: 12px; color: #909399; }

.notice {
  font-size: 12px;
  line-height: 1.7;
}

.audit-info { margin-bottom: 14px; }
</style>