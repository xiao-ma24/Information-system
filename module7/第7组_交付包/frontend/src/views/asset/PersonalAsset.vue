<template>
  <div class="page">
    <!-- ============ 查询区 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">个人资产视图</span>
          <span class="sub">按工号汇总全校范围内该教职工占用的全部空间资源</span>
        </div>
      </template>

      <div class="query-row">
        <el-select v-model="empId" filterable placeholder="选择教职工" size="large"
                   style="width: 320px" @change="load">
          <el-option v-for="e in employees" :key="e.empId"
                     :label="`${e.empName}（${e.employeeTitle}）${e.empId}`"
                     :value="e.empId" />
        </el-select>
        <span class="hint">选择人员后自动查询，无需点按钮</span>
      </div>
    </el-card>

    <template v-if="data">
      <!-- ============ 人员卡片 ============ -->
      <el-card shadow="never" class="section person-card">
        <div class="person-row">
          <div class="avatar">{{ data.person.empName?.charAt(0) }}</div>
          <div class="person-info">
            <div class="person-name">{{ data.person.empName }}</div>
            <div class="person-meta">
              <el-tag size="small" type="info">{{ data.person.employeeTitle }}</el-tag>
              <span>工号 {{ data.person.empId }}</span>
              <span>部门 {{ data.person.orgId }}</span>
              <el-tag size="small" :type="data.person.employeeStatus === '1' ? 'success' : 'danger'">
                {{ data.person.employeeStatus === '1' ? '在职' : '离职' }}
              </el-tag>
            </div>
          </div>
          <div class="person-summary">
            <div class="sum-item">
              <div class="sum-num">{{ data.summary.totalItems }}</div>
              <div class="sum-label">资产项</div>
            </div>
            <div class="sum-item warn">
              <div class="sum-num">{{ data.summary.officeFeeTotal }}</div>
              <div class="sum-label">用房应缴（元）</div>
            </div>
          </div>
        </div>
      </el-card>

      <!-- ============ 四分区 ============ -->
      <el-row :gutter="14">
        <!-- 工位 -->
        <el-col :xs="24" :lg="12">
          <el-card shadow="never" class="section zone">
            <template #header>
              <div class="zone-head">
                <span class="zone-title">
                  <span class="dot job"></span>办公工位
                </span>
                <el-tag size="small" type="primary">{{ data.jobCount }} 个</el-tag>
              </div>
            </template>
            <el-table :data="data.jobs" size="small" border v-if="data.jobs.length">
              <el-table-column prop="roomName" label="工位" min-width="110" />
              <el-table-column prop="buildingName" label="楼栋" min-width="110" />
              <el-table-column prop="floor" label="层" width="50" align="center" />
              <el-table-column prop="startDate" label="起始日期" width="105" />
            </el-table>
            <el-empty v-else description="未占用工位" :image-size="50" />
            <div class="zone-note">工位允许一人多个，不计费</div>
          </el-card>
        </el-col>

        <!-- 办公用房 -->
        <el-col :xs="24" :lg="12">
          <el-card shadow="never" class="section zone">
            <template #header>
              <div class="zone-head">
                <span class="zone-title">
                  <span class="dot office"></span>办公用房
                </span>
                <el-tag size="small" type="warning">{{ data.officeCount }} 间</el-tag>
              </div>
            </template>
            <el-table :data="data.offices" size="small" border v-if="data.offices.length">
              <el-table-column prop="roomName" label="房间" min-width="105" />
              <el-table-column prop="buildingName" label="楼栋" min-width="105" />
              <el-table-column prop="area" label="面积" width="75" align="right">
                <template #default="{ row }">{{ row.area }} ㎡</template>
              </el-table-column>
              <el-table-column label="超标" width="80" align="right">
                <template #default="{ row }">
                  <span :class="{ danger: Number(row.excessArea) > 0 }">
                    {{ row.excessArea }} ㎡
                  </span>
                </template>
              </el-table-column>
              <el-table-column label="应缴" width="95" align="right">
                <template #default="{ row }">
                  <strong v-if="Number(row.amount) > 0">{{ row.amount }} 元</strong>
                  <span v-else class="muted">未超标</span>
                </template>
              </el-table-column>
            </el-table>
            <el-empty v-else description="未占用办公用房" :image-size="50" />
            <div class="zone-note">用房一人一间，超出应配面积按单价计费</div>
          </el-card>
        </el-col>

        <!-- 周转住房 -->
        <el-col :xs="24" :lg="12">
          <el-card shadow="never" class="section zone">
            <template #header>
              <div class="zone-head">
                <span class="zone-title">
                  <span class="dot lease"></span>周转住房
                </span>
                <el-tag size="small" type="success">{{ data.leaseCount }} 套</el-tag>
              </div>
            </template>
            <el-table :data="data.leases" size="small" border v-if="data.leases.length">
              <el-table-column prop="roomName" label="房源" min-width="105" />
              <el-table-column prop="buildingName" label="楼栋" min-width="120" />
              <el-table-column prop="area" label="面积" width="75" align="right">
                <template #default="{ row }">{{ row.area }} ㎡</template>
              </el-table-column>
              <el-table-column prop="checkInDate" label="入住日期" width="105" />
            </el-table>
            <el-empty v-else description="未租住周转住房" :image-size="50" />
            <div class="zone-note">周转住房由组内另一位同学开发，此处只读</div>
          </el-card>
        </el-col>

        <!-- 教学场地借用 -->
        <el-col :xs="24" :lg="12">
          <el-card shadow="never" class="section zone">
            <template #header>
              <div class="zone-head">
                <span class="zone-title">
                  <span class="dot venue"></span>教学场地借用
                </span>
                <el-tag size="small" type="danger">{{ data.borrowCount }} 次</el-tag>
              </div>
            </template>
            <el-table :data="data.borrows" size="small" border v-if="data.borrows.length">
              <el-table-column prop="roomName" label="场地" min-width="105" />
              <el-table-column prop="borrowDate" label="日期" width="100" />
              <el-table-column label="时段" width="105">
                <template #default="{ row }">
                  {{ row.timeStart?.slice(0, 5) }}-{{ row.timeEnd?.slice(0, 5) }}
                </template>
              </el-table-column>
              <el-table-column prop="auditStatusText" label="状态" width="85" align="center">
                <template #default="{ row }">
                  <el-tag size="small"
                          :type="row.auditStatus === '1' ? 'success' : row.auditStatus === '2' ? 'danger' : 'warning'">
                    {{ row.auditStatusText }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
            <el-empty v-else description="近一年无场地借用" :image-size="50" />
            <div class="zone-note">仅显示近一年的借用记录</div>
          </el-card>
        </el-col>
      </el-row>
    </template>

    <el-empty v-else description="请选择一位教职工查看其资产占用情况" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { personalAssets } from '@/api/asset'
import { listEmployees } from '@/api/person'

const empId = ref('')
const data = ref(null)
const employees = ref([])

async function loadEmployees() {
  const res = await listEmployees()
  employees.value = res.data || []
}

async function load() {
  if (!empId.value) {
    data.value = null
    return
  }
  try {
    const res = await personalAssets(empId.value)
    data.value = res.data || null
  } catch (e) {
    data.value = null
  }
}

onMounted(async () => {
  await loadEmployees()
  // 默认选中第一个人，打开页面就有内容
  if (employees.value.length) {
    empId.value = employees.value[0].empId
    load()
  }
})
</script>

<style scoped>
.page { padding: 4px; }
.section { margin-bottom: 14px; }

.card-head { display: flex; align-items: baseline; gap: 12px; }
.title { font-weight: 600; font-size: 15px; }
.sub { font-size: 12px; color: #909399; }

.query-row { display: flex; align-items: center; gap: 14px; }
.hint { font-size: 12px; color: #909399; }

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
  font-size: 12px; color: #606266;
}
.person-summary { display: flex; gap: 28px; }
.sum-item { text-align: center; }
.sum-num { font-size: 24px; font-weight: 600; color: #409eff; }
.sum-item.warn .sum-num { color: #e6a23c; }
.sum-label { font-size: 12px; color: #909399; margin-top: 2px; }

/* 分区 */
.zone :deep(.el-card__body) { padding: 12px 14px; }
.zone-head { display: flex; justify-content: space-between; align-items: center; }
.zone-title { font-weight: 600; font-size: 14px; display: flex; align-items: center; gap: 7px; }
.dot { width: 8px; height: 8px; border-radius: 50%; display: inline-block; }
.dot.job { background: #409eff; }
.dot.office { background: #e6a23c; }
.dot.lease { background: #67c23a; }
.dot.venue { background: #f56c6c; }
.zone-note {
  margin-top: 10px; font-size: 11px; color: #c0c4cc;
  border-top: 1px dashed #ebeef5; padding-top: 8px;
}

.danger { color: #f56c6c; font-weight: 600; }
.muted { color: #c0c4cc; font-size: 12px; }
</style>