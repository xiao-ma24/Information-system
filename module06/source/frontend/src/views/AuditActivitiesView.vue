<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ArrowRight,
  Calendar,
  CircleCheck,
  Clock,
  Document,
  User,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import {
  ACTIVITY_TYPE_LABEL,
  BIZ_TYPE,
} from '../constants'
import { formatDateTime, formatTimeRange } from '../utils/format'

const loading = ref(true)
const audits = ref([])
const activeTab = ref('pending')
const typeFilter = ref('')
const detailOpen = ref(false)
const reviewOpen = ref(false)
const selectedAudit = ref(null)
const reviewResult = ref(1)
const reviewOpinion = ref('')
const submitting = ref(false)

const filteredAudits = computed(() =>
  audits.value.filter((audit) => {
    if (activeTab.value === 'pending' && audit.audit_result !== 0) return false
    if (activeTab.value === 'history' && audit.audit_result === 0) return false
    if (typeFilter.value && String(audit.biz_type) !== typeFilter.value) return false
    return true
  }),
)

const pendingCount = computed(
  () => audits.value.filter((audit) => audit.audit_result === 0).length,
)

async function loadAudits() {
  loading.value = true
  try {
    audits.value = await api.audits.list({ biz_types: '4,5' })
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function openDetail(audit) {
  selectedAudit.value = audit
  detailOpen.value = true
}

function openReview(audit, result) {
  selectedAudit.value = audit
  reviewResult.value = result
  reviewOpinion.value =
    result === 1 ? '活动方案、时间地点与人员安排合理，同意发布。' : ''
  reviewOpen.value = true
}

async function submitReview() {
  if (reviewResult.value === 2 && !reviewOpinion.value.trim()) {
    ElMessage.warning('驳回申请时需要填写审核意见')
    return
  }
  submitting.value = true
  try {
    await api.audits.review(selectedAudit.value.audit_id, {
      audit_result: reviewResult.value,
      audit_opinion: reviewOpinion.value,
    })
    ElMessage.success(
      reviewResult.value === 1 ? '活动已通过审核并发布' : '活动申请已驳回',
    )
    reviewOpen.value = false
    detailOpen.value = false
    await loadAudits()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

onMounted(loadAudits)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="ACTIVITY REVIEW"
      title="活动审核"
      description="审核学生提交的文体、志愿活动。通过后活动自动发布，申请人成为该活动的负责人并进入后续管理流程。"
    >
      <template #actions>
        <el-button type="primary" @click="activeTab = 'pending'">
          待审 {{ pendingCount }} 项
        </el-button>
      </template>
    </PageHeader>

    <section class="activity-review-banner">
      <div>
        <span>ACTIVITY REVIEW DESK</span>
        <h2>把好活动安全与内容的第一道关</h2>
        <p>重点核对时间地点、参与容量或志愿工时标准，并确认负责人具备执行条件。</p>
      </div>
      <div class="review-banner-stats">
        <div><strong>{{ pendingCount }}</strong><span>待处理</span></div>
        <div><strong>{{ audits.filter((item) => item.biz_type === 4).length }}</strong><span>文体活动</span></div>
        <div><strong>{{ audits.filter((item) => item.biz_type === 5).length }}</strong><span>志愿活动</span></div>
      </div>
    </section>

    <section class="surface-card audit-card">
      <div class="audit-toolbar">
        <div class="audit-tabs">
          <button :class="{ active: activeTab === 'pending' }" @click="activeTab = 'pending'">
            待我审核 <span>{{ pendingCount }}</span>
          </button>
          <button :class="{ active: activeTab === 'history' }" @click="activeTab = 'history'">
            已处理
          </button>
          <button :class="{ active: activeTab === 'all' }" @click="activeTab = 'all'">
            全部
          </button>
        </div>
        <el-select v-model="typeFilter" clearable placeholder="全部活动类型">
          <el-option label="文体活动" value="4" />
          <el-option label="志愿活动" value="5" />
        </el-select>
      </div>

      <div v-loading="loading" class="activity-audit-grid">
        <article
          v-for="audit in filteredAudits"
          :key="audit.audit_id"
          class="activity-audit-card"
        >
          <div class="activity-audit-strip" :class="audit.biz_type === 4 ? 'sports' : 'volunteer'" />
          <div class="activity-audit-head">
            <span>{{ BIZ_TYPE[audit.biz_type] }}</span>
            <StatusTag :value="audit.audit_result" kind="audit" />
          </div>
          <h3>{{ audit.title }}</h3>
          <p>{{ audit.detail?.content }}</p>
          <div class="activity-audit-meta">
            <span><el-icon><Calendar /></el-icon>{{ formatTimeRange(audit.detail?.start_time, audit.detail?.end_time) }}</span>
            <span><el-icon><Document /></el-icon>{{ audit.detail?.location }}</span>
            <span><el-icon><User /></el-icon>{{ audit.submitter_name }} · {{ audit.submitter_college }}</span>
          </div>
          <div class="activity-audit-numbers">
            <div>
              <small>{{ audit.biz_type === 4 ? '活动类型' : '志愿者名额' }}</small>
              <strong>{{ audit.biz_type === 4 ? '文体活动' : `${audit.detail?.volunteer_num || 0} 人` }}</strong>
            </div>
            <div>
              <small>{{ audit.biz_type === 4 ? '人数上限' : '人均工时' }}</small>
              <strong>
                {{
                  audit.biz_type === 4
                    ? `${audit.detail?.capacity || 0} 人`
                    : `${audit.detail?.volunteer_hours || 0} h`
                }}
              </strong>
            </div>
            <div>
              <small>提交时间</small>
              <strong>{{ formatDateTime(audit.submit_time).slice(5) }}</strong>
            </div>
          </div>
          <div class="activity-audit-actions">
            <button class="text-button" @click="openDetail(audit)">
              查看详情 <el-icon><ArrowRight /></el-icon>
            </button>
            <template v-if="audit.audit_result === 0">
              <el-button size="small" plain @click="openReview(audit, 2)">驳回</el-button>
              <el-button size="small" type="primary" @click="openReview(audit, 1)">通过</el-button>
            </template>
            <span v-else class="reviewed-time">已由 {{ audit.auditor_name }} 处理</span>
          </div>
        </article>
      </div>

      <EmptyState
        v-if="!loading && !filteredAudits.length"
        title="当前没有活动审核"
        description="新的文体或志愿活动申请会显示在这里。"
      />
    </section>

    <el-drawer v-model="detailOpen" :with-header="false" size="540px">
      <div v-if="selectedAudit" class="activity-audit-detail">
        <div
          class="activity-detail-banner"
          :class="selectedAudit.biz_type === 4 ? 'sports' : 'volunteer'"
        >
          <button class="drawer-close" @click="detailOpen = false">×</button>
          <span>{{ ACTIVITY_TYPE_LABEL[selectedAudit.biz_type === 4 ? 'sports' : 'volunteer'] }}</span>
          <h2>{{ selectedAudit.title }}</h2>
          <StatusTag :value="selectedAudit.audit_result" kind="audit" />
        </div>
        <div class="activity-detail-body">
          <p class="detail-section-label">活动内容</p>
          <p class="detail-paragraph">{{ selectedAudit.detail?.content }}</p>
          <div class="detail-stat-grid">
            <div>
              <span>活动时间</span>
              <strong>{{ formatTimeRange(selectedAudit.detail?.start_time, selectedAudit.detail?.end_time) }}</strong>
            </div>
            <div>
              <span>活动地点</span>
              <strong>{{ selectedAudit.detail?.location }}</strong>
            </div>
            <div>
              <span>活动负责人</span>
              <strong>{{ selectedAudit.submitter_name }}</strong>
            </div>
            <div>
              <span>所属单位</span>
              <strong>{{ selectedAudit.submitter_college }}</strong>
            </div>
          </div>
          <div class="audit-cost-row">
            <span><el-icon><User /></el-icon> 人数与时长</span>
            <strong v-if="selectedAudit.biz_type === 4">
              {{ selectedAudit.detail?.capacity }} 人上限
            </strong>
            <strong v-else>
              {{ selectedAudit.detail?.volunteer_hours }} 小时/人 /
              {{ selectedAudit.detail?.volunteer_num }} 人
            </strong>
          </div>
          <p v-if="selectedAudit.audit_opinion" class="detail-section-label">审核意见</p>
          <div v-if="selectedAudit.audit_opinion" class="opinion-box">
            {{ selectedAudit.audit_opinion }}
          </div>
          <div v-if="selectedAudit.audit_result === 0" class="drawer-review-actions">
            <el-button plain @click="openReview(selectedAudit, 2)">驳回申请</el-button>
            <el-button type="primary" @click="openReview(selectedAudit, 1)">通过并发布</el-button>
          </div>
        </div>
      </div>
    </el-drawer>

    <el-dialog
      v-model="reviewOpen"
      :title="reviewResult === 1 ? '通过并发布活动' : '驳回活动申请'"
      width="500px"
      align-center
    >
      <p class="dialog-intro">
        <template v-if="reviewResult === 1">
          审核通过后活动立即发布，学生可开始报名，申请人将进入负责人工作流。
        </template>
        <template v-else>
          请填写具体驳回原因，申请人可修改后重新提交。
        </template>
      </p>
      <el-form label-position="top">
        <el-form-item label="审核结果">
          <el-radio-group v-model="reviewResult">
            <el-radio :value="1">通过</el-radio>
            <el-radio :value="2">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input
            v-model="reviewOpinion"
            type="textarea"
            :rows="4"
            maxlength="255"
            show-word-limit
            placeholder="填写审核依据或修改建议"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewOpen = false">取消</el-button>
        <el-button
          :type="reviewResult === 1 ? 'primary' : 'danger'"
          :loading="submitting"
          @click="submitReview"
        >
          确认{{ reviewResult === 1 ? '通过' : '驳回' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
