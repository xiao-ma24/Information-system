<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight,
  Plus,
  Search,
  Star,
  User,
  UserFilled,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import {
  CATEGORY_META,
  CLUB_CATEGORIES,
  HOBBY_TAG_META,
  ROLE,
} from '../constants'
import { useAuthStore } from '../stores/auth'
import { formatDate } from '../utils/format'
import { rankByRecommendation } from '../utils/recommendation'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(true)
const actionLoading = ref('')
const clubs = ref([])
const detailOpen = ref(false)
const selectedClub = ref(null)
const filters = reactive({
  keyword: '',
  category: '',
})

const activeCount = computed(
  () => clubs.value.filter((club) => club.status === 'active').length,
)

const pendingCount = computed(
  () => clubs.value.filter((club) => club.status === 'pending').length,
)

const recommendedClubCount = computed(
  () => clubs.value.filter((club) => club.recommended).length,
)

const hobbyLabels = computed(() =>
  (auth.user?.hobby_tags || []).map(
    (code) => HOBBY_TAG_META[code]?.label || code,
  ),
)

async function loadClubs() {
  loading.value = true
  try {
    const rows = await api.clubs.list(filters)
    clubs.value = rankByRecommendation(rows, auth.user?.hobby_tags || [])
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function openDetail(club) {
  selectedClub.value = club
  detailOpen.value = true
}

function openJoinApplication(club) {
  detailOpen.value = false
  router.push({
    name: 'club-join-application',
    params: { clubId: club.club_id },
  })
}

async function exitClub(club) {
  try {
    await ElMessageBox.confirm(
      `确认退出“${club.club_name}”吗？退出后可再次提交加入申请。`,
      '退出社团',
      {
        confirmButtonText: '确认退出',
        cancelButtonText: '再想想',
        type: 'warning',
      },
    )
    actionLoading.value = `${club.club_id}-exit`
    await api.clubs.exit(club.club_id)
    ElMessage.success('已退出该社团')
    await loadClubs()
    detailOpen.value = false
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  } finally {
    actionLoading.value = ''
  }
}

function resetFilters() {
  filters.keyword = ''
  filters.category = ''
  loadClubs()
}

onMounted(loadClubs)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="CLUB DIRECTORY"
      title="社团广场"
      description="了解校园社团的宗旨与最新动态。与你兴趣标签匹配的社团会优先展示，帮助你更快找到志同道合的伙伴。"
    >
      <template #actions>
        <el-button
          v-if="auth.roleCode === ROLE.STUDENT"
          plain
          :icon="Star"
          @click="router.push('/personal/interests')"
        >
          调整兴趣
        </el-button>
        <el-button
          v-if="auth.roleCode === ROLE.STUDENT"
          type="primary"
          :icon="Plus"
          @click="router.push('/club/application')"
        >
          申请成立社团
        </el-button>
        <el-button
          v-else-if="auth.roleCode === ROLE.ADMIN"
          type="primary"
          @click="router.push('/admin/audits/clubs')"
        >
          前往社团审核
        </el-button>
      </template>
    </PageHeader>

    <section class="directory-summary">
      <div>
        <span>在册社团</span>
        <strong>{{ activeCount }}</strong>
      </div>
      <div>
        <span>社团类别</span>
        <strong>{{ CLUB_CATEGORIES.length }}</strong>
      </div>
      <div>
        <span>待审核申请</span>
        <strong>{{ pendingCount }}</strong>
      </div>
      <div v-if="auth.roleCode === ROLE.STUDENT">
        <span>兴趣匹配</span>
        <strong>{{ recommendedClubCount }}</strong>
      </div>
      <p>
        <i />
        提示：加入社团后，可在“社团关系”中随时查看申请进度。
      </p>
    </section>

    <section
      v-if="auth.roleCode === ROLE.STUDENT"
      class="recommendation-strip"
    >
      <div class="recommendation-strip-copy">
        <span class="recommendation-strip-icon"><el-icon><Star /></el-icon></span>
        <div>
          <strong>按兴趣为你排序</strong>
          <small>当前匹配到 {{ recommendedClubCount }} 个社团，其他社团仍会完整展示。</small>
        </div>
      </div>
      <div class="recommendation-strip-tags">
        <span v-for="label in hobbyLabels" :key="label">{{ label }}</span>
      </div>
      <button @click="router.push('/personal/interests')">修改标签</button>
    </section>

    <section class="filter-bar">
      <el-input
        v-model="filters.keyword"
        class="filter-search"
        clearable
        placeholder="搜索社团名称或简介"
        :prefix-icon="Search"
        @keyup.enter="loadClubs"
        @clear="loadClubs"
      />
      <el-select
        v-model="filters.category"
        clearable
        placeholder="全部类别"
        @change="loadClubs"
      >
        <el-option
          v-for="category in CLUB_CATEGORIES"
          :key="category"
          :label="category"
          :value="category"
        />
      </el-select>
      <el-button type="primary" plain @click="loadClubs">查询</el-button>
      <button class="filter-reset" @click="resetFilters">重置</button>
    </section>

    <section v-loading="loading" class="club-grid">
      <article
        v-for="club in clubs"
        :key="club.club_id"
        class="club-card"
        :class="{ muted: club.status !== 'active' }"
      >
        <div class="club-card-top">
          <span
            class="club-emblem"
            :style="{
              color: CATEGORY_META[club.category]?.color,
              background: CATEGORY_META[club.category]?.soft,
            }"
          >
            {{ CATEGORY_META[club.category]?.icon || '社' }}
          </span>
          <div class="card-markers">
            <span v-if="club.recommended" class="recommendation-badge">
              为你推荐
            </span>
            <StatusTag :value="club.status" kind="club" />
          </div>
        </div>
        <div class="club-card-title">
          <span>{{ club.category }}</span>
          <h3>{{ club.club_name }}</h3>
          <p>{{ club.intro }}</p>
        </div>
        <div class="club-meta">
          <span>
            <el-icon><User /></el-icon>
            负责人 {{ club.leader_name }}
          </span>
          <span>
            <el-icon><UserFilled /></el-icon>
            {{ club.member_count }} 名成员
          </span>
          <span>
            <el-icon><Star /></el-icon>
            {{
              Number(club.rating_count) > 0
                ? `${club.rating_average} 分 · ${club.rating_count} 人评分`
                : '暂无活动评分'
            }}
          </span>
          <p v-if="club.recommendation_reason" class="recommendation-reason">
            {{ club.recommendation_reason }}
          </p>
        </div>
        <div class="club-card-footer">
          <button class="text-button" @click="openDetail(club)">
            查看详情 <el-icon><ArrowRight /></el-icon>
          </button>
          <template v-if="auth.roleCode !== ROLE.ADMIN && club.status === 'active'">
            <el-button
              v-if="club.membership_status === 1"
              size="small"
              plain
              :loading="actionLoading === `${club.club_id}-exit`"
              @click="exitClub(club)"
            >
              已加入
            </el-button>
            <el-button
              v-else-if="club.membership_status === 0"
              size="small"
              disabled
            >
              申请中
            </el-button>
            <el-button
              v-else
              size="small"
              type="primary"
              @click="openJoinApplication(club)"
            >
              申请加入
            </el-button>
          </template>
        </div>
      </article>
    </section>

    <EmptyState
      v-if="!loading && !clubs.length"
      title="没有找到匹配的社团"
      description="试试更换社团类别，或清空搜索关键词。"
    >
      <el-button plain @click="resetFilters">查看全部社团</el-button>
    </EmptyState>

    <el-drawer
      v-model="detailOpen"
      size="520px"
      class="club-detail-drawer"
      :with-header="false"
    >
      <div v-if="selectedClub" class="club-detail">
        <div
          class="club-detail-cover"
          :style="{
            '--category-color': CATEGORY_META[selectedClub.category]?.color,
          }"
        >
          <button class="drawer-close" @click="detailOpen = false">×</button>
          <span class="large-emblem">
            {{ CATEGORY_META[selectedClub.category]?.icon || '社' }}
          </span>
          <p>{{ selectedClub.category }}</p>
          <h2>{{ selectedClub.club_name }}</h2>
          <StatusTag :value="selectedClub.status" kind="club" />
        </div>
        <div class="club-detail-body">
          <p class="detail-section-label">社团简介</p>
          <p class="club-full-intro">{{ selectedClub.intro }}</p>
          <div class="detail-stat-grid">
            <div>
              <span>负责人</span>
              <strong>{{ selectedClub.leader_name }}</strong>
            </div>
            <div>
              <span>在册成员</span>
              <strong>{{ selectedClub.member_count }} 人</strong>
            </div>
            <div>
              <span>成立时间</span>
              <strong>{{ formatDate(selectedClub.founded_date) }}</strong>
            </div>
            <div>
              <span>挂靠学院</span>
              <strong>{{ selectedClub.college_name }}</strong>
            </div>
            <div>
              <span>活动评分</span>
              <strong>
                {{
                  Number(selectedClub.rating_count) > 0
                    ? `${selectedClub.rating_average} / 5`
                    : '暂无评分'
                }}
              </strong>
            </div>
            <div>
              <span>评分人数</span>
              <strong>{{ selectedClub.rating_count || 0 }} 人</strong>
            </div>
          </div>
          <div class="process-hint">
            <span>加入流程</span>
            <p>提交申请 → 社团负责人确认 → 加入成功，可在个人中心随时查看状态。</p>
          </div>
          <div
            v-if="auth.roleCode !== ROLE.ADMIN && selectedClub.status === 'active'"
            class="drawer-actions"
          >
            <el-button
              v-if="selectedClub.membership_status === 1"
              plain
              @click="exitClub(selectedClub)"
            >
              退出社团
            </el-button>
            <el-button
              v-else-if="selectedClub.membership_status === 0"
              disabled
            >
              入社申请处理中
            </el-button>
            <el-button
              v-else
              type="primary"
              @click="openJoinApplication(selectedClub)"
            >
              提交入社申请
            </el-button>
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>
