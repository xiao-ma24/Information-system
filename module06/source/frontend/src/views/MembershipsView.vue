<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Right } from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import { CATEGORY_META } from '../constants'
import { useAuthStore } from '../stores/auth'
import { formatDate } from '../utils/format'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(true)
const actionLoading = ref(null)
const memberships = ref([])
const filter = ref('all')

const isCancelled = (membership) => membership.club_status === 'cancelled'
const isManager = (membership) =>
  membership.leader_id === auth.user?.student_id

const counts = computed(() => ({
  joined: memberships.value.filter(
    (item) => item.join_status === 1 && !isCancelled(item),
  ).length,
  pending: memberships.value.filter(
    (item) => item.join_status === 0 && !isCancelled(item),
  ).length,
  exited: memberships.value.filter(
    (item) => item.join_status === 2 || isCancelled(item),
  ).length,
}))

const filteredMemberships = computed(() => {
  if (filter.value === 'all') return memberships.value
  if (filter.value === '1') {
    return memberships.value.filter(
      (item) => item.join_status === 1 && !isCancelled(item),
    )
  }
  if (filter.value === '0') {
    return memberships.value.filter(
      (item) => item.join_status === 0 && !isCancelled(item),
    )
  }
  return memberships.value.filter(
    (item) => item.join_status === 2 || isCancelled(item),
  )
})

async function loadMemberships({ silent = false } = {}) {
  if (!silent) loading.value = true
  try {
    const [rows] = await Promise.all([
      api.clubs.myMemberships(),
      auth.refresh(),
    ])
    memberships.value = rows
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    if (!silent) loading.value = false
  }
}

function refreshWhenVisible() {
  if (document.visibilityState === 'visible') loadMemberships({ silent: true })
}

async function exitClub(membership) {
  const label = membership.join_status === 0 ? '撤回申请' : '退出社团'
  try {
    await ElMessageBox.confirm(
      membership.join_status === 0
        ? `确认撤回“${membership.club_name}”的入社申请吗？`
        : `确认退出“${membership.club_name}”吗？`,
      label,
      {
        confirmButtonText: `确认${label}`,
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
    actionLoading.value = membership.member_id
    await api.clubs.exit(membership.club_id)
    ElMessage.success(membership.join_status === 0 ? '申请已撤回' : '已退出社团')
    await loadMemberships()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  } finally {
    actionLoading.value = null
  }
}

function rejoin(membership) {
  router.push({
    name: 'club-join-application',
    params: { clubId: membership.club_id },
  })
}

onMounted(() => {
  loadMemberships()
  window.addEventListener('focus', refreshWhenVisible)
  document.addEventListener('visibilitychange', refreshWhenVisible)
})

onBeforeUnmount(() => {
  window.removeEventListener('focus', refreshWhenVisible)
  document.removeEventListener('visibilitychange', refreshWhenVisible)
})
</script>

<template>
  <div>
    <PageHeader
      eyebrow="PERSONAL CENTER"
      title="我的社团关系"
      description="集中管理加入申请、在册社团和退出记录。申请状态会随社团负责人处理而更新。"
    >
      <template #actions>
        <el-button
          :icon="Refresh"
          :loading="loading"
          @click="loadMemberships()"
        >
          刷新关系
        </el-button>
        <el-button type="primary" :icon="Plus" @click="router.push('/clubs')">
          发现更多社团
        </el-button>
      </template>
    </PageHeader>

    <section class="relation-summary">
      <button
        :class="{ active: filter === 'all' }"
        @click="filter = 'all'"
      >
        <span>全部关系</span>
        <strong>{{ memberships.length }}</strong>
      </button>
      <button
        :class="{ active: filter === '1' }"
        @click="filter = '1'"
      >
        <span>已加入</span>
        <strong>{{ counts.joined }}</strong>
      </button>
      <button
        :class="{ active: filter === '0' }"
        @click="filter = '0'"
      >
        <span>申请中</span>
        <strong>{{ counts.pending }}</strong>
      </button>
      <button
        :class="{ active: filter === '2' }"
        @click="filter = '2'"
      >
        <span>历史记录</span>
        <strong>{{ counts.exited }}</strong>
      </button>
    </section>

    <section v-loading="loading" class="membership-list">
      <article
        v-for="membership in filteredMemberships"
        :key="membership.member_id"
        class="membership-card"
      >
        <div
          class="membership-emblem"
          :style="{
            color: CATEGORY_META[membership.category]?.color,
            background: CATEGORY_META[membership.category]?.soft,
          }"
        >
          {{ CATEGORY_META[membership.category]?.icon || '社' }}
        </div>
        <div class="membership-copy">
          <span>{{ membership.category }} · 成立 {{ formatDate(membership.founded_date) }}</span>
          <h3>{{ membership.club_name }}</h3>
          <p>{{ membership.intro }}</p>
          <small>负责人 {{ membership.leader_name }}</small>
        </div>
        <div class="membership-actions">
          <div class="membership-status-row">
            <StatusTag :value="membership.join_status" kind="join" />
            <StatusTag
              v-if="membership.club_status !== 'active'"
              :value="membership.club_status"
              kind="club"
            />
          </div>
          <el-button
            v-if="membership.join_status === 0 && !isCancelled(membership)"
            size="small"
            plain
            :loading="actionLoading === membership.member_id"
            @click="exitClub(membership)"
          >
            撤回申请
          </el-button>
          <el-button
            v-else-if="
              membership.join_status === 1
              && membership.club_status === 'active'
              && !isManager(membership)
            "
            size="small"
            plain
            :loading="actionLoading === membership.member_id"
            @click="exitClub(membership)"
          >
            退出社团
          </el-button>
          <el-button
            v-else-if="
              membership.join_status === 2
              && membership.club_status === 'active'
              && !isManager(membership)
            "
            size="small"
            type="primary"
            @click="rejoin(membership)"
          >
            重新申请
          </el-button>
          <el-button
            v-else-if="isManager(membership) && membership.club_status === 'active'"
            size="small"
            type="primary"
            plain
            @click="router.push('/club/manage')"
          >
            进入社团管理
          </el-button>
          <button
            v-if="!isCancelled(membership)"
            class="text-button"
            @click="router.push('/clubs')"
          >
            查看社团 <el-icon><Right /></el-icon>
          </button>
          <span v-else class="membership-history-note">社团已注销，仅保留历史关系</span>
        </div>
      </article>
    </section>

    <EmptyState
      v-if="!loading && !filteredMemberships.length"
      title="暂无对应社团关系"
      description="可以前往社团广场浏览并提交加入申请。"
    >
      <el-button type="primary" @click="router.push('/clubs')">浏览社团广场</el-button>
    </EmptyState>
  </div>
</template>
