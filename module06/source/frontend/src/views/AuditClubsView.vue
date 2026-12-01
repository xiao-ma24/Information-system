<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ArrowRight,
  CircleCheck,
  CloseBold,
  Document,
  OfficeBuilding,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import {
  BIZ_TYPE,
  CATEGORY_META,
  HOBBY_TAG_META,
} from '../constants'
import { formatDate, formatDateTime, initials } from '../utils/format'

const loading = ref(true)
const audits = ref([])
const activeTab = ref('pending')
const detailOpen = ref(false)
const reviewOpen = ref(false)
const selectedAudit = ref(null)
const reviewResult = ref(1)
const reviewOpinion = ref('')
const submitting = ref(false)

const pendingCount = computed(
  () => audits.value.filter((item) => item.audit_result === 0).length,
)
const approvedCount = computed(
  () => audits.value.filter((item) => item.audit_result === 1).length,
)
const rejectedCount = computed(
  () => audits.value.filter((item) => item.audit_result === 2).length,
)
const applicantHobbyLabels = computed(() =>
  (selectedAudit.value?.applicant?.hobby_tags || []).map(
    (code) => HOBBY_TAG_META[code]?.label || code,
  ),
)

const filteredAudits = computed(() => {
  if (activeTab.value === 'pending') {
    return audits.value.filter((item) => item.audit_result === 0)
  }
  if (activeTab.value === 'history') {
    return audits.value.filter((item) => item.audit_result !== 0)
  }
  return audits.value
})

async function loadAudits() {
  loading.value = true
  try {
    audits.value = await api.audits.list({ biz_types: '1,2,6' })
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
  reviewOpinion.value = result === 1 ? '申请材料完整，符合社团管理要求，同意通过。' : ''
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
    ElMessage.success(reviewResult.value === 1 ? '审核已通过' : '申请已驳回')
    reviewOpen.value = false
    detailOpen.value = false
    await loadAudits()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

function requestedChangeLabel(field) {
  return {
    club_name: '社团名称',
    category: '社团类别',
    intro: '社团简介',
    founded_date: '成立日期',
  }[field]
}

onMounted(loadAudits)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="CLUB REVIEW"
      title="社团审核"
      description="集中处理社团注册、注销和资料变更申请。审核结果会即时更新社团档案，并向申请人和负责人同步。"
    >
      <template #actions>
        <el-button type="primary" @click="activeTab = 'pending'">
          待审 {{ pendingCount }} 项
        </el-button>
      </template>
    </PageHeader>

    <section class="audit-stat-grid">
      <article>
        <span class="strip-icon orange"><el-icon><Document /></el-icon></span>
        <div><small>待审核</small><strong>{{ pendingCount }}</strong></div>
        <p>优先处理</p>
      </article>
      <article>
        <span class="strip-icon green"><el-icon><CircleCheck /></el-icon></span>
        <div><small>已通过</small><strong>{{ approvedCount }}</strong></div>
        <p>本学年累计</p>
      </article>
      <article>
        <span class="strip-icon pink"><el-icon><CloseBold /></el-icon></span>
        <div><small>已驳回</small><strong>{{ rejectedCount }}</strong></div>
        <p>可重新申请</p>
      </article>
      <article class="audit-stat-note">
        <span>平均处理时长</span>
        <strong>1.6 <small>天</small></strong>
        <p>较上月缩短 0.4 天</p>
      </article>
    </section>

    <section class="surface-card audit-card">
      <div class="audit-tabs">
        <button :class="{ active: activeTab === 'pending' }" @click="activeTab = 'pending'">
          待我审核
          <span>{{ pendingCount }}</span>
        </button>
        <button :class="{ active: activeTab === 'history' }" @click="activeTab = 'history'">
          已处理
        </button>
        <button :class="{ active: activeTab === 'all' }" @click="activeTab = 'all'">
          全部记录
        </button>
      </div>

      <div v-loading="loading" class="audit-list">
        <article
          v-for="audit in filteredAudits"
          :key="audit.audit_id"
          class="audit-item"
        >
          <div
            class="audit-type-icon"
            :class="{
              registration: audit.biz_type === 1,
              cancellation: audit.biz_type === 2,
              change: audit.biz_type === 6,
            }"
          >
            {{ audit.biz_type === 1 ? '申' : audit.biz_type === 2 ? '注' : '改' }}
          </div>
          <div class="audit-main">
            <div class="audit-title-row">
              <span class="biz-label">{{ BIZ_TYPE[audit.biz_type] }}</span>
              <h3>{{ audit.title }}</h3>
              <StatusTag :value="audit.audit_result" kind="audit" />
            </div>
            <p>
              {{ audit.subtitle }} · {{ audit.submitter_name }} ·
              {{ audit.submitter_college }}
            </p>
            <div class="audit-meta">
              <span>提交于 {{ formatDateTime(audit.submit_time) }}</span>
              <span v-if="audit.audit_opinion">
                申请说明：{{ audit.audit_opinion }}
              </span>
            </div>
          </div>
          <div class="audit-actions">
            <button class="text-button" @click="openDetail(audit)">
              查看详情 <el-icon><ArrowRight /></el-icon>
            </button>
            <template v-if="audit.audit_result === 0">
              <el-button size="small" plain @click="openReview(audit, 2)">
                驳回
              </el-button>
              <el-button size="small" type="primary" @click="openReview(audit, 1)">
                通过
              </el-button>
            </template>
            <span v-else class="reviewed-time">
              {{ formatDate(audit.audit_time, 'MM月DD日 HH:mm') }}
            </span>
          </div>
        </article>
      </div>

      <EmptyState
        v-if="!loading && !filteredAudits.length"
        title="当前没有对应审核"
        description="新的申请提交后会自动进入审核队列。"
      />
    </section>

    <el-drawer v-model="detailOpen" :with-header="false" size="540px">
      <div v-if="selectedAudit" class="audit-detail">
        <div class="audit-detail-head">
          <button class="drawer-close" @click="detailOpen = false">×</button>
          <span>{{ BIZ_TYPE[selectedAudit.biz_type] }}</span>
          <h2>{{ selectedAudit.title }}</h2>
          <StatusTag :value="selectedAudit.audit_result" kind="audit" />
        </div>
        <div class="audit-detail-body">
          <p class="detail-section-label">申请信息</p>
          <div class="detail-stat-grid">
            <div>
              <span>提交人</span>
              <strong>{{ selectedAudit.submitter_name }}</strong>
            </div>
            <div>
              <span>所属单位</span>
              <strong>{{ selectedAudit.submitter_college }}</strong>
            </div>
            <div>
              <span>业务类别</span>
              <strong>{{ BIZ_TYPE[selectedAudit.biz_type] }}</strong>
            </div>
            <div>
              <span>提交时间</span>
              <strong>{{ formatDateTime(selectedAudit.submit_time) }}</strong>
            </div>
          </div>

          <template v-if="selectedAudit.applicant">
            <p class="detail-section-label">申请人信息</p>
            <div class="audit-applicant-card">
              <span class="applicant-avatar">
                {{ initials(selectedAudit.applicant.student_name) }}
              </span>
              <div class="audit-applicant-copy">
                <strong>{{ selectedAudit.applicant.student_name }}</strong>
                <span>
                  {{ selectedAudit.applicant.student_id }}
                  · {{ selectedAudit.applicant.college_name }}
                  · {{ selectedAudit.applicant.phone }}
                </span>
              </div>
              <div class="applicant-hobby-tags">
                <span
                  v-for="label in applicantHobbyLabels"
                  :key="label"
                >
                  {{ label }}
                </span>
                <span v-if="!applicantHobbyLabels.length">未设置兴趣标签</span>
              </div>
            </div>
          </template>

          <template v-if="selectedAudit.detail">
            <p class="detail-section-label">社团档案</p>
            <div class="audit-club-profile">
              <span
                class="club-emblem"
                :style="{
                  color: CATEGORY_META[selectedAudit.detail.category]?.color,
                  background: CATEGORY_META[selectedAudit.detail.category]?.soft,
                }"
              >
                {{ CATEGORY_META[selectedAudit.detail.category]?.icon || '社' }}
              </span>
              <div>
                <h3>{{ selectedAudit.detail.club_name }}</h3>
                <p>{{ selectedAudit.detail.category }} · 负责人 {{ selectedAudit.detail.leader_name }}</p>
                <span>{{ selectedAudit.detail.intro }}</span>
              </div>
            </div>
          </template>

          <template
            v-if="
              selectedAudit.biz_type === 6 &&
              selectedAudit.detail?.pending_change?.requested
            "
          >
            <p class="detail-section-label">待审核变更</p>
            <div class="change-list">
              <div
                v-for="(value, field) in selectedAudit.detail.pending_change.requested"
                :key="field"
                class="change-row"
              >
                <span>{{ requestedChangeLabel(field) }}</span>
                <div>
                  <small>{{ selectedAudit.detail[field] }}</small>
                  <strong>{{ value }}</strong>
                </div>
              </div>
            </div>
          </template>

          <template v-if="selectedAudit.audit_opinion">
            <p class="detail-section-label">
              {{ selectedAudit.audit_result === 0 ? '申请说明' : '审核意见' }}
            </p>
            <div class="opinion-box">{{ selectedAudit.audit_opinion }}</div>
          </template>

          <div v-if="selectedAudit.audit_result === 0" class="drawer-review-actions">
            <el-button plain @click="openReview(selectedAudit, 2)">驳回申请</el-button>
            <el-button type="primary" @click="openReview(selectedAudit, 1)">
              审核通过
            </el-button>
          </div>
        </div>
      </div>
    </el-drawer>

    <el-dialog
      v-model="reviewOpen"
      :title="reviewResult === 1 ? '确认通过审核' : '驳回申请'"
      width="500px"
      align-center
    >
      <p class="dialog-intro">
        {{ reviewResult === 1 ? '审核通过后将立即更新对应业务状态。' : '请填写明确的驳回原因，申请人可据此补充材料。' }}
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
            placeholder="填写审核依据或需要补充的内容"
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
