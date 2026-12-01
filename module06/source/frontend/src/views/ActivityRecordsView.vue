<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowRight,
  Calendar,
  Clock,
  CollectionTag,
  Search,
  Star,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import {
  ACTIVITY_TYPE_LABEL,
  REGISTRATION_STATUS,
} from '../constants'
import { formatDateTime, formatTimeRange } from '../utils/format'

const router = useRouter()
const route = useRoute()
const loading = ref(true)
const records = ref([])
const hours = ref({ summary: {}, records: [] })
const detailOpen = ref(false)
const selectedRecord = ref(null)
const hourLoading = ref(false)
const hourRecords = ref([])
const hourDialogOpen = ref(false)
const selectedHour = ref(null)
const reviewHours = ref(0)
const reviewRemark = ref('')
const reviewing = ref(false)
const ratingScore = ref(0)
const ratingSaving = ref(false)
const ratingDistribution = ref([])
const filters = ref({
  type: '',
  kind: '',
  keyword: '',
})

const filteredRecords = computed(() =>
  records.value.filter((record) => {
    const activity = record.activity
    if (filters.value.type && activity.activity_type !== filters.value.type) {
      return false
    }
    if (filters.value.kind && record.record_kind !== filters.value.kind) {
      return false
    }
    if (
      filters.value.keyword &&
      !`${activity.title}${activity.location}`
        .toLowerCase()
        .includes(filters.value.keyword.toLowerCase())
    ) {
      return false
    }
    return true
  }),
)

const participationCount = computed(
  () =>
    records.value.filter(
      (record) =>
        record.record_kind === 'registration' &&
        record.reg_status !== 2,
    ).length,
)

const organizedCount = computed(
  () => records.value.filter((record) => record.record_kind === 'organized').length,
)

const managedHourStats = computed(() => ({
  pending: hourRecords.value.filter((item) => item.hour_status === 0).length,
  approved: hourRecords.value.filter((item) => item.hour_status === 1).length,
  total: hourRecords.value
    .filter((item) => item.hour_status === 1)
    .reduce((sum, item) => sum + Number(item.hours || 0), 0),
}))

function recordStatus(record) {
  if (record.record_kind === 'organized') return '负责人'
  return REGISTRATION_STATUS[record.reg_status]?.label || '已报名'
}

function canManageHours(record) {
  return (
    record?.record_kind === 'organized'
    && record.activity_type === 'volunteer'
    && Number(record.activity?.status) === 3
  )
}

function canRateRecord(record) {
  return (
    record?.can_rate
    && record.record_kind === 'registration'
    && record.activity_type === 'sports'
    && Number(record.activity?.status) === 3
  )
}

function hasRatingDetails(record) {
  return (
    record?.activity_type === 'sports'
    && Number(record.activity?.status) === 3
  )
}

async function loadRecordRating(record) {
  if (!hasRatingDetails(record)) {
    ratingDistribution.value = []
    return
  }
  try {
    const result = await api.activities.activityRating(
      record.activity.activity_id,
    )
    record.can_rate = result.can_rate
    record.my_rating = result.my_rating
    record.rating_average = result.average_score
    record.rating_count = result.rating_count
    ratingDistribution.value = Array.isArray(result.distribution)
      ? result.distribution
      : []
    ratingScore.value = Number(result.my_rating?.score || 0)
  } catch (error) {
    ElMessage.error(error.message)
  }
}

async function loadRecordHours(record) {
  if (!canManageHours(record)) {
    hourRecords.value = []
    return
  }
  hourLoading.value = true
  try {
    hourRecords.value = await api.activities.activityHours(
      record.activity.activity_id,
    )
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    hourLoading.value = false
  }
}

async function openDetail(record) {
  selectedRecord.value = record
  detailOpen.value = true
  ratingScore.value = Number(record.my_rating?.score || 0)
  await Promise.all([
    loadRecordHours(record),
    loadRecordRating(record),
  ])
}

function openHourReview(hour) {
  selectedHour.value = hour
  reviewHours.value = Number(hour.hours || 0)
  reviewRemark.value = hour.remark || ''
  hourDialogOpen.value = true
}

async function submitHourReview(hourStatus) {
  if (!selectedRecord.value || !selectedHour.value) return
  if (!Number.isFinite(Number(reviewHours.value)) || Number(reviewHours.value) < 0) {
    ElMessage.warning('认定工时必须是大于等于 0 的数字')
    return
  }
  reviewing.value = true
  try {
    await api.activities.reviewHour(
      selectedRecord.value.activity.activity_id,
      selectedHour.value.hour_id,
      {
        hours: Number(reviewHours.value),
        hour_status: hourStatus,
        remark: reviewRemark.value,
      },
    )
    ElMessage.success(hourStatus === 1 ? '志愿工时已核定' : '已标记为不予认定')
    hourDialogOpen.value = false
    await loadRecordHours(selectedRecord.value)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    reviewing.value = false
  }
}

async function submitRating() {
  if (!selectedRecord.value || ratingScore.value < 1) {
    ElMessage.warning('请选择 1 至 5 分')
    return
  }
  ratingSaving.value = true
  try {
    const result = await api.activities.rateActivity(
      selectedRecord.value.activity.activity_id,
      ratingScore.value,
    )
    selectedRecord.value.can_rate = result.can_rate
    selectedRecord.value.my_rating = result.my_rating
    selectedRecord.value.rating_average = result.average_score
    selectedRecord.value.rating_count = result.rating_count
    ratingDistribution.value = Array.isArray(result.distribution)
      ? result.distribution
      : ratingDistribution.value
    ratingScore.value = Number(result.my_rating?.score || ratingScore.value)
    ElMessage.success('评分已保存，社团档案中的活动评分已更新')
    if (route.query.rate) {
      router.replace({ path: route.path, query: {} })
    }
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    ratingSaving.value = false
  }
}

async function loadRecords() {
  loading.value = true
  try {
    const [recordRows, hourData] = await Promise.all([
      api.activities.myRecords(),
      api.volunteerHours.mine(),
    ])
    records.value = recordRows
    hours.value = hourData
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await loadRecords()
  const targetId = Number(route.query.rate)
  if (!targetId) return
  const target = records.value.find(
    (record) =>
      record.record_kind === 'registration'
      && record.activity_type === 'sports'
      && Number(record.activity_id) === targetId,
  )
  if (target) await openDetail(target)
})
</script>

<template>
  <div>
    <PageHeader
      eyebrow="ACTIVITY TIMELINE"
      title="活动记录"
      description="只展示你负责的已通过活动，以及你报名且未取消的活动；可按活动类型与身份筛选。"
    >
      <template #actions>
        <el-button type="primary" @click="router.push('/activities/plaza')">
          找活动
        </el-button>
      </template>
    </PageHeader>

    <section class="record-stat-strip">
      <div>
        <span class="strip-icon green"><el-icon><CollectionTag /></el-icon></span>
        <p><strong>{{ records.length }}</strong><small>全部活动记录</small></p>
      </div>
      <div>
        <span class="strip-icon orange"><el-icon><Calendar /></el-icon></span>
        <p><strong>{{ participationCount }}</strong><small>我参与的</small></p>
      </div>
      <div>
        <span class="strip-icon blue"><el-icon><CollectionTag /></el-icon></span>
        <p><strong>{{ organizedCount }}</strong><small>我负责的</small></p>
      </div>
      <div>
        <span class="strip-icon pink"><el-icon><Clock /></el-icon></span>
        <p><strong>{{ hours.summary.total_hours || 0 }}h</strong><small>累计志愿工时</small></p>
      </div>
    </section>

    <section class="record-toolbar filter-bar">
      <el-input
        v-model="filters.keyword"
        class="filter-search"
        :prefix-icon="Search"
        placeholder="搜索活动名称或地点"
        clearable
      />
      <el-select v-model="filters.type" clearable placeholder="全部类型">
        <el-option label="文体活动" value="sports" />
        <el-option label="志愿活动" value="volunteer" />
      </el-select>
      <el-select v-model="filters.kind" clearable placeholder="全部身份">
        <el-option label="我参与的" value="registration" />
        <el-option label="我负责的" value="organized" />
      </el-select>
    </section>

    <section v-loading="loading" class="record-grid">
      <article
        v-for="record in filteredRecords"
        :key="`${record.record_kind}-${record.activity_type}-${record.activity_id}`"
        class="record-card"
      >
        <div class="record-card-head">
          <span
            class="record-type"
            :class="record.activity_type"
          >
            {{ ACTIVITY_TYPE_LABEL[record.activity_type] }}
          </span>
          <StatusTag :value="record.activity.status" kind="activity" />
        </div>
        <div class="record-card-body">
          <h3>{{ record.activity.title }}</h3>
          <p>{{ record.activity.content }}</p>
          <div class="record-info-row">
            <span><el-icon><Calendar /></el-icon>{{ formatTimeRange(record.activity.start_time, record.activity.end_time) }}</span>
            <span><el-icon><CollectionTag /></el-icon>{{ record.activity.location }}</span>
          </div>
        </div>
        <div class="record-card-foot">
          <span class="role-pill">{{ recordStatus(record) }}</span>
          <span>
            {{ record.record_kind === 'organized' ? '负责人' : `报名于 ${formatDateTime(record.reg_time)}` }}
          </span>
          <span
            v-if="canRateRecord(record)"
            class="record-rating-state"
            :class="{ rated: record.my_rating }"
          >
            <el-icon><Star /></el-icon>
            {{ record.my_rating ? '已评分' : '待评分' }}
          </span>
          <button class="text-button" @click="openDetail(record)">
            查看详情 <el-icon><ArrowRight /></el-icon>
          </button>
        </div>
      </article>
    </section>

    <EmptyState
      v-if="!loading && !filteredRecords.length"
      title="暂无参与或负责的活动"
      description="报名活动或负责的活动审核通过后，记录会出现在这里。"
    >
      <el-button type="primary" @click="router.push('/activities/plaza')">浏览活动</el-button>
    </EmptyState>

    <el-drawer
      v-model="detailOpen"
      :with-header="false"
      size="500px"
      class="record-detail-drawer"
    >
      <div v-if="selectedRecord" class="activity-detail">
        <div class="activity-detail-banner" :class="selectedRecord.activity_type">
          <button class="drawer-close" @click="detailOpen = false">×</button>
          <span>{{ ACTIVITY_TYPE_LABEL[selectedRecord.activity_type] }}</span>
          <h2>{{ selectedRecord.activity.title }}</h2>
          <StatusTag :value="selectedRecord.activity.status" kind="activity" />
        </div>
        <div class="activity-detail-body">
          <p class="detail-section-label">活动内容</p>
          <p>{{ selectedRecord.activity.content }}</p>
          <div class="detail-stat-grid">
            <div>
              <span>活动时间</span>
              <strong>{{ formatTimeRange(selectedRecord.activity.start_time, selectedRecord.activity.end_time) }}</strong>
            </div>
            <div>
              <span>活动地点</span>
              <strong>{{ selectedRecord.activity.location }}</strong>
            </div>
            <div>
              <span>负责人</span>
              <strong>{{ selectedRecord.activity.organizer_name }}</strong>
            </div>
            <div>
              <span>报名情况</span>
              <strong>{{ selectedRecord.activity.registered_count }}/{{ selectedRecord.activity.capacity }}</strong>
            </div>
          </div>
          <section
            v-if="hasRatingDetails(selectedRecord)"
            class="record-rating-section"
          >
            <div class="record-rating-heading">
              <span class="record-rating-icon"><el-icon><Star /></el-icon></span>
              <div>
                <h3>评分详情</h3>
                <p>
                  {{
                    canRateRecord(selectedRecord)
                      ? '你的评分会汇总到所属社团的活动口碑中。'
                      : '评分仅由完成签到的参与者提交，这里展示活动汇总。'
                  }}
                </p>
              </div>
              <strong>
                {{
                  Number(selectedRecord.rating_count) > 0
                    ? `${selectedRecord.rating_average} 分 · ${selectedRecord.rating_count} 人`
                    : '暂无评分'
                }}
              </strong>
            </div>
            <div class="rating-distribution">
              <div
                v-for="item in ratingDistribution"
                :key="item.score"
                class="rating-distribution-row"
              >
                <span>{{ item.score }} 星</span>
                <i>
                  <b
                    :style="{
                      width: `${Number(selectedRecord.rating_count) > 0
                        ? (item.count / selectedRecord.rating_count) * 100
                        : 0}%`,
                    }"
                  />
                </i>
                <strong>{{ item.count }} 人</strong>
              </div>
            </div>
            <div
              v-if="canRateRecord(selectedRecord)"
              class="record-rating-control"
            >
              <el-rate
                v-model="ratingScore"
                :max="5"
                show-score
                score-template="{value} 分"
              />
              <el-button
                type="primary"
                :loading="ratingSaving"
                :disabled="ratingScore < 1"
                @click="submitRating"
              >
                {{ selectedRecord.my_rating ? '更新评分' : '提交评分' }}
              </el-button>
            </div>
          </section>
          <template v-if="selectedRecord.activity.summary">
            <p class="detail-section-label">活动总结</p>
            <p class="summary-text">{{ selectedRecord.activity.summary }}</p>
          </template>
          <section
            v-if="canManageHours(selectedRecord)"
            v-loading="hourLoading"
            class="record-hours-section"
          >
            <div class="record-hours-heading">
              <div>
                <span>VOLUNTEER HOUR REVIEW</span>
                <h3>志愿工时核定</h3>
                <p>活动已结束，请核对实际服务时长并逐人处理。</p>
              </div>
              <strong>
                {{ managedHourStats.pending }} 待处理 ·
                {{ managedHourStats.total.toFixed(1) }} h 已核定
              </strong>
            </div>
            <el-table :data="hourRecords" style="width: 100%">
              <el-table-column label="志愿者" min-width="160">
                <template #default="{ row }">
                  <div class="table-person">
                    <span class="member-avatar small">{{ initials(row.student_name) }}</span>
                    <div>
                      <strong>{{ row.student_name }}</strong>
                      <small>{{ row.college_name }}</small>
                    </div>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="工时" width="85">
                <template #default="{ row }">
                  <strong class="hour-number">{{ row.hours }} h</strong>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="105">
                <template #default="{ row }">
                  <StatusTag :value="row.hour_status" kind="hour" />
                </template>
              </el-table-column>
              <el-table-column label="操作" width="95" align="right">
                <template #default="{ row }">
                  <el-button
                    v-if="row.hour_status === 0"
                    type="primary"
                    size="small"
                    plain
                    @click="openHourReview(row)"
                  >
                    核定
                  </el-button>
                  <span v-else class="muted-cell">已处理</span>
                </template>
              </el-table-column>
            </el-table>
            <EmptyState
              v-if="!hourLoading && !hourRecords.length"
              title="没有待核定工时"
              description="只有已签到且已结束的志愿活动会生成工时记录。"
            />
          </section>
        </div>
      </div>
    </el-drawer>

    <el-dialog
      v-model="hourDialogOpen"
      title="核定志愿工时"
      width="500px"
      align-center
    >
      <template v-if="selectedHour">
        <div class="hour-review-person">
          <span class="member-avatar small">{{ initials(selectedHour.student_name) }}</span>
          <div>
            <strong>{{ selectedHour.student_name }}</strong>
            <small>{{ selectedHour.college_name }} · {{ selectedHour.student_id }}</small>
          </div>
        </div>
        <el-form label-position="top">
          <el-form-item label="实际认定工时">
            <el-input-number
              v-model="reviewHours"
              :min="0"
              :max="24"
              :step="0.5"
              :precision="1"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="核定说明">
            <el-input
              v-model="reviewRemark"
              type="textarea"
              :rows="3"
              maxlength="255"
              show-word-limit
              placeholder="填写实际服务情况或不予认定原因"
            />
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button @click="hourDialogOpen = false">取消</el-button>
        <el-button
          type="danger"
          plain
          :loading="reviewing"
          @click="submitHourReview(2)"
        >
          不予认定
        </el-button>
        <el-button
          type="primary"
          :loading="reviewing"
          @click="submitHourReview(1)"
        >
          核定通过
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
