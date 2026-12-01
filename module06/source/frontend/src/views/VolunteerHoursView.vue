<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowRight,
  CircleCheck,
  Clock,
  Medal,
  Star,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import { useAuthStore } from '../stores/auth'
import { formatDate, formatTimeRange } from '../utils/format'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(true)
const ranking = ref([])
const rankingOpen = ref(false)
const rankingLoading = ref(false)
const likingId = ref('')
const hours = ref({
  summary: { total_hours: 0, hour_count: 0, volunteer_times: 0 },
  records: [],
})

const progress = computed(() =>
  Math.min(100, (Number(hours.value.summary.total_hours || 0) / 20) * 100),
)
const currentRanking = computed(() =>
  ranking.value.find((item) => item.student_id === auth.user?.student_id),
)

function rankingRowClass({ row }) {
  return row.student_id === auth.user?.student_id
    ? 'current-student-ranking-row'
    : ''
}

async function loadRanking() {
  rankingLoading.value = true
  try {
    ranking.value = await api.volunteerHours.ranking()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    rankingLoading.value = false
  }
}

async function openRanking() {
  rankingOpen.value = true
  if (!ranking.value.length) await loadRanking()
}

async function toggleLike(row) {
  if (row.student_id === auth.user?.student_id || likingId.value) return
  likingId.value = row.student_id
  try {
    const result = await api.volunteerHours.toggleLike(row.student_id)
    row.liked_by_me = result.liked
    row.like_count = result.like_count
    ElMessage.success(result.liked ? '点赞成功' : '已取消点赞')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    likingId.value = ''
  }
}

async function loadHours() {
  loading.value = true
  try {
    hours.value = await api.volunteerHours.mine()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

onMounted(loadHours)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="VOLUNTEER HOURS"
      title="个人志愿工时"
      description="查看每场志愿服务的工时记录与核定状态。只有负责人或管理员完成核定的记录才会计入累计工时。"
    >
      <template #actions>
        <el-button :icon="Medal" plain @click="openRanking">
          志愿排行
        </el-button>
        <el-button type="primary" @click="router.push('/activities/volunteer')">
          查看志愿活动
        </el-button>
      </template>
    </PageHeader>

    <section v-loading="loading" class="hours-hero">
      <div class="hours-hero-main">
        <span class="hours-label">累计认定工时</span>
        <div class="hours-value">
          <strong>{{ hours.summary.total_hours || 0 }}</strong>
          <span>小时</span>
        </div>
        <p>本学期目标 20 小时，已完成 {{ Math.round(progress) }}%</p>
        <div class="hours-progress">
          <i :style="{ width: `${progress}%` }" />
        </div>
      </div>
      <div class="hours-side-stats">
        <div>
          <span class="strip-icon green"><el-icon><CircleCheck /></el-icon></span>
          <p><strong>{{ hours.summary.hour_count || 0 }}</strong><small>已核定记录</small></p>
        </div>
        <div>
          <span class="strip-icon orange"><el-icon><Clock /></el-icon></span>
          <p><strong>{{ hours.summary.volunteer_times || 0 }}</strong><small>志愿活动次数</small></p>
        </div>
        <div>
          <span class="strip-icon blue"><el-icon><Medal /></el-icon></span>
          <p><strong>{{ progress >= 100 ? '已达成' : '进行中' }}</strong><small>学期目标</small></p>
        </div>
      </div>
    </section>

    <section class="surface-card hours-table-card">
      <div class="card-heading">
        <div>
          <span>RECORDS</span>
          <h3>工时明细</h3>
        </div>
        <span class="count-badge">{{ hours.records.length }} 条</span>
      </div>
      <el-table v-if="hours.records.length" :data="hours.records" style="width: 100%">
        <el-table-column label="活动名称" min-width="220">
          <template #default="{ row }">
            <div class="hours-activity">
              <span>{{ row.activity_title.slice(0, 1) }}</span>
              <div>
                <strong>{{ row.activity_title }}</strong>
                <small>{{ formatDate(row.activity_start_time, 'YYYY-MM-DD HH:mm') }}</small>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="location" label="服务地点" min-width="150" />
        <el-table-column label="认定工时" width="120">
          <template #default="{ row }">
            <strong class="hour-number">{{ row.hours }} h</strong>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <StatusTag :value="row.hour_status" kind="hour" />
          </template>
        </el-table-column>
        <el-table-column label="记录时间" width="130">
          <template #default="{ row }">{{ formatDate(row.create_time) }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="170">
          <template #default="{ row }">
            <span class="muted-cell">{{ row.remark || '—' }}</span>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState
        v-else-if="!loading"
        title="还没有志愿工时记录"
        description="报名并完成志愿活动签到后，负责人可为你生成本次工时记录。"
      >
        <el-button type="primary" @click="router.push('/activities/volunteer')">
          去找志愿活动 <el-icon class="el-icon--right"><ArrowRight /></el-icon>
        </el-button>
      </EmptyState>
    </section>

    <section class="hours-help">
      <span>如何核定工时？</span>
      <p>活动负责人完成签到后生成工时记录，按实际服务时长核定；对结果有疑问可联系活动负责人。</p>
    </section>

    <el-drawer
      v-model="rankingOpen"
      title="志愿工时排行"
      size="640px"
      class="volunteer-ranking-drawer"
    >
      <section v-loading="rankingLoading" class="volunteer-ranking-drawer-body">
        <div class="ranking-drawer-summary">
          <div>
            <span>VOLUNTEER LEADERBOARD</span>
            <h3>全校学生志愿排行</h3>
            <p>按已核定总工时排名，总工时相同时并列名次。</p>
          </div>
          <strong>
            {{ currentRanking ? `我的排名 ${currentRanking.rank_no}` : '暂未上榜' }}
          </strong>
        </div>

        <el-table
          v-if="ranking.length"
          :data="ranking"
          :row-class-name="rankingRowClass"
          style="width: 100%"
        >
          <el-table-column label="排名" width="72" align="center">
            <template #default="{ row }">
              <span class="ranking-position" :class="`top-${row.rank_no}`">
                {{ row.rank_no }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="学生" min-width="190">
            <template #default="{ row }">
              <div class="ranking-student">
                <span>{{ row.student_name.slice(0, 1) }}</span>
                <div>
                  <strong>
                    {{ row.student_name }}
                    <em v-if="row.student_id === auth.user?.student_id">当前账号</em>
                  </strong>
                  <small>{{ row.college_name }}</small>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="工时" width="90" align="center">
            <template #default="{ row }">
              <strong class="hour-number">{{ Number(row.total_hours).toFixed(1) }}h</strong>
            </template>
          </el-table-column>
          <el-table-column label="点赞" width="110" align="center">
            <template #default="{ row }">
              <el-button
                size="small"
                :type="row.liked_by_me ? 'primary' : 'default'"
                :plain="!row.liked_by_me"
                :disabled="row.student_id === auth.user?.student_id"
                :loading="likingId === row.student_id"
                @click="toggleLike(row)"
              >
                <el-icon><Star /></el-icon>
                {{ row.liked_by_me ? '已赞' : '点赞' }} {{ row.like_count }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <EmptyState
          v-else-if="!rankingLoading"
          title="暂无学生排行数据"
          description="学生工时核定后，排行榜会显示在这里。"
        />
      </section>
    </el-drawer>
  </div>
</template>
