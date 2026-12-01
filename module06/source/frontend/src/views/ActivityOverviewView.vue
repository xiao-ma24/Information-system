<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Calendar,
  Check,
  Clock,
  Refresh,
  Search,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import { ACTIVITY_TYPE_LABEL } from '../constants'
import { formatTimeRange } from '../utils/format'

const loading = ref(true)
const activities = ref([])
const filters = reactive({
  keyword: '',
  type: '',
  status: '',
})

const filteredActivities = computed(() => {
  const keyword = filters.keyword.trim().toLowerCase()
  return activities.value.filter((activity) => {
    if (filters.type && activity.activity_type !== filters.type) return false
    if (filters.status && activity.status !== Number(filters.status)) return false
    if (
      keyword
      && !`${activity.title}${activity.location}${activity.organizer_name}${activity.club_name}`
        .toLowerCase()
        .includes(keyword)
    ) {
      return false
    }
    return true
  })
})

const stats = computed(() => ({
  total: activities.value.length,
  pending: activities.value.filter((item) => item.status === 0).length,
  published: activities.value.filter((item) => item.status === 1).length,
}))

async function loadActivities() {
  loading.value = true
  try {
    activities.value = await api.activities.list()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

onMounted(loadActivities)
</script>

<template>
  <div>
    <PageHeader
      eyebrow="ACTIVITY OVERVIEW"
      title="活动概览"
      description="统一查看全校文体活动与志愿活动的审核和发布状态。已结束活动仅在活动记录中留存。"
    >
      <template #actions>
        <el-button :icon="Refresh" plain :loading="loading" @click="loadActivities">
          刷新数据
        </el-button>
      </template>
    </PageHeader>

    <section class="overview-stat-grid">
      <article>
        <span class="overview-stat-icon total"><el-icon><Calendar /></el-icon></span>
        <div><small>全部活动</small><strong>{{ stats.total }}</strong></div>
      </article>
      <article>
        <span class="overview-stat-icon pending"><el-icon><Clock /></el-icon></span>
        <div><small>待审核</small><strong>{{ stats.pending }}</strong></div>
      </article>
      <article>
        <span class="overview-stat-icon published"><el-icon><Check /></el-icon></span>
        <div><small>已发布</small><strong>{{ stats.published }}</strong></div>
      </article>
    </section>

    <section class="filter-bar">
      <el-input
        v-model="filters.keyword"
        class="filter-search"
        :prefix-icon="Search"
        placeholder="搜索活动、负责人或社团"
        clearable
      />
      <el-select v-model="filters.type" clearable placeholder="全部活动类型">
        <el-option label="文体活动" value="sports" />
        <el-option label="志愿活动" value="volunteer" />
      </el-select>
      <el-select v-model="filters.status" clearable placeholder="全部状态">
        <el-option label="待审核" value="0" />
        <el-option label="已发布" value="1" />
        <el-option label="已驳回" value="2" />
      </el-select>
    </section>

    <section v-loading="loading" class="surface-card overview-table-card">
      <el-table :data="filteredActivities" style="width: 100%">
        <el-table-column label="活动名称" min-width="230">
          <template #default="{ row }">
            <div class="overview-activity-title">
              <span :class="row.activity_type">
                {{ ACTIVITY_TYPE_LABEL[row.activity_type].slice(0, 1) }}
              </span>
              <div>
                <strong>{{ row.title }}</strong>
                <small>{{ ACTIVITY_TYPE_LABEL[row.activity_type] }}</small>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="club_name" label="主办单位" min-width="160" />
        <el-table-column label="负责人" min-width="150">
          <template #default="{ row }">
            <div class="overview-person">
              <strong>{{ row.organizer_name }}</strong>
              <small>{{ row.organizer_college }}</small>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="活动时间" min-width="210">
          <template #default="{ row }">
            {{ formatTimeRange(row.start_time, row.end_time) }}
          </template>
        </el-table-column>
        <el-table-column prop="location" label="活动地点" min-width="160" />
        <el-table-column label="报名 / 名额" width="120" align="center">
          <template #default="{ row }">
            <span class="overview-count">{{ row.registered_count }}/{{ row.capacity }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <StatusTag :value="row.status" kind="activity" />
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-if="!loading && !filteredActivities.length"
        title="没有匹配的活动"
        description="尝试清空搜索关键词或筛选条件。"
      />
    </section>
  </div>
</template>

<style scoped>
.overview-stat-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  margin-bottom: 17px;
}

.overview-stat-grid article {
  display: flex;
  min-height: 92px;
  align-items: center;
  gap: 13px;
  padding: 17px;
  border: 1px solid var(--line);
  border-radius: 14px;
  background: #fff;
}

.overview-stat-icon {
  display: grid;
  width: 42px;
  height: 42px;
  flex: 0 0 42px;
  place-items: center;
  border-radius: 12px;
  font-size: 19px;
}

.overview-stat-icon.total {
  color: #185f45;
  background: #e7f4ed;
}

.overview-stat-icon.pending {
  color: #85601d;
  background: #fff2d8;
}

.overview-stat-icon.published {
  color: #256c4d;
  background: #e4f5ec;
}

.overview-stat-icon.ended {
  color: #53655c;
  background: #edf2ef;
}

.overview-stat-grid article > div {
  display: flex;
  flex-direction: column;
}

.overview-stat-grid small {
  color: #7b8b82;
  font-size: 13px;
}

.overview-stat-grid strong {
  margin-top: 2px;
  color: #1b3025;
  font-size: 25px;
}

.overview-table-card {
  overflow: hidden;
  padding: 20px;
}

.overview-activity-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.overview-activity-title > span {
  display: grid;
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  place-items: center;
  border-radius: 9px;
  font-size: 13px;
  font-weight: 800;
}

.overview-activity-title > span.sports {
  color: #8c591f;
  background: #fff0df;
}

.overview-activity-title > span.volunteer {
  color: #176b4c;
  background: #e6f4ec;
}

.overview-activity-title > div,
.overview-person {
  display: flex;
  flex-direction: column;
}

.overview-activity-title strong,
.overview-person strong {
  color: #293c32;
  font-size: 13px;
}

.overview-activity-title small,
.overview-person small {
  margin-top: 3px;
  color: #8d9993;
  font-size: 12px;
}

.overview-count {
  color: #2b5544;
  font-weight: 700;
}

@media (max-width: 900px) {
  .overview-stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 540px) {
  .overview-stat-grid {
    grid-template-columns: 1fr;
  }
}
</style>
