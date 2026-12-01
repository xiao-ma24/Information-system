<template>
  <div class="page">
    <!-- 本人信息 -->
    <el-card shadow="never" class="section person-card">
      <div class="person-row">
        <div class="avatar">{{ user.empName?.charAt(0) }}</div>
        <div class="person-info">
          <div class="person-name">{{ user.empName }}</div>
          <div class="person-meta">
            <el-tag size="small" type="info">{{ user.title || user.employeeTitle }}</el-tag>
            <span>工号 {{ user.empId }}</span>
            <span>{{ user.orgName || user.orgId }}</span>
            <el-tag size="small" :type="user.isManager ? 'warning' : 'success'">
              {{ user.roleName || (user.isManager ? '管理人员' : '教职工') }}
            </el-tag>
          </div>
        </div>
        <div class="person-summary">
          <div class="sum-item">
            <div class="sum-num">{{ summary.totalItems }}</div>
            <div class="sum-label">资产项</div>
          </div>
          <div class="sum-item warn">
            <div class="sum-num">{{ summary.officeFeeTotal }}</div>
            <div class="sum-label">用房应缴（元）</div>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 汇总卡片 -->
    <el-row :gutter="14" class="section">
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-name">办公工位</div>
          <div class="stat-num">{{ data.jobCount }} <span class="unit">个</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-name">办公用房</div>
          <div class="stat-num">{{ data.officeCount }} <span class="unit">间</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-name">周转住房</div>
          <div class="stat-num">{{ data.leaseCount }} <span class="unit">套</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card danger">
          <div class="stat-name">用房应缴</div>
          <div class="stat-num">{{ summary.officeFeeTotal }} <span class="unit">元</span></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 工位 -->
    <el-card shadow="never" class="section">
      <template #header>
        <span class="card-title">我的办公工位</span>
      </template>
      <el-table :data="data.jobs" size="small" border v-if="data.jobs?.length">
        <el-table-column prop="roomName" label="工位" min-width="120" />
        <el-table-column prop="buildingName" label="楼栋" min-width="120" />
        <el-table-column prop="floor" label="楼层" width="80" align="center" />
        <el-table-column prop="startDate" label="占用起始" width="120" />
      </el-table>
      <el-empty v-else description="暂无工位" :image-size="60" />
    </el-card>

    <!-- 办公用房 -->
    <el-card shadow="never" class="section">
      <template #header>
        <span class="card-title">我的办公用房</span>
      </template>
      <el-table :data="data.offices" size="small" border v-if="data.offices?.length">
        <el-table-column prop="roomName" label="房间" min-width="120" />
        <el-table-column prop="buildingName" label="楼栋" min-width="120" />
        <el-table-column prop="area" label="面积" width="90" align="right">
          <template #default="{ row }">{{ row.area }} ㎡</template>
        </el-table-column>
        <el-table-column label="超标面积" width="100" align="right">
          <template #default="{ row }">
            <span :class="{ danger: Number(row.excessArea) > 0 }">{{ row.excessArea }} ㎡</span>
          </template>
        </el-table-column>
        <el-table-column label="应缴金额" width="110" align="right">
          <template #default="{ row }">
            <strong v-if="Number(row.amount) > 0">{{ row.amount }} 元</strong>
            <span v-else class="muted">未超标</span>
          </template>
        </el-table-column>
        <el-table-column label="缴费状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.payStatus === '1' ? 'success' : 'danger'">
              {{ row.payStatusText }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else description="暂无办公用房" :image-size="60" />

      <div class="fee-tip" v-if="Number(summary.officeFeeTotal) > 0">
        <el-icon><WarningFilled /></el-icon>
        您在办公用房方面存在超标面积，需缴纳 {{ summary.officeFeeTotal }} 元，请及时到资产处办理缴费。
      </div>
    </el-card>

    <!-- 周转住房 -->
    <el-card shadow="never" class="section">
      <template #header>
        <span class="card-title">我的周转住房</span>
      </template>
      <el-table :data="data.leases" size="small" border v-if="data.leases?.length">
        <el-table-column prop="roomName" label="房源" min-width="120" />
        <el-table-column prop="buildingName" label="楼栋" min-width="130" />
        <el-table-column prop="area" label="面积" width="90" align="right">
          <template #default="{ row }">{{ row.area }} ㎡</template>
        </el-table-column>
        <el-table-column prop="checkInDate" label="入住日期" width="120" />
      </el-table>
      <el-empty v-else description="暂无周转住房" :image-size="60" />
    </el-card>

    <!-- 场地借用 -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="card-title">我的场地借用（近一年）</span>
          <el-button type="primary" size="small" @click="$router.push('/venue')">
            去申请借用
          </el-button>
        </div>
      </template>
      <el-table :data="data.borrows" size="small" border v-if="data.borrows?.length">
        <el-table-column prop="roomName" label="场地" min-width="130" />
        <el-table-column prop="borrowDate" label="借用日期" width="115" />
        <el-table-column label="时段" width="110">
          <template #default="{ row }">
            {{ row.timeStart?.slice(0, 5) }}-{{ row.timeEnd?.slice(0, 5) }}
          </template>
        </el-table-column>
        <el-table-column prop="purpose" label="用途" min-width="130" show-overflow-tooltip />
        <el-table-column label="审核状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small"
                    :type="row.auditStatus === '1' ? 'success' : row.auditStatus === '2' ? 'danger' : 'warning'">
              {{ row.auditStatusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="rejectReason" label="退回原因" min-width="150" show-overflow-tooltip />
      </el-table>
      <el-empty v-else description="近一年没有借用记录" :image-size="60" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { WarningFilled } from '@element-plus/icons-vue'
import { personalAssets } from '@/api/asset'
import { USER_KEY } from '@/api/request'

const data = ref({ jobs: [], offices: [], leases: [], borrows: [] })

const user = computed(() => {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || '{}')
  } catch {
    return {}
  }
})

const summary = computed(() => data.value.summary || {})
const summaryTotal = computed(() => summary.value.totalItems || 0)

async function load() {
  if (!user.value.empId) return
  const res = await personalAssets(user.value.empId)
  data.value = res.data || data.value
}

onMounted(load)
</script>

<style scoped>
.page { padding: 4px; }
.section { margin-bottom: 14px; }

.card-title { font-weight: 600; font-size: 15px; }
.card-head { display: flex; justify-content: space-between; align-items: center; }

/* 人员卡片 */
.person-card :deep(.el-card__body) { padding: 18px 22px; }
.person-row { display: flex; align-items: center; gap: 18px; }
.avatar {
  width: 56px; height: 56px; border-radius: 50%;
  background: linear-gradient(135deg, #409eff, #66b1ff);
  color: #fff; font-size: 24px; font-weight: 600;
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0;
}
.person-info { flex: 1; }
.person-name { font-size: 19px; font-weight: 600; margin-bottom: 6px; }
.person-meta {
  display: flex; align-items: center; gap: 12px;
  font-size: 12px; color: #606266; flex-wrap: wrap;
}
.person-summary { display: flex; gap: 28px; }
.sum-item { text-align: center; }
.sum-num { font-size: 24px; font-weight: 600; color: #409eff; }
.sum-item.warn .sum-num { color: #e6a23c; }
.sum-label { font-size: 12px; color: #909399; margin-top: 2px; }

/* 统计卡片 */
.stat-card { text-align: center; }
.stat-card :deep(.el-card__body) { padding: 16px 12px; }
.stat-card.danger .stat-num { color: #f56c6c; }
.stat-name { font-size: 13px; color: #909399; margin-bottom: 8px; }
.stat-num { font-size: 24px; font-weight: 600; color: #303133; }
.stat-num .unit { font-size: 13px; color: #909399; font-weight: normal; }

/* 缴费提示 */
.fee-tip {
  display: flex; align-items: center; gap: 7px;
  margin-top: 12px; padding: 11px 15px;
  background: #fef0f0; border: 1px solid #fbc4c4;
  border-radius: 8px; font-size: 13px; color: #f56c6c;
}

.danger { color: #f56c6c; font-weight: 600; }
.muted { color: #c0c4cc; font-size: 12px; }
</style>