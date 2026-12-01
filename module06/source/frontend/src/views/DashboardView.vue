<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import {
  ArrowRight,
  Calendar,
  Clock,
  DocumentAdd,
  EditPen,
  OfficeBuilding,
  Stamp,
  Tickets,
} from '@element-plus/icons-vue'
import MetricCard from '../components/MetricCard.vue'
import StatusTag from '../components/StatusTag.vue'
import { api } from '../api'
import { ROLE } from '../constants'
import { useAuthStore } from '../stores/auth'
import { formatShortDate, formatTimeRange } from '../utils/format'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(true)
const dashboard = ref({
  stats: [],
  todos: [],
  upcoming: [],
  activityGuide: [],
})

const today = dayjs()

const greeting = computed(() => {
  if (auth.roleCode === ROLE.ADMIN) return '校园社团运行情况，一目了然'
  return auth.hasClubResponsibility
    ? '组织活动，也记录每一次共同参与'
    : '发现同好，也记录你的每一次参与'
})

const heroCopy = computed(() => {
  if (auth.roleCode === ROLE.ADMIN) {
    return `当前有 ${dashboard.value.stats?.[0]?.value || 0} 项申请等待审核，另有 1 个社团考核待审定。`
  }
  if (auth.hasClubResponsibility) {
    return '社区图书整理活动将在 11 月 28 日开始，报名与签到名单已同步。'
  }
  return '秋日飞盘友谊赛将在 11 月 26 日开始，记得查看活动须知。'
})

const quickActions = computed(() => {
  if (auth.roleCode === ROLE.ADMIN) {
    return [
      {
        title: '社团审核',
        description: '处理注册、注销与资料变更',
        icon: Stamp,
        route: '/admin/audits/clubs',
        tone: 'green',
      },
      {
        title: '活动审核',
        description: '审批文体与志愿活动',
        icon: Calendar,
        route: '/admin/audits/activities',
        tone: 'orange',
      },
      {
        title: '社团考核',
        description: '审定学期考核结果',
        icon: DocumentAdd,
        route: '/admin/assessments',
        tone: 'blue',
      },
    ]
  }
  if (auth.hasClubResponsibility) {
    return [
      {
        title: '维护社团资料',
        description: '更新简介并提交团委审核',
        icon: OfficeBuilding,
        route: '/club/manage',
        tone: 'green',
      },
      {
        title: '发起活动',
        description: '文体或志愿活动申请',
        icon: EditPen,
        route: '/activities/volunteer',
        tone: 'orange',
      },
      {
        title: '处理报名',
        description: '查看名单、完成签到',
        icon: Tickets,
        route: '/activities/signin',
        tone: 'blue',
      },
    ]
  }
  return [
    {
      title: '申请成立社团',
      description: '完善资料后提交团委审核',
      icon: DocumentAdd,
      route: '/club/application',
      tone: 'green',
    },
    {
      title: '浏览活动',
      description: '报名感兴趣的活动',
      icon: Calendar,
      route: '/activities/plaza',
      tone: 'orange',
    },
    {
      title: '查看志愿工时',
      description: '了解认定记录与累计时长',
      icon: Clock,
      route: '/personal/hours',
      tone: 'blue',
    },
  ]
})

const maxTrend = computed(() =>
  Math.max(1, ...dashboard.value.activityGuide.map((item) => item.value)),
)

async function loadDashboard() {
  loading.value = true
  try {
    dashboard.value = await api.dashboard()
  } finally {
    loading.value = false
  }
}

onMounted(loadDashboard)
</script>

<template>
  <div v-loading="loading" class="dashboard-page">
    <section class="dashboard-intro">
      <div>
        <p class="date-line">
          {{ today.format('YYYY年M月D日') }} · 星期{{ ['日', '一', '二', '三', '四', '五', '六'][today.day()] }}
        </p>
        <h1>{{ auth.user?.student_name }}，{{ greeting }}</h1>
      </div>
      <button class="quiet-link" @click="router.push('/personal/records')">
        查看我的记录 <el-icon><ArrowRight /></el-icon>
      </button>
    </section>

    <section class="dashboard-hero">
      <div class="hero-grid" />
      <div class="hero-content">
        <span class="hero-badge">{{ auth.roleMeta?.shortLabel }} · 今日工作台</span>
        <h2>{{ heroCopy }}</h2>
        <p>所有操作均会同步至审核记录，关键节点可随时追踪。</p>
        <el-button
          class="hero-button"
          type="primary"
          @click="
            router.push(
              auth.roleCode === 3
                ? '/admin/audits/clubs'
                : auth.hasClubResponsibility
                  ? '/club/manage'
                  : '/activities/plaza',
            )
          "
        >
          进入待办
          <el-icon class="el-icon--right"><ArrowRight /></el-icon>
        </el-button>
      </div>
      <div class="hero-art" aria-hidden="true">
        <div class="art-ring art-ring-one" />
        <div class="art-ring art-ring-two" />
        <div class="art-card">
          <span>本周校园</span>
          <strong>7</strong>
          <small>场活动正在进行</small>
        </div>
        <i class="art-dot art-dot-one" />
        <i class="art-dot art-dot-two" />
        <i class="art-dot art-dot-three" />
      </div>
    </section>

    <section class="metric-grid">
      <MetricCard
        v-for="(stat, index) in dashboard.stats"
        :key="stat.label"
        :label="stat.label"
        :value="stat.value"
        :suffix="stat.suffix"
        :hint="stat.hint"
        :icon="stat.icon"
        :tone="['green', 'orange', 'blue', 'pink'][index % 4]"
      />
    </section>

    <section class="dashboard-columns">
      <article class="surface-card todo-panel">
        <div class="card-heading">
          <div>
            <span>ACTION NEEDED</span>
            <h3>需要你关注</h3>
          </div>
          <span class="count-badge">{{ dashboard.todos.length }} 项</span>
        </div>
        <div class="todo-list">
          <button
            v-for="(todo, index) in dashboard.todos"
            :key="`${todo.title}-${index}`"
            class="todo-item"
            @click="router.push(todo.route)"
          >
            <span class="todo-index" :class="`tone-${todo.tone}`">
              {{ String(index + 1).padStart(2, '0') }}
            </span>
            <span class="todo-copy">
              <strong>{{ todo.title }}</strong>
              <small>{{ todo.description }}</small>
            </span>
            <span class="todo-action">
              {{ todo.action }}
              <el-icon><ArrowRight /></el-icon>
            </span>
          </button>
        </div>
      </article>

      <article class="surface-card trend-panel">
        <div class="card-heading">
          <div>
            <span>PARTICIPATION</span>
            <h3>近 6 月活动参与</h3>
          </div>
          <span class="trend-up">+16%</span>
        </div>
        <div class="trend-chart">
          <div
            v-for="item in dashboard.activityGuide"
            :key="item.month"
            class="trend-column"
          >
            <span class="trend-value">{{ item.value }}</span>
            <div class="trend-track">
              <i :style="{ height: `${(item.value / maxTrend) * 100}%` }" />
            </div>
            <small>{{ item.month }}</small>
          </div>
        </div>
        <div class="trend-note">
          <span class="trend-line" />
          <p>11 月活动参与人次为 <strong>28</strong>，达到本学期最高。</p>
        </div>
      </article>
    </section>

    <section class="dashboard-lower">
      <article class="surface-card upcoming-panel">
        <div class="card-heading">
          <div>
            <span>UPCOMING</span>
            <h3>近期活动</h3>
          </div>
          <button class="text-button" @click="router.push('/activities/plaza')">
            全部活动 <el-icon><ArrowRight /></el-icon>
          </button>
        </div>
        <div class="upcoming-list">
          <button
            v-for="activity in dashboard.upcoming"
            :key="`${activity.activity_type}-${activity.activity_id}`"
            class="upcoming-item"
            @click="
              router.push(
                activity.activity_type === 'sports'
                  ? '/activities/sports'
                  : '/activities/volunteer',
              )
            "
          >
            <span class="date-block">
              <strong>{{ formatShortDate(activity.start_time).slice(0, 2) }}</strong>
              <small>{{ formatShortDate(activity.start_time).slice(3) }}</small>
            </span>
            <span class="upcoming-copy">
              <span>
                <strong>{{ activity.title }}</strong>
                <StatusTag :value="activity.status" kind="activity" />
              </span>
              <small>
                {{ formatTimeRange(activity.start_time, activity.end_time) }}
                · {{ activity.location }}
              </small>
            </span>
            <span class="activity-count">{{ activity.registered_count }}/{{ activity.capacity }}</span>
          </button>
        </div>
      </article>

      <article class="surface-card quick-panel">
        <div class="card-heading">
          <div>
            <span>SHORTCUTS</span>
            <h3>快捷入口</h3>
          </div>
        </div>
        <div class="quick-list">
          <button
            v-for="action in quickActions"
            :key="action.title"
            class="quick-item"
            @click="router.push(action.route)"
          >
            <span class="quick-icon" :class="`tone-${action.tone}`">
              <el-icon><component :is="action.icon" /></el-icon>
            </span>
            <span>
              <strong>{{ action.title }}</strong>
              <small>{{ action.description }}</small>
            </span>
            <el-icon><ArrowRight /></el-icon>
          </button>
        </div>
      </article>
    </section>
  </div>
</template>
