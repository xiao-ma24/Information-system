<template>
  <div class="page">
    <!-- 顶部统计 -->
    <el-row :gutter="14" class="stat-row">
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card" :class="{ active: activeType === '' }"
                 @click="switchType('')">
          <div class="stat-name">全部待办</div>
          <div class="stat-num">{{ summary.total || 0 }} <span class="unit">项</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card" :class="{ active: activeType === 'venue' }"
                 @click="switchType('venue')">
          <div class="stat-name">场地借用</div>
          <div class="stat-num pending-color">{{ summary.venue || 0 }} <span class="unit">项</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card" :class="{ active: activeType === 'equipment' }"
                 @click="switchType('equipment')">
          <div class="stat-name">设备借用</div>
          <div class="stat-num pending-color">{{ summary.equipment || 0 }} <span class="unit">项</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card" :class="{ active: activeType === 'talent' }"
                 @click="switchType('talent')">
          <div class="stat-name">人才住房资格</div>
          <div class="stat-num pending-color">{{ summary.talent || 0 }} <span class="unit">项</span></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 待审列表 -->
    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <span class="card-title">
            待审核事项
            <el-tag v-if="total" type="danger" size="small" effect="dark" round>{{ total }}</el-tag>
          </span>
          <el-button :icon="Refresh" size="small" @click="load">刷新</el-button>
        </div>
      </template>

      <el-table :data="records" v-loading="loading" border stripe empty-text="暂无待审核事项">
        <el-table-column prop="typeName" label="类型" width="130">
          <template #default="{ row }">
            <el-tag size="small" :type="typeTag(row.type)" effect="plain">{{ row.typeName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请人" width="150">
          <template #default="{ row }">
            <div class="applicant">
              <el-avatar :size="26" class="app-avatar">{{ (row.applyName || '?').charAt(0) }}</el-avatar>
              <div>
                <div class="app-name">{{ row.applyName }}</div>
                <div class="app-id">{{ row.applyEmpId }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="target" label="申请对象" min-width="180" show-overflow-tooltip />
        <el-table-column prop="detail" label="申请内容" min-width="240" show-overflow-tooltip />
        <el-table-column prop="applyTime" label="申请日期" width="110" />
        <el-table-column label="状态" width="95" align="center">
          <template #default="{ row }">
            <el-tag size="small" type="warning">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" size="small" @click="openAudit(row, true)">通过</el-button>
            <el-button link type="danger" size="small" @click="openAudit(row, false)">驳回</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          :page-size="pageSize"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </el-card>

    <!-- 审核弹窗 -->
    <el-dialog v-model="dialogVisible" :title="auditPass ? '审核通过' : '驳回申请'" width="480px">
      <el-descriptions :column="1" border size="small" class="audit-info">
        <el-descriptions-item label="类型">{{ current.typeName }}</el-descriptions-item>
        <el-descriptions-item label="申请人">
          {{ current.applyName }}（{{ current.applyEmpId }}）
        </el-descriptions-item>
        <el-descriptions-item label="申请对象">{{ current.target }}</el-descriptions-item>
        <el-descriptions-item label="申请内容">{{ current.detail }}</el-descriptions-item>
        <el-descriptions-item v-if="current.extra" label="补充">
          {{ current.extra }}
        </el-descriptions-item>
      </el-descriptions>

      <el-form label-width="80px" class="audit-form">
        <el-form-item label="审核意见" :required="!auditPass">
          <el-input
            v-model="auditRemark"
            type="textarea"
            :rows="3"
            :placeholder="auditPass ? '可选，填写审核说明' : '驳回时必填，不少于 2 个字'"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button :type="auditPass ? 'success' : 'danger'" :loading="submitting" @click="submitAudit">
          确认{{ auditPass ? '通过' : '驳回' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { auditSummary, auditPending, doAudit } from '@/api/audit'

const summary = ref({})
const records = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const activeType = ref('')
const loading = ref(false)

const dialogVisible = ref(false)
const auditPass = ref(true)
const auditRemark = ref('')
const current = ref({})
const submitting = ref(false)

function typeTag(type) {
  return type === 'venue' ? 'primary' : type === 'equipment' ? 'warning' : 'success'
}

async function loadSummary() {
  try {
    const res = await auditSummary()
    summary.value = res.data || {}
  } catch (e) { /* 拦截器已提示 */ }
}

async function load() {
  loading.value = true
  try {
    const res = await auditPending({
      type: activeType.value || undefined,
      page: page.value,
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

function switchType(t) {
  activeType.value = t
  page.value = 1
  load()
}

function openAudit(row, pass) {
  current.value = row
  auditPass.value = pass
  auditRemark.value = ''
  dialogVisible.value = true
}

async function submitAudit() {
  if (!auditPass.value && auditRemark.value.trim().length < 2) {
    ElMessage.warning('驳回时必须填写审核意见')
    return
  }
  submitting.value = true
  try {
    await doAudit(current.value.type, current.value.id, auditPass.value, auditRemark.value)
    ElMessage.success(auditPass.value ? '已审核通过' : '已驳回')
    dialogVisible.value = false
    await Promise.all([load(), loadSummary()])
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadSummary()
  load()
})
</script>

<style scoped>
.page { padding: 4px; }

.stat-row { margin-bottom: 14px; }

.stat-card {
  cursor: pointer;
  text-align: center;
  transition: all 0.16s;
  border: 2px solid transparent;
}
.stat-card :deep(.el-card__body) { padding: 16px 12px; }
.stat-card:hover { border-color: #c6e2ff; }
.stat-card.active { border-color: #409eff; background: #ecf5ff; }

.stat-name { font-size: 13px; color: #909399; margin-bottom: 8px; }
.stat-num { font-size: 26px; font-weight: 600; color: #303133; }
.stat-num.pending-color { color: #e6a23c; }
.stat-num .unit { font-size: 13px; color: #909399; font-weight: normal; }

.card-head { display: flex; justify-content: space-between; align-items: center; }
.card-title { font-weight: 600; font-size: 15px; display: flex; align-items: center; gap: 8px; }

.applicant { display: flex; align-items: center; gap: 8px; }
.app-avatar { background: #409eff; color: #fff; font-size: 12px; flex-shrink: 0; }
.app-name { font-size: 13px; font-weight: 500; }
.app-id { font-size: 11px; color: #909399; }

.pager { display: flex; justify-content: flex-end; margin-top: 14px; }

.audit-info { margin-bottom: 16px; }
</style>