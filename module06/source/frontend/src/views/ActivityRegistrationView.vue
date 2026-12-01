<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight,
  Calendar,
  Check,
  Clock,
  Location,
  Star,
  Tickets,
  User,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import ActivityDiscussionPanel from '../components/ActivityDiscussionPanel.vue'
import { api } from '../api'
import {
  ACTIVITY_TYPE_LABEL,
  HOBBY_TAG_META,
  REGISTRATION_STATUS,
} from '../constants'
import { useAuthStore } from '../stores/auth'
import { formatTimeRange } from '../utils/format'
import { rankByRecommendation } from '../utils/recommendation'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const isAdmin = computed(() => auth.roleCode === 3)
const loading = ref(true)
const actionLoading = ref('')
const activities = ref([])
const myRegistrations = ref([])
const activeType = ref(route.query.type === 'volunteer' ? 'volunteer' : 'sports')
const detailOpen = ref(false)
const selectedActivity = ref(null)
const plazaSection = ref(isAdmin.value ? 'discussion' : 'activities')

const pageDescription = computed(() => {
  if (plazaSection.value === 'discussion') {
    return isAdmin.value
      ? '集中查看并管理活动广场讨论内容，及时清理不当帖子与回复。'
      : '浏览活动讨论、分享活动想法与参与感受，也可以上传图片、点赞和回复。'
  }
  return '浏览正在招募的活动，兴趣匹配内容会优先展示。已结束活动请在“活动记录”中查看。'
})

const recommendedCount = computed(
  () => activities.value.filter((activity) => activity.recommended).length,
)

const hobbyLabels = computed(() =>
  (auth.user?.hobby_tags || []).map(
    (code) => HOBBY_TAG_META[code]?.label || code,
  ),
)

const typeActivities = computed(() =>
  activities.value.filter(
    (activity) => activity.activity_type === activeType.value,
  ),
)

const activeRegistrations = computed(() =>
  myRegistrations.value.filter(
    (registration) =>
      registration.activity.activity_type === activeType.value &&
      Number(registration.activity.status) === 1 &&
      registration.reg_status !== 2,
  ),
)

const volunteerCount = computed(
  () =>
    myRegistrations.value.filter(
      (registration) =>
        registration.activity.activity_type === 'volunteer' &&
        Number(registration.activity.status) === 1 &&
        registration.reg_status !== 2,
    ).length,
)

async function loadData() {
  loading.value = true
  try {
    const [sports, volunteers, registrations] = await Promise.all([
      api.activities.list({ activity_type: 'sports', status: 1 }),
      api.activities.list({ activity_type: 'volunteer', status: 1 }),
      isAdmin.value ? Promise.resolve([]) : api.activities.myRegistrations(),
    ])
    activities.value = rankByRecommendation(
      [...sports, ...volunteers],
      auth.user?.hobby_tags || [],
      { activity: true },
    ).sort(
      (a, b) =>
        b.recommendation_score - a.recommendation_score
        || new Date(a.start_time) - new Date(b.start_time),
    )
    myRegistrations.value = registrations.filter(
      (registration) => registration.reg_status !== 2,
    )
    if (route.query.id) {
      const matched = activities.value.find(
        (activity) =>
          String(activity.activity_id) === String(route.query.id) &&
          activity.activity_type === activeType.value,
      )
      if (matched) {
        selectedActivity.value = matched
        detailOpen.value = true
      }
    }
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function register(activity) {
  const key = `${activity.activity_type}-${activity.activity_id}`
  actionLoading.value = key
  try {
    await api.activities.register(activity.activity_type, activity.activity_id)
    ElMessage.success(
      activity.activity_type === 'volunteer'
        ? '报名成功，你将以志愿者身份参加'
        : '报名成功，你将以参与者身份参加',
    )
    await loadData()
    const refreshed = activities.value.find(
      (item) =>
        item.activity_type === activity.activity_type &&
        item.activity_id === activity.activity_id,
    )
    if (refreshed && detailOpen.value) selectedActivity.value = refreshed
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    actionLoading.value = ''
  }
}

function openDetail(activity) {
  selectedActivity.value = activity
  detailOpen.value = true
}

function registrationActionLabel(activity) {
  const registration = activity.my_registration
  if (!registration) return ''
  return Number(registration.reg_status) === 1 ? '已签到' : '已报名'
}

function unavailableActionLabel(activity) {
  if (Number(activity.status) === 3) return '活动已结束'
  if (Number(activity.status) === 0) return '等待审核'
  if (Number(activity.status) === 2) return '活动未通过'
  if (Number(activity.remaining_count) <= 0) return '名额已满'
  return '暂不可报名'
}

function canCancelRegistration(registration) {
  return (
    Number(registration.reg_status) === 0
    && Number(registration.activity?.status) === 1
  )
}

async function cancelRegistration(registration) {
  try {
    await ElMessageBox.confirm(
      `确认取消“${registration.activity.title}”的报名吗？名额释放后其他同学可以报名。`,
      '取消报名',
      {
        confirmButtonText: '确认取消',
        cancelButtonText: '保留报名',
        type: 'warning',
      },
    )
    actionLoading.value = `${registration.activity_type}-${registration.activity_id}`
    await api.activities.cancelRegistration(
      registration.activity_type,
      registration.activity_id,
    )
    ElMessage.success('已取消报名')
    await loadData()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  } finally {
    actionLoading.value = ''
  }
}

onMounted(loadData)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="ACTIVITY PLAZA"
      title="活动广场"
      :description="pageDescription"
    >
      <template v-if="!isAdmin" #actions>
        <el-button plain :icon="Star" @click="router.push('/personal/interests')">
          调整兴趣
        </el-button>
        <el-button plain :icon="Tickets" @click="router.push('/personal/records')">
          查看全部记录
        </el-button>
      </template>
    </PageHeader>

    <div class="plaza-view-switch">
      <button
        :class="{ active: plazaSection === 'activities' }"
        @click="plazaSection = 'activities'"
      >
        活动浏览
      </button>
      <button
        :class="{ active: plazaSection === 'discussion' }"
        @click="plazaSection = 'discussion'"
      >
        讨论留言
      </button>
      <span v-if="isAdmin">当前为团委管理视图</span>
    </div>

    <ActivityDiscussionPanel v-if="plazaSection === 'discussion'" />

    <template v-else>
      <section class="registration-hero">
      <div>
        <span>{{ isAdmin ? 'ACTIVITY MODERATION' : 'MY ACTIVE SIGN-UPS' }}</span>
        <h2>
          {{ isAdmin ? '了解活动发布状态，进入讨论区处理留言。' : '在校园里，给时间一个具体的去处。' }}
        </h2>
        <p v-if="isAdmin">
          当前共有 {{ activities.length }} 场已发布活动；管理员不参与报名，可在“讨论留言”中管理帖子与回复。
        </p>
        <p v-else>当前保留 {{ activeRegistrations.length }} 项进行中报名，志愿活动报名后会以志愿者身份参加。</p>
        <div class="registration-mini-stats">
          <span v-if="isAdmin">
            <strong>{{ activities.length }}</strong> 场已发布活动
          </span>
          <template v-else>
            <span><strong>{{ activeRegistrations.length }}</strong> 进行中报名</span>
            <span><strong>{{ volunteerCount }}</strong> 次志愿报名</span>
          </template>
        </div>
      </div>
      <div class="registration-calendar-art">
        <span>{{ new Date().toLocaleString('en-US', { month: 'short' }).toUpperCase() }}</span>
        <strong>{{ new Date().getDate() }}</strong>
        <small>ACTIVITY</small>
      </div>
      </section>

      <div class="registration-tabs">
      <button
        v-for="type in ['sports', 'volunteer']"
        :key="type"
        :class="{ active: activeType === type }"
        @click="activeType = type"
      >
        {{ ACTIVITY_TYPE_LABEL[type] }}
        <span>{{ activities.filter((item) => item.activity_type === type).length }}</span>
      </button>
      </div>

      <section class="recommendation-strip">
      <div class="recommendation-strip-copy">
        <span class="recommendation-strip-icon"><el-icon><Star /></el-icon></span>
        <div>
          <strong>发现更符合你的活动</strong>
          <small>当前匹配到 {{ recommendedCount }} 场活动，推荐优先但不影响浏览全部内容。</small>
        </div>
      </div>
      <div class="recommendation-strip-tags">
        <span v-for="label in hobbyLabels" :key="label">{{ label }}</span>
      </div>
      <button @click="router.push('/personal/interests')">修改标签</button>
      </section>

      <section v-loading="loading" class="registration-grid">
      <article
        v-for="activity in typeActivities"
        :key="`${activity.activity_type}-${activity.activity_id}`"
        class="registration-card"
      >
        <div class="registration-date">
          <span>{{ activity.start_time.slice(5, 7) }}月</span>
          <strong>{{ activity.start_time.slice(8, 10) }}</strong>
          <small>{{ new Date(activity.start_time).getHours() }}:00</small>
        </div>
        <div class="registration-content">
          <div class="registration-title">
            <div class="registration-title-head">
              <span>{{ activity.club_name }} · {{ ACTIVITY_TYPE_LABEL[activity.activity_type] }}</span>
              <div class="card-markers">
                <span v-if="activity.recommended" class="recommendation-badge">
                  为你推荐
                </span>
                <StatusTag :value="activity.status" kind="activity" />
              </div>
            </div>
            <h3>{{ activity.title }}</h3>
            <p v-if="activity.recommendation_reason" class="recommendation-reason">
              {{ activity.recommendation_reason }}
            </p>
          </div>
          <div class="registration-meta">
            <span><el-icon><Clock /></el-icon>{{ formatTimeRange(activity.start_time, activity.end_time) }}</span>
            <span><el-icon><Location /></el-icon>{{ activity.location }}</span>
          </div>
          <div class="registration-progress">
            <span>已报名 {{ activity.registered_count }} / {{ activity.capacity }}</span>
            <i><b :style="{ width: `${Math.min(100, (activity.registered_count / activity.capacity) * 100)}%` }" /></i>
            <strong>余 {{ activity.remaining_count }} 位</strong>
          </div>
        </div>
        <div class="registration-action">
          <template v-if="isAdmin">
            <button class="text-button" @click="openDetail(activity)">
              查看详情 <el-icon><ArrowRight /></el-icon>
            </button>
            <span>管理员只读</span>
            <small>不参与报名</small>
          </template>
          <template v-else>
            <button class="text-button" @click="openDetail(activity)">
              查看详情 <el-icon><ArrowRight /></el-icon>
            </button>
            <el-button
              v-if="activity.can_register"
              type="primary"
              :loading="actionLoading === `${activity.activity_type}-${activity.activity_id}`"
              @click="register(activity)"
            >
              立即报名
            </el-button>
            <el-button v-else-if="activity.my_registration" plain disabled>
              <el-icon><Check /></el-icon>
              {{ registrationActionLabel(activity) }}
            </el-button>
            <span v-else>{{ unavailableActionLabel(activity) }}</span>
            <small>{{ activity.activity_type === 'volunteer' ? `志愿者 · ${activity.volunteer_hours}h` : '普通参与者' }}</small>
          </template>
        </div>
      </article>
      </section>

      <section v-if="!isAdmin" class="surface-card my-registration-card">
      <div class="card-heading">
        <div>
          <span>MY SIGN-UPS</span>
          <h3>我的有效报名</h3>
        </div>
        <span class="count-badge">{{ activeRegistrations.length }} 项</span>
      </div>
      <div v-if="activeRegistrations.length" class="my-registration-list">
        <div
          v-for="registration in activeRegistrations"
          :key="registration.registration_id"
          class="my-registration-row"
        >
          <span class="registration-type-icon" :class="registration.activity_type">
            {{ ACTIVITY_TYPE_LABEL[registration.activity_type].slice(0, 1) }}
          </span>
          <div class="my-registration-copy">
            <strong>{{ registration.activity.title }}</strong>
            <small>
              {{ formatTimeRange(registration.activity.start_time, registration.activity.end_time) }}
              · {{ registration.activity.location }}
            </small>
          </div>
          <span class="participant-role">
            {{ registration.participant_role === 2 ? '志愿者' : '参与者' }}
          </span>
          <StatusTag :value="registration.reg_status" kind="registration" />
          <el-button
            v-if="canCancelRegistration(registration)"
            size="small"
            plain
            :loading="actionLoading === `${registration.activity_type}-${registration.activity_id}`"
            @click="cancelRegistration(registration)"
          >
            取消报名
          </el-button>
          <span v-else class="muted-cell">
            {{ Number(registration.reg_status) === 1 ? '已完成签到' : '不可取消' }}
          </span>
        </div>
      </div>
      <EmptyState
        v-else
        title="还没有有效报名"
        description="从上方活动列表选择一项感兴趣的活动；已结束记录可在活动记录中查看。"
      />
      </section>
    </template>

    <el-drawer v-model="detailOpen" :with-header="false" size="560px">
      <div v-if="selectedActivity" class="activity-detail">
        <div class="activity-detail-banner" :class="selectedActivity.activity_type">
          <button class="drawer-close" @click="detailOpen = false">×</button>
          <span>{{ selectedActivity.activity_type_label }}</span>
          <h2>{{ selectedActivity.title }}</h2>
          <StatusTag :value="selectedActivity.status" kind="activity" />
        </div>
        <div class="activity-detail-body">
          <p class="detail-section-label">活动介绍</p>
          <p class="detail-paragraph">{{ selectedActivity.content }}</p>
          <div class="detail-stat-grid">
            <div>
              <span>活动时间</span>
              <strong>{{ formatTimeRange(selectedActivity.start_time, selectedActivity.end_time) }}</strong>
            </div>
            <div>
              <span>活动地点</span>
              <strong>{{ selectedActivity.location }}</strong>
            </div>
            <div>
              <span>负责人</span>
              <strong>{{ selectedActivity.organizer_name }}</strong>
            </div>
            <div>
              <span>报名人数</span>
              <strong>{{ selectedActivity.registered_count }}/{{ selectedActivity.capacity }}</strong>
            </div>
            <div>
              <span>发起单位</span>
              <strong>{{ selectedActivity.organizer_college }}</strong>
            </div>
            <div>
              <span>{{ selectedActivity.activity_type === 'volunteer' ? '人均志愿工时' : '剩余名额' }}</span>
              <strong>
                {{
                  selectedActivity.activity_type === 'volunteer'
                    ? `${selectedActivity.volunteer_hours} h`
                    : `${selectedActivity.remaining_count} 位`
                }}
              </strong>
            </div>
          </div>
          <div class="activity-detail-note">
            <el-icon><Calendar /></el-icon>
            <span>
              文体活动报名后身份为普通参与者，志愿活动报名后身份为志愿者。
            </span>
          </div>
          <div class="drawer-actions">
            <span v-if="isAdmin" class="muted-cell">管理员仅查看活动详情，不参与报名。</span>
            <el-button
              v-else-if="selectedActivity.can_register"
              type="primary"
              :loading="actionLoading === `${selectedActivity.activity_type}-${selectedActivity.activity_id}`"
              @click="register(selectedActivity)"
            >
              确认报名
            </el-button>
            <el-button v-else-if="selectedActivity.my_registration" disabled>
              <el-icon><Check /></el-icon>
              {{ registrationActionLabel(selectedActivity) }}
            </el-button>
            <span v-else class="muted-cell">
              {{ unavailableActionLabel(selectedActivity) }}
            </span>
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.plaza-view-switch {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 15px;
  padding: 4px;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: #fff;
}

.plaza-view-switch button {
  height: 33px;
  padding: 0 16px;
  border: 0;
  border-radius: 8px;
  color: #75847c;
  background: transparent;
  font-size: 13px;
  cursor: pointer;
}

.plaza-view-switch button.active {
  color: #175d40;
  background: #eaf6ef;
  font-weight: 700;
}

.plaza-view-switch > span {
  margin: 0 9px 0 5px;
  color: #919d96;
  font-size: 12px;
}
</style>
