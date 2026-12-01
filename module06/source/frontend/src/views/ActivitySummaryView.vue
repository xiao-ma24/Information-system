<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Calendar,
  Check,
  CircleCheck,
  Clock,
  EditPen,
  UserFilled,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import { ACTIVITY_TYPE_LABEL } from '../constants'
import {
  formatDateTime,
  formatTimeRange,
  initials,
  percentage,
} from '../utils/format'

const route = useRoute()
const loading = ref(true)
const detailLoading = ref(false)
const saving = ref(false)
const finishing = ref(false)
const activities = ref([])
const selectedId = ref('')
const registrations = ref([])
const summary = ref('')
const hourLoading = ref(false)
const hourRecords = ref([])
const hourDialogOpen = ref(false)
const selectedHour = ref(null)
const reviewHours = ref(0)
const reviewRemark = ref('')
const reviewing = ref(false)

const selectedActivity = computed(() =>
  activities.value.find((activity) => activityKey(activity) === selectedId.value),
)

const signedCount = computed(
  () => registrations.value.filter((item) => item.reg_status === 1).length,
)

const attendanceRate = computed(() =>
  registrations.value.length
    ? (signedCount.value / registrations.value.length) * 100
    : 0,
)

const hourStats = computed(() => ({
  pending: hourRecords.value.filter((item) => item.hour_status === 0).length,
  approved: hourRecords.value.filter((item) => item.hour_status === 1).length,
  rejected: hourRecords.value.filter((item) => item.hour_status === 2).length,
  total: hourRecords.value
    .filter((item) => item.hour_status === 1)
    .reduce((sum, item) => sum + Number(item.hours || 0), 0),
}))

function activityKey(activity) {
  return `${activity.activity_type}-${activity.activity_id}`
}

async function loadDetail(activity) {
  if (!activity) {
    registrations.value = []
    hourRecords.value = []
    summary.value = ''
    return
  }
  detailLoading.value = true
  try {
    const [rows, hours] = await Promise.all([
      api.activities.registrations(
        activity.activity_type,
        activity.activity_id,
      ),
      activity.activity_type === 'volunteer' && activity.status === 3
        ? api.activities.activityHours(activity.activity_id)
        : Promise.resolve([]),
    ])
    registrations.value = rows
    hourRecords.value = hours
    summary.value = activity.summary || ''
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    detailLoading.value = false
  }
}

async function loadHourRecords(activity = selectedActivity.value) {
  if (!activity || activity.activity_type !== 'volunteer' || activity.status !== 3) {
    hourRecords.value = []
    return
  }
  hourLoading.value = true
  try {
    hourRecords.value = await api.activities.activityHours(activity.activity_id)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    hourLoading.value = false
  }
}

function openHourReview(hour) {
  selectedHour.value = hour
  reviewHours.value = Number(hour.hours || 0)
  reviewRemark.value = hour.remark || ''
  hourDialogOpen.value = true
}

async function submitHourReview(hourStatus) {
  if (!selectedActivity.value || !selectedHour.value) return
  if (!Number.isFinite(Number(reviewHours.value)) || Number(reviewHours.value) < 0) {
    ElMessage.warning('认定工时必须是大于等于 0 的数字')
    return
  }
  reviewing.value = true
  try {
    await api.activities.reviewHour(
      selectedActivity.value.activity_id,
      selectedHour.value.hour_id,
      {
        hours: Number(reviewHours.value),
        hour_status: hourStatus,
        remark: reviewRemark.value,
      },
    )
    ElMessage.success(hourStatus === 1 ? '志愿工时已核定' : '已标记为不予认定')
    hourDialogOpen.value = false
    await loadHourRecords()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    reviewing.value = false
  }
}

async function selectActivity(key) {
  selectedId.value = key
  await loadDetail(selectedActivity.value)
}

async function loadActivities() {
  loading.value = true
  try {
    const [sports, volunteer] = await Promise.all([
      api.activities.list({ activity_type: 'sports' }),
      api.activities.list({ activity_type: 'volunteer' }),
    ])
    activities.value = [...sports, ...volunteer]
      .filter(
        (activity) =>
          activity.is_manager && activity.status === 1,
      )
      .sort((a, b) => new Date(b.start_time) - new Date(a.start_time))

    const desiredKey =
      route.query.type && route.query.id
        ? `${route.query.type}-${route.query.id}`
        : activityKey(activities.value[0] || {})
    selectedId.value = activities.value.some(
      (activity) => activityKey(activity) === desiredKey,
    )
      ? desiredKey
      : activityKey(activities.value[0] || {})
    await loadDetail(selectedActivity.value)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function saveSummary() {
  if (!summary.value.trim()) {
    ElMessage.warning('请填写活动总结')
    return
  }
  saving.value = true
  try {
    await api.activities.saveSummary(
      selectedActivity.value.activity_type,
      selectedActivity.value.activity_id,
      { summary: summary.value },
    )
    ElMessage.success('活动总结已保存')
    await refreshSelected()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function finishActivity() {
  if (!summary.value.trim()) {
    ElMessage.warning('结束活动前请先填写活动总结')
    return
  }
  finishing.value = true
  try {
    await api.activities.finish(
      selectedActivity.value.activity_type,
      selectedActivity.value.activity_id,
      { summary: summary.value },
    )
    ElMessage.success(
      selectedActivity.value.activity_type === 'volunteer'
        ? '活动已结束，签到志愿者的工时记录已生成'
        : '活动已结束',
    )
    await loadActivities()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    finishing.value = false
  }
}

async function refreshSelected() {
  const type = selectedActivity.value.activity_type
  const rows = await api.activities.list({ activity_type: type })
  const updated = rows.find(
    (activity) => activityKey(activity) === selectedId.value,
  )
  if (updated) {
    const index = activities.value.findIndex(
      (activity) => activityKey(activity) === selectedId.value,
    )
    if (index >= 0) activities.value[index] = updated
    summary.value = updated.summary
  }
}

onMounted(loadActivities)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="ACTIVITY WRAP-UP"
      title="活动总结"
      description="根据报名与签到数据填写活动总结。确认结束后，活动状态将关闭，志愿活动会生成待核定工时。"
    />

    <section v-loading="loading" class="summary-layout">
      <aside class="surface-card summary-list-card">
        <div class="card-heading">
          <div>
            <span>MY ACTIVITIES</span>
            <h3>我负责的活动</h3>
          </div>
          <span class="count-badge">{{ activities.length }} 场</span>
        </div>
        <div v-if="activities.length" class="summary-activity-list">
          <button
            v-for="activity in activities"
            :key="activityKey(activity)"
            :class="{ active: selectedId === activityKey(activity) }"
            @click="selectActivity(activityKey(activity))"
          >
            <span class="summary-date">
              <strong>{{ activity.start_time.slice(8, 10) }}</strong>
              <small>{{ activity.start_time.slice(5, 7) }}月</small>
            </span>
            <span class="summary-activity-copy">
              <strong>{{ activity.title }}</strong>
              <small>{{ ACTIVITY_TYPE_LABEL[activity.activity_type] }}</small>
              <em>{{ activity.summary ? '已有总结草稿' : '待填写总结' }}</em>
            </span>
            <StatusTag :value="activity.status" kind="activity" />
          </button>
        </div>
        <EmptyState
          v-else-if="!loading"
          title="暂无负责中的活动"
          description="活动通过审核并发布后，可在这里填写签到与总结。"
        />
      </aside>

      <section v-if="selectedActivity" class="surface-card summary-main">
        <div class="summary-header">
          <div>
            <span>{{ ACTIVITY_TYPE_LABEL[selectedActivity.activity_type] }}</span>
            <h2>{{ selectedActivity.title }}</h2>
            <p>
              {{ formatTimeRange(selectedActivity.start_time, selectedActivity.end_time) }}
              · {{ selectedActivity.location }}
            </p>
          </div>
          <StatusTag :value="selectedActivity.status" kind="activity" />
        </div>

        <div class="summary-stat-row">
          <div>
            <span class="strip-icon blue"><el-icon><UserFilled /></el-icon></span>
            <p><strong>{{ registrations.length }}</strong><small>有效报名</small></p>
          </div>
          <div>
            <span class="strip-icon green"><el-icon><CircleCheck /></el-icon></span>
            <p><strong>{{ signedCount }}</strong><small>实际签到</small></p>
          </div>
          <div>
            <span class="strip-icon orange"><el-icon><Calendar /></el-icon></span>
            <p><strong>{{ percentage(attendanceRate) }}</strong><small>签到率</small></p>
          </div>
          <div>
            <span class="strip-icon pink"><el-icon><Check /></el-icon></span>
            <p><strong>{{ registrations.length - signedCount }}</strong><small>未签到</small></p>
          </div>
        </div>

        <div class="summary-editor">
          <div class="section-title">
            <span class="section-icon"><el-icon><EditPen /></el-icon></span>
            <div>
              <h3>活动结果与复盘</h3>
              <p>建议记录参与人数、签到率、活动成效、问题与改进措施。</p>
            </div>
          </div>
          <el-input
            v-model="summary"
            type="textarea"
            :rows="10"
            maxlength="1000"
            show-word-limit
            placeholder="例如：本次活动共有 18 人报名，16 人完成签到。现场秩序良好，参与者反馈积极。后续可增加签到指引并提前发送活动提醒。"
            :disabled="detailLoading"
          />
          <div class="summary-actions">
            <el-button :loading="saving" @click="saveSummary">保存总结</el-button>
            <el-button
              v-if="selectedActivity.status === 1"
              type="primary"
              :loading="finishing"
              @click="finishActivity"
            >
              提交总结并结束活动
            </el-button>
            <span v-else class="summary-complete">
              <el-icon><Check /></el-icon>
              已于 {{ formatDateTime(selectedActivity.end_time) }} 结束
            </span>
          </div>
        </div>

        <section
          v-if="selectedActivity.activity_type === 'volunteer' && selectedActivity.status === 3"
          v-loading="hourLoading"
          class="summary-hours-section"
        >
          <div class="summary-hours-heading">
            <div>
              <span>VOLUNTEER HOUR REVIEW</span>
              <h3>负责人核定志愿工时</h3>
              <p>核对实际服务时长后逐人核定；只有“已核定”的工时会计入学生累计时长。</p>
            </div>
            <span class="hour-total">
              <el-icon><Clock /></el-icon>
              本次已核定 {{ hourStats.total.toFixed(1) }} h
            </span>
          </div>

          <div class="hour-review-stats">
            <div><strong>{{ hourStats.pending }}</strong><span>待核定</span></div>
            <div><strong>{{ hourStats.approved }}</strong><span>已核定</span></div>
            <div><strong>{{ hourStats.rejected }}</strong><span>不予认定</span></div>
          </div>

          <el-table :data="hourRecords" style="width: 100%">
            <el-table-column label="志愿者" min-width="190">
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
            <el-table-column label="签到时间" min-width="145">
              <template #default="{ row }">
                {{ row.sign_time ? formatDateTime(row.sign_time).slice(5) : '—' }}
              </template>
            </el-table-column>
            <el-table-column label="认定工时" width="110">
              <template #default="{ row }">
                <strong class="hour-number">{{ row.hours }} h</strong>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="120">
              <template #default="{ row }">
                <StatusTag :value="row.hour_status" kind="hour" />
              </template>
            </el-table-column>
            <el-table-column label="核定信息" min-width="150">
              <template #default="{ row }">
                <span class="muted-cell">
                  {{ row.approver_name ? `${row.approver_name} · ${row.remark || '已处理'}` : row.remark || '等待负责人核定' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110" align="right">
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
                <span v-else class="checked-label">
                  <el-icon><Check /></el-icon> 已处理
                </span>
              </template>
            </el-table-column>
          </el-table>

          <EmptyState
            v-if="!hourLoading && !hourRecords.length"
            title="没有待核定工时"
            description="只有已签到且已结束的志愿活动会生成工时记录。"
          />
        </section>

        <div class="summary-tip">
          <strong>数据联动说明</strong>
          <p>
            志愿活动结束后，每位已签到志愿者会自动生成一条待核定工时记录，
            请在活动结束后于上方逐人完成核定，核定结果会实时同步到学生的个人志愿工时。
          </p>
        </div>
      </section>
    </section>

    <el-dialog
      v-model="hourDialogOpen"
      title="核定志愿工时"
      width="520px"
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
