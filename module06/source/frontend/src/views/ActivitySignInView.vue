<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Check,
  CircleCheck,
  Clock,
  DataAnalysis,
  UserFilled,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import {
  ACTIVITY_TYPE_LABEL,
  REGISTRATION_STATUS,
} from '../constants'
import { formatDateTime, formatTimeRange, initials } from '../utils/format'

const route = useRoute()
const loading = ref(true)
const detailLoading = ref(false)
const signingId = ref('')
const activities = ref([])
const selectedId = ref('')
const registrations = ref([])

const selectedActivity = computed(() =>
  activities.value.find((activity) => activityKey(activity) === selectedId.value),
)

const signedCount = computed(
  () => registrations.value.filter((item) => item.reg_status === 1).length,
)

const attendanceRate = computed(() => {
  if (!registrations.value.length) return 0
  return ((signedCount.value / registrations.value.length) * 100).toFixed(1)
})

function activityKey(activity) {
  return `${activity.activity_type}-${activity.activity_id}`
}

async function loadRegistrations(activity) {
  if (!activity) {
    registrations.value = []
    return
  }
  detailLoading.value = true
  try {
    registrations.value = await api.activities.registrations(
      activity.activity_type,
      activity.activity_id,
    )
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    detailLoading.value = false
  }
}

async function selectActivity(key) {
  selectedId.value = key
  await loadRegistrations(selectedActivity.value)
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
    await loadRegistrations(selectedActivity.value)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function signIn(registration) {
  if (!selectedActivity.value) return
  signingId.value = registration.student_id
  try {
    await api.activities.signIn(
      selectedActivity.value.activity_type,
      selectedActivity.value.activity_id,
      {
        student_id: registration.student_id,
        sign_type: 2,
      },
    )
    ElMessage.success(`已为 ${registration.student_name} 完成签到`)
    await loadRegistrations(selectedActivity.value)
    const refreshed = await api.activities.list({
      activity_type: selectedActivity.value.activity_type,
    })
    const updated = refreshed.find(
      (activity) => activityKey(activity) === selectedId.value,
    )
    if (updated) {
      const index = activities.value.findIndex(
        (activity) => activityKey(activity) === selectedId.value,
      )
      if (index >= 0) activities.value[index] = updated
    }
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    signingId.value = ''
  }
}

onMounted(loadActivities)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="ATTENDANCE CONTROL"
      title="活动签到"
      description="签到由活动负责人统一登记。负责人核对报名名单后为到场人员确认签到，参与者无需扫码。"
    />

    <section v-loading="loading" class="signin-layout">
      <aside class="surface-card signin-sidebar">
        <div class="card-heading">
          <div>
            <span>MY ACTIVITIES</span>
            <h3>我负责的活动</h3>
          </div>
          <span class="count-badge">{{ activities.length }} 场</span>
        </div>
        <div v-if="activities.length" class="signin-activity-list">
          <button
            v-for="activity in activities"
            :key="activityKey(activity)"
            :class="{ active: selectedId === activityKey(activity) }"
            @click="selectActivity(activityKey(activity))"
          >
            <span class="signin-type" :class="activity.activity_type">
              {{ activity.activity_type === 'sports' ? '文' : '志' }}
            </span>
            <span class="signin-activity-copy">
              <strong>{{ activity.title }}</strong>
              <small>{{ formatTimeRange(activity.start_time, activity.end_time) }}</small>
              <em>
                已签到 {{ activity.signed_count }}/{{ activity.registered_count }}
              </em>
            </span>
            <StatusTag :value="activity.status" kind="activity" />
          </button>
        </div>
        <EmptyState
          v-else-if="!loading"
          title="暂无负责中的活动"
          description="活动申请通过后，负责人可在这里执行签到。"
        />
      </aside>

      <section v-if="selectedActivity" class="surface-card signin-main">
        <div class="signin-header">
          <div>
            <span>{{ ACTIVITY_TYPE_LABEL[selectedActivity.activity_type] }}</span>
            <h2>{{ selectedActivity.title }}</h2>
            <p>
              {{ formatTimeRange(selectedActivity.start_time, selectedActivity.end_time) }}
              · {{ selectedActivity.location }}
            </p>
          </div>
        </div>

        <div class="signin-stat-row">
          <div>
            <span class="strip-icon blue"><el-icon><UserFilled /></el-icon></span>
            <p><strong>{{ registrations.length }}</strong><small>报名人数</small></p>
          </div>
          <div>
            <span class="strip-icon green"><el-icon><CircleCheck /></el-icon></span>
            <p><strong>{{ signedCount }}</strong><small>已签到</small></p>
          </div>
          <div>
            <span class="strip-icon orange"><el-icon><Clock /></el-icon></span>
            <p><strong>{{ registrations.length - signedCount }}</strong><small>待签到</small></p>
          </div>
          <div>
            <span class="strip-icon pink"><el-icon><DataAnalysis /></el-icon></span>
            <p><strong>{{ attendanceRate }}%</strong><small>签到率</small></p>
          </div>
        </div>

        <div class="signin-toolbar">
          <div>
            <h3>签到名单</h3>
            <p>请负责人核对到场人员，并在右侧统一确认签到。</p>
          </div>
          <span class="live-status"><i /> 签到窗口开放</span>
        </div>

        <el-table
          v-loading="detailLoading"
          :data="registrations"
          style="width: 100%"
        >
          <el-table-column label="参与者" min-width="200">
            <template #default="{ row }">
              <div class="table-person">
                <span class="member-avatar small">{{ initials(row.student_name) }}</span>
                <div>
                  <strong>{{ row.student_name }}</strong>
                  <small>{{ row.student_id }}</small>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="college_name" label="学院" min-width="150" />
          <el-table-column label="参与身份" width="110">
            <template #default="{ row }">
              {{ row.participant_role === 2 ? '志愿者' : '参与者' }}
            </template>
          </el-table-column>
          <el-table-column label="状态" width="115">
            <template #default="{ row }">
              <StatusTag :value="row.reg_status" kind="registration" />
            </template>
          </el-table-column>
          <el-table-column label="签到时间" width="145">
            <template #default="{ row }">
              {{ row.sign_time ? formatDateTime(row.sign_time).slice(5) : '—' }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" align="right">
            <template #default="{ row }">
              <el-button
                v-if="row.reg_status !== 1"
                size="small"
                type="primary"
                plain
                :loading="signingId === row.student_id"
                @click="signIn(row)"
              >
                确认签到
              </el-button>
              <span v-else class="checked-label">
                <el-icon><Check /></el-icon> 已完成
              </span>
            </template>
          </el-table-column>
        </el-table>

        <EmptyState
          v-if="!detailLoading && !registrations.length"
          title="还没有报名名单"
          description="学生完成报名后，名单会实时同步到这里。"
        />
      </section>
    </section>
  </div>
</template>
