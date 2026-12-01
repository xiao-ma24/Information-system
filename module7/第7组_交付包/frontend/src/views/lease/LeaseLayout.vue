<template>
  <div class="lease-layout">
    <!-- 顶部工具条：与其他模块风格一致的卡片 -->
    <el-card shadow="never" class="lease-toolbar">
      <div class="toolbar-row">
        <div class="toolbar-left">
          <span class="page-title">周转住房管理</span>
          <el-divider direction="vertical" />
          <span class="page-sub">USTB · TURNOVER HOUSING</span>
        </div>

        <div class="toolbar-right">
          <!-- 功能下拉框 -->
          <span class="func-label">功能导航</span>
          <el-select
            v-model="currentPath"
            class="func-select"
            size="default"
            @change="goPage"
          >
            <el-option
              v-for="item in navItems"
              :key="item.path"
              :value="item.path"
              :label="item.label"
            >
              <div class="opt-row">
                <el-icon class="opt-icon"><component :is="item.icon" /></el-icon>
                <span class="opt-label">{{ item.label }}</span>
                <el-tag
                  v-if="item.badge"
                  type="danger"
                  size="small"
                  effect="dark"
                  round
                  class="opt-badge"
                >{{ item.badge }}</el-tag>
              </div>
            </el-option>
          </el-select>

          <el-button :icon="Refresh" size="default" @click="reload">刷新</el-button>
        </div>
      </div>

      <!-- 快捷入口 -->
      <div class="quick-row">
        <span class="quick-label">快捷操作：</span>
        <el-button link type="primary" size="small" @click="goPage('/lease/allocation')">
          <el-icon><Guide /></el-icon>住房分配
        </el-button>
        <el-button link type="primary" size="small" @click="goPage('/lease/rent')">
          <el-icon><TrendCharts /></el-icon>年度租金核算
        </el-button>
        <el-button link type="warning" size="small" @click="goPage('/lease/checkout')">
          <el-icon><SwitchButton /></el-icon>退租办理
        </el-button>
        <el-button link type="info" size="small" @click="goPage('/lease/bills')">
          <el-icon><Tickets /></el-icon>租金账单
        </el-button>
      </div>
    </el-card>

    <!-- 内容区 -->
    <div class="lease-content lease-scope">
      <router-view v-slot="{ Component }">
        <transition name="fade" mode="out-in">
          <component :is="Component" :key="route.path" />
        </transition>
      </router-view>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Odometer, OfficeBuilding, Money, UserFilled,
  Guide, Document, TrendCharts, Tickets, SwitchButton, Refresh
} from '@element-plus/icons-vue'
import { getOverview } from '@/api/lease'
import './lease-global.css'

const route = useRoute()
const router = useRouter()
const currentPath = ref(route.path)
const overview = ref({ warnings: [], pendingTalents: [], waitlist: [] })

const navItems = computed(() => [
  { path: '/lease/dashboard', label: '管理工作台', icon: Odometer },
  { path: '/lease/spaces', label: '房源台账', icon: OfficeBuilding },
  { path: '/lease/pricing', label: '房屋计价', icon: Money },
  {
    path: '/lease/talent',
    label: '人才资格核验',
    icon: UserFilled,
    badge: overview.value.pendingTalents?.length || overview.value.stats?.pendingTalent || null
  },
  { path: '/lease/allocation', label: '住房分配登记', icon: Guide },
  { path: '/lease/leases', label: '租约与合同', icon: Document },
  {
    path: '/lease/rent',
    label: '租金核算与预警',
    icon: TrendCharts,
    badge: overview.value.warnings?.length || overview.value.stats?.warningCount || null
  },
  { path: '/lease/bills', label: '租金账单', icon: Tickets },
  { path: '/lease/checkout', label: '退租办理', icon: SwitchButton }
])

function goPage(path) {
  if (path && path !== route.path) {
    router.push(path)
  }
}

// 路由变化时同步下拉框选中值
watch(() => route.path, (p) => {
  currentPath.value = p
})

// 刷新：重新请求概览并重载当前页
const pageKey = ref(0)
function reload() {
  loadOverview()
  router.replace({ query: { _t: Date.now() } })
}

async function loadOverview() {
  try {
    const data = await getOverview()
    overview.value = data || overview.value
  } catch (e) {
    // 概览失败不影响导航
  }
}

onMounted(loadOverview)
</script>

<style scoped>
.lease-layout {
  padding: 4px;
}

/* 顶部工具条 */
.lease-toolbar {
  margin-bottom: 14px;
}

.lease-toolbar :deep(.el-card__body) {
  padding: 14px 18px 10px;
}

.toolbar-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

.toolbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.page-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.page-sub {
  font-size: 11px;
  color: #c0c4cc;
  letter-spacing: 0.5px;
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.func-label {
  font-size: 13px;
  color: #606266;
}

.func-select {
  width: 240px;
}

.opt-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.opt-icon {
  font-size: 15px;
  color: #909399;
}

.opt-label {
  flex: 1;
  font-size: 13px;
}

.opt-badge {
  margin-left: auto;
}

/* 快捷入口 */
.quick-row {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px dashed #ebeef5;
}

.quick-label {
  font-size: 12px;
  color: #909399;
}

/* 内容区 */
.lease-content {
  min-width: 0;
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.16s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>