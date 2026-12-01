<template>
  <div class="page">
    <!-- 统计卡片：内容随身份变化 -->
    <el-row :gutter="16">
      <el-col v-for="c in cards" :key="c.label" :xs="12" :sm="12" :md="6">
        <component :is="c.to ? RouterLink : 'div'" :to="c.to"
                   class="stat" :class="{ 'stat-link': c.to }" :style="{ borderTopColor: c.color }">
          <div class="stat-label">{{ c.label }}</div>
          <div class="stat-value num-strong" :style="{ color: c.color }">{{ c.value }}</div>
          <div class="stat-hint muted">{{ c.hint }}</div>
        </component>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <!-- 工单列表 -->
      <el-col :md="isInternal ? 15 : 24" :xs="24">
        <div class="panel">
          <h3 class="panel-title">
            <el-icon><Tools /></el-icon> {{ listTitle }}
            <span class="spacer"></span>
            <el-link type="primary" @click="router.push('/repair')">查看全部</el-link>
          </h3>
          <el-table :data="recent" size="small" v-loading="loading" style="width: 100%"
                    empty-text="暂无数据">
            <el-table-column prop="order_no" label="单号" width="160" />
            <el-table-column v-if="!isSelfOnly" prop="reporter_name" label="报修人" width="90" />
            <el-table-column prop="location" label="报修地点" min-width="120" show-overflow-tooltip />
            <el-table-column prop="fault_type" label="故障类型" width="90" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <StatusTag :value="row.repair_status" :map="REPAIR_STATUS" />
              </template>
            </el-table-column>
            <el-table-column label="报修时间" width="130">
              <template #default="{ row }">{{ formatDateTime(row.reported_at) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>

      <!-- 库存预警：只有后勤内部人员可见 -->
      <el-col v-if="isInternal" :md="9" :xs="24">
        <div class="panel">
          <h3 class="panel-title">
            <el-icon><Box /></el-icon> 消耗品库存预警
            <el-tag v-if="lowStock.length" type="danger" size="small" effect="plain">
              {{ lowStock.length }} 项
            </el-tag>
          </h3>
          <el-empty v-if="!lowStock.length" description="库存充足，无需补货" :image-size="70" />
          <div v-for="item in lowStock" :key="item.consumable_id" class="stock-item">
            <div class="stock-name">
              <span>{{ item.item_name }}</span>
              <span class="muted">{{ item.spec || '' }}</span>
            </div>
            <div class="stock-num">
              <span class="num-strong danger">{{ formatNumber(item.stock_qty) }}</span>
              <span class="muted"> / 安全 {{ formatNumber(item.safety_stock) }}{{ item.unit }}</span>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 快捷入口：按角色过滤 -->
    <div class="panel">
      <h3 class="panel-title"><el-icon><Grid /></el-icon> 快捷入口</h3>
      <div class="quick">
        <RouterLink v-for="q in quickLinks" :key="q.path" class="quick-item" :to="q.path">
          <el-icon :size="20"><component :is="q.icon" /></el-icon>
          <span>{{ q.title }}</span>
        </RouterLink>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { menuFor } from '../router'
import { ElMessage } from 'element-plus'
import StatusTag from '../components/StatusTag.vue'
import { authApi, metaApi, repairApi, requisitionApi } from '../api'
import { INTERNAL_ROLES, REPAIR_STATUS } from '../utils/dict'
import { formatDateTime, formatNumber } from '../utils/format'
import { session } from '../utils/session'

const router = useRouter()
const loading = ref(false)
const recent = ref([])
const repairStats = ref([])
const reqStats = ref([])
const consumables = ref([])
const profile = ref(null)

// ---------------- 身份 ----------------
const role = computed(() => session.user?.role)
/** 学生 / 教职工：只看本人 */
const isSelfOnly = computed(() => ['学生', '教职工'].includes(role.value))
/** 后勤内部人员：多看到库存、排班等内部信息 */
const isInternal = computed(() => INTERNAL_ROLES.includes(role.value))
/** 管理部门：能看全校申领统计 */
const isAdmin = computed(() => ['部门管理员', '系统管理员'].includes(role.value))

const listTitle = computed(() => (isSelfOnly.value ? '我的报修工单' : '最近报修工单'))

/** 快捷入口只展示当前角色能进的页面 */
const quickLinks = computed(() => menuFor(session.user)
  .filter(({ path }) => path !== '/' && path !== '/profile'))

// ---------------- 统计 ----------------
function countOf(stats, key, value) {
  const row = stats.find((s) => Number(s[key]) === value)
  return row ? Number(row.cnt) : 0
}

const stats = computed(() => profile.value?.stats || {})

const cards = computed(() => {
  const pending = countOf(repairStats.value, 'repair_status', 0)
  const doing = countOf(repairStats.value, 'repair_status', 1)
  const done = countOf(repairStats.value, 'repair_status', 2)

  if (isSelfOnly.value) {
    return [
      { label: '我的待处理', value: pending, hint: '等待后勤受理', color: '#e6a23c' },
      { label: '处理中', value: doing, hint: '维修班组已接单', color: '#409eff' },
      { label: '已完成', value: done, hint: '累计完成', color: '#67c23a' },
      { label: '待缴账单', value: stats.value.myUnpaidBillCount ?? 0, hint: '查看我的账单', color: '#f56c6c', to: '/my-bills' }
    ]
  }

  if (isAdmin.value) {
    return [
      { label: '待受理工单', value: pending, hint: '需要派发处理人', color: '#e6a23c' },
      { label: '处理中工单', value: doing, hint: '维修班组进行中', color: '#409eff' },
      { label: '已完成工单', value: done, hint: '累计完成', color: '#67c23a' },
      {
        label: '待审批申领',
        value: countOf(reqStats.value, 'requisition_status', 0),
        hint: '等待单位负责人审批',
        color: '#f56c6c'
      }
    ]
  }

  // 后勤员工：本部门情况 + 自己的排班
  return [
    { label: '本部门待受理', value: pending, hint: '尚未派发', color: '#e6a23c' },
    { label: '本部门处理中', value: doing, hint: '班组进行中', color: '#409eff' },
    { label: '本部门已完成', value: done, hint: '累计完成', color: '#67c23a' },
    { label: '我的排班', value: stats.value.myScheduleCount ?? 0, hint: '累计排班记录', color: '#909399' }
  ]
})

const lowStock = computed(() =>
  consumables.value.filter((c) => Number(c.stock_qty) < Number(c.safety_stock))
)

/**
 * 按身份分别请求，且用 allSettled：
 * 某个接口失败（比如角色无权访问）不会拖垮整页。
 */
async function load() {
  loading.value = true
  const tasks = [
    repairApi.statistics().then((v) => (repairStats.value = v || [])),
    repairApi.list({ page: 1, size: 5 }).then((v) => (recent.value = v?.list || [])),
    authApi.profile().then((v) => (profile.value = v))
  ]
  if (isInternal.value) {
    tasks.push(metaApi.consumables().then((v) => (consumables.value = v || [])))
  }
  if (isAdmin.value) {
    tasks.push(requisitionApi.statistics().then((v) => (reqStats.value = v || [])))
  }

  const results = await Promise.allSettled(tasks)
  const failed = results.filter((r) => r.status === 'rejected')
  if (failed.length) {
    ElMessage.warning(`有 ${failed.length} 项数据加载失败：${failed[0].reason?.message || ''}`)
  }
  loading.value = false
}

onMounted(load)
</script>

<style scoped>
.stat {
  background: #fff;
  border-radius: 8px;
  border-top: 3px solid #409eff;
  box-shadow: var(--lg-shadow);
  padding: 16px;
  margin-bottom: 16px;
}

.stat-link {
  display: block;
  color: inherit;
  text-decoration: none;
}

.stat-link:hover {
  background: #f6faff;
}

.stat-label {
  color: #606266;
  font-size: 13px;
}

.stat-value {
  font-size: 30px;
  line-height: 1.2;
  margin: 6px 0 2px;
}

.stat-hint {
  font-size: 12px;
}

.spacer {
  flex: 1;
}

.stock-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 0;
  border-bottom: 1px dashed #ebeef5;
  font-size: 13px;
}

.stock-item:last-child {
  border-bottom: none;
}

.stock-name {
  display: flex;
  gap: 6px;
  align-items: baseline;
}

.stock-name .muted {
  font-size: 12px;
}

.danger {
  color: #f56c6c;
}

.quick {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
}

.quick-item {
  width: 150px;
  padding: 16px;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  display: flex;
  align-items: center;
  gap: 10px;
  color: inherit;
  text-decoration: none;
  transition: all 0.2s;
  font-size: 14px;
}

.quick-item:hover {
  border-color: #409eff;
  color: #409eff;
  transform: translateY(-2px);
}
</style>
