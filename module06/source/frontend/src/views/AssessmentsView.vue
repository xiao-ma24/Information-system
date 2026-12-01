<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight,
  DataAnalysis,
  Medal,
  Timer,
  UserFilled,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import { percentage } from '../utils/format'

const loading = ref(true)
const assessments = ref([])
const selected = ref(null)
const editOpen = ref(false)
const submitting = ref(false)
const reviewForm = ref({
  admin_score: 4,
  audit_opinion: '',
})

const pendingCount = computed(
  () => assessments.value.filter((item) => item.assess_status === 0).length,
)
const excellentCount = computed(
  () =>
    assessments.value.filter((item) => item.assess_grade === '优秀').length,
)
const averageScore = computed(() => {
  const scores = assessments.value
    .filter(
      (item) =>
        item.final_score !== null
        && item.final_score !== undefined
        && item.final_score !== ''
        && Number.isFinite(Number(item.final_score)),
    )
    .map((item) => Number(item.final_score))
  if (!scores.length) return 0
  return (scores.reduce((sum, value) => sum + value, 0) / scores.length).toFixed(1)
})
const averageAttendance = computed(() => {
  if (!assessments.value.length) return 0
  return (
    assessments.value.reduce(
      (sum, item) => sum + Number(item.attend_rate || 0),
      0,
    ) / assessments.value.length
  ).toFixed(1)
})

function gradeForScore(score) {
  if (score >= 90) return '优秀'
  if (score >= 80) return '合格'
  if (score >= 60) return '基本合格'
  return '不合格'
}

const previewScore = computed(() => {
  if (!selected.value) return 0
  if (selected.value.formula_version === 'LEGACY') {
    return Number(selected.value.final_score || 0)
  }
  if (selected.value.assess_status === 1 && selected.value.calculated_score != null) {
    return Number(selected.value.calculated_score)
  }
  const components = selected.value.component_scores || {}
  const weights = selected.value.formula_weights || {}
  const adminScore = Number(reviewForm.value.admin_score || 0)
  const values = {
    ...components,
    admin_review: adminScore > 0 ? (adminScore / 5) * 100 : 0,
  }
  const total = Object.entries(weights).reduce(
    (sum, [key, weight]) => sum + Number(values[key] || 0) * Number(weight) / 100,
    0,
  )
  return Math.round(total * 10) / 10
})

const previewGrade = computed(() => gradeForScore(previewScore.value))

const componentRows = computed(() => {
  if (!selected.value || selected.value.formula_version === 'LEGACY') return []
  const components = selected.value.component_scores || {}
  const weights = selected.value.formula_weights || {}
  const labels = {
    activity_quantity: '活动数量',
    member_scale: '成员规模',
    attendance: '平均签到率',
    activity_reputation: '活动口碑',
    member_participation: '成员参与覆盖',
    admin_review: '团委评价',
  }
  return Object.entries(labels).map(([key, label]) => {
    const normalized =
      key === 'admin_review'
        ? (Number(reviewForm.value.admin_score || 0) / 5) * 100
        : Number(components[key] || 0)
    const weight = Number(weights[key] || 0)
    return {
      key,
      label,
      normalized: normalized.toFixed(1),
      weight,
      contribution: (normalized * weight / 100).toFixed(1),
    }
  })
})

async function loadAssessments() {
  loading.value = true
  try {
    assessments.value = await api.assessments.list()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function openReview(assessment) {
  selected.value = assessment
  reviewForm.value = {
    admin_score: assessment.admin_score ?? 4,
    audit_opinion:
      assessment.assess_status === 1
        ? '根据社团现有活动、成员和签到记录，审定该学期考核结果。'
        : '',
  }
  editOpen.value = true
}

async function submitReview() {
  const score = Number(reviewForm.value.admin_score)
  if (!Number.isFinite(score) || score < 1 || score > 5) {
    ElMessage.warning('团委评分需在 1–5 分之间')
    return
  }
  submitting.value = true
  try {
    const result = await api.assessments.review(
      selected.value.assess_id,
      reviewForm.value,
    )
    if (result.forced_cancelled) {
      await ElMessageBox.alert(
        '该社团连续两个学期考核低于60分，已自动执行强制注销，社团及相关成员关系已同步更新。',
        '连续考核不合格',
        {
          confirmButtonText: '知道了',
          type: 'warning',
        },
      )
    } else {
      ElMessage.success('社团学期考核结果已审定')
    }
    editOpen.value = false
    await loadAssessments()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

onMounted(loadAssessments)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="SEMESTER ASSESSMENT"
      title="社团考核"
      description="按学期综合活动数量、成员规模、签到率、活动口碑、成员参与覆盖和团委五分制评价计算社团等级。"
    >
      <template #actions>
        <el-button type="primary" @click="loadAssessments">刷新考核数据</el-button>
      </template>
    </PageHeader>

    <section class="assessment-hero">
      <div class="assessment-title">
        <span>SEMESTER ASSESSMENT</span>
        <h2>学期社团考核概览</h2>
        <p>每条记录对应一个社团的一个学期，详细指标以已保存的考核记录为准。</p>
      </div>
      <div class="assessment-stats">
        <div>
          <span class="strip-icon orange"><el-icon><Timer /></el-icon></span>
          <p><strong>{{ pendingCount }}</strong><small>待审定</small></p>
        </div>
        <div>
          <span class="strip-icon green"><el-icon><Medal /></el-icon></span>
          <p><strong>{{ excellentCount }}</strong><small>优秀社团</small></p>
        </div>
        <div>
          <span class="strip-icon blue"><el-icon><DataAnalysis /></el-icon></span>
          <p><strong>{{ averageScore }}</strong><small>平均审定分</small></p>
        </div>
        <div>
          <span class="strip-icon pink"><el-icon><UserFilled /></el-icon></span>
          <p><strong>{{ averageAttendance }}%</strong><small>平均签到率</small></p>
        </div>
      </div>
    </section>

    <section class="surface-card assessment-table-card">
      <div class="card-heading">
        <div>
          <span>ASSESSMENTS</span>
          <h3>学期考核记录</h3>
        </div>
        <span class="count-badge">{{ assessments.length }} 条记录</span>
      </div>
      <el-table v-if="assessments.length" :data="assessments" style="width: 100%">
        <el-table-column label="社团" min-width="210">
          <template #default="{ row }">
            <div class="assessment-club">
              <span>{{ row.club.club_name.slice(0, 1) }}</span>
              <div>
                <strong>{{ row.club.club_name }}</strong>
                <small>{{ row.club.category }} · {{ row.academic_year }}</small>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="activity_num" label="活动次数" width="100" align="center">
        </el-table-column>
        <el-table-column label="成员 / 参与" width="110" align="center">
          <template #default="{ row }">
            {{ row.member_num }} / {{ row.participating_member_count }}
          </template>
        </el-table-column>
        <el-table-column label="平均签到率" width="120" align="center">
          <template #default="{ row }">
            <div class="inline-progress">
              <span>{{ percentage(row.attend_rate) }}</span>
              <i><b :style="{ width: `${row.attend_rate}%` }" /></i>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="活动口碑" width="110" align="center">
          <template #default="{ row }">
            {{
              Number(row.rating_count) > 0
                ? `${row.activity_rating}/5`
                : '暂无评分'
            }}
          </template>
        </el-table-column>
        <el-table-column label="团委评分" width="105" align="center">
          <template #default="{ row }">
            {{
              row.formula_version === 'LEGACY'
                ? '历史记录'
                : row.admin_score
                  ? `${row.admin_score}/5`
                  : '待评分'
            }}
          </template>
        </el-table-column>
        <el-table-column label="综合得分" width="105" align="center">
          <template #default="{ row }">
            <strong>{{ row.final_score ?? '—' }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="等级" width="110" align="center">
          <template #default="{ row }">
            <span v-if="row.assess_grade" class="grade-pill" :class="row.assess_grade">
              {{ row.assess_grade }}
            </span>
            <span v-else class="muted-cell">待评定</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="105">
          <template #default="{ row }">
            <StatusTag :value="row.assess_status" kind="assessment" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <button class="text-button" @click="openReview(row)">
              {{ row.assess_status === 0 ? '审定' : '查看' }}
              <el-icon><ArrowRight /></el-icon>
            </button>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState
        v-else-if="!loading"
        title="暂无考核数据"
        description="学期考核记录形成后会显示在这里。"
      />
    </section>

    <el-drawer v-model="editOpen" :with-header="false" size="540px">
      <div v-if="selected" class="assessment-detail">
        <div class="assessment-detail-head">
          <button class="drawer-close" @click="editOpen = false">×</button>
          <span>{{ selected.academic_year }}</span>
          <h2>{{ selected.club.club_name }}</h2>
          <StatusTag :value="selected.assess_status" kind="assessment" />
        </div>
        <div class="assessment-detail-body">
          <div class="assessment-record-source">
            <strong>考核记录 #{{ selected.assess_id }}</strong>
            <span>
              {{ selected.reviewer_name ? `审定人：${selected.reviewer_name}` : '尚未完成团委审定' }}
            </span>
            <p>参考指标在审定后固化保存，后续活动变化不会改动已审定学期的历史成绩。</p>
          </div>
          <div class="assessment-metric-grid">
            <div>
              <small>活动次数</small>
              <strong>{{ selected.activity_num }}</strong>
            </div>
            <div>
              <small>成员规模</small>
              <strong>{{ selected.member_num }}</strong>
            </div>
            <div>
              <small>参与过成员</small>
              <strong>{{ selected.participating_member_count }}</strong>
            </div>
            <div>
              <small>平均签到率</small>
              <strong>{{ percentage(selected.attend_rate) }}</strong>
            </div>
            <div>
              <small>成员参与覆盖</small>
              <strong>{{ percentage(selected.participation_rate) }}</strong>
            </div>
            <div>
              <small>活动口碑</small>
              <strong>
                {{
                  Number(selected.rating_count) > 0
                    ? `${selected.activity_rating}/5`
                    : '暂无评分'
                }}
              </strong>
            </div>
            <div>
              <small>团委评分</small>
              <strong>{{ selected.admin_score ? `${selected.admin_score}/5` : '待评分' }}</strong>
            </div>
          </div>
          <section class="assessment-formula-card">
            <div class="assessment-formula-head">
              <div>
                <span>ASSESSMENT FORMULA</span>
                <h3>综合评分构成</h3>
              </div>
              <strong>{{ previewScore }} 分</strong>
            </div>
            <div v-if="componentRows.length" class="assessment-formula-list">
              <div v-for="item in componentRows" :key="item.key">
                <span>{{ item.label }}</span>
                <i>
                  <b :style="{ width: `${item.normalized}%` }" />
                </i>
                <small>{{ item.normalized }} × {{ item.weight }}%</small>
                <strong>+{{ item.contribution }}</strong>
              </div>
            </div>
            <p v-if="componentRows.length" class="assessment-formula-note">
              活动数量以每学期 2 场为满分基准，成员规模以 20 人为满分基准；
              无学生评分时活动口碑按 70 分中性值计入。
            </p>
            <p v-else class="assessment-formula-note">
              该记录产生于公式版本上线前，保留原审定得分 {{ selected.final_score }} 分。
            </p>
          </section>
          <el-form label-position="top" class="assessment-review-form">
            <div class="form-row">
              <el-form-item label="团委五分制评分">
                <el-input-number
                  v-model="reviewForm.admin_score"
                  :min="1"
                  :max="5"
                  :precision="1"
                  :step="0.5"
                  style="width: 100%"
                  :disabled="selected.assess_status === 1"
                />
              </el-form-item>
              <el-form-item label="公式计算 / 等级">
                <el-input :model-value="`${previewScore} 分 · ${previewGrade}`" disabled />
              </el-form-item>
            </div>
            <el-form-item label="审定意见">
              <el-input
                v-model="reviewForm.audit_opinion"
                type="textarea"
                :rows="4"
                maxlength="255"
                show-word-limit
                :disabled="selected.assess_status === 1"
              />
            </el-form-item>
            <div v-if="selected.review_opinion" class="assessment-existing-opinion">
              <span>当前记录审定意见</span>
              <p>{{ selected.review_opinion }}</p>
            </div>
          </el-form>
          <div
            v-if="selected.assess_status === 0"
            class="drawer-review-actions"
          >
            <el-button @click="editOpen = false">稍后处理</el-button>
            <el-button type="primary" :loading="submitting" @click="submitReview">
              确认审定
            </el-button>
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>
