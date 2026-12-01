<template>
  <div class="page">
    <!-- ============ 概览 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">办公场地概览</span>
          <el-button size="small" :icon="Refresh" @click="loadAll">刷新</el-button>
        </div>
      </template>

      <div class="stat-bar">
        <div v-for="s in stats" :key="s.type" class="stat-item"
             :class="{ active: activeType === s.type }"
             @click="filterByType(s.type)">
          <div class="stat-name">{{ s.typeName }}</div>
          <div class="stat-num">
            <span class="big">{{ s.total }}</span>
            <span class="cap">已用 {{ s.used }} / 空闲 {{ s.free }}</span>
          </div>
          <el-progress :percentage="s.usageRate" :stroke-width="4"
                       :show-text="false" style="margin-top:6px" />
          <div class="rate">使用率 {{ s.usageRate }}%</div>
        </div>
        <div class="stat-item reset" :class="{ active: activeType === '' }"
             @click="filterByType('')">
          <div class="stat-name">全部</div>
          <div class="stat-num">
            <span class="big">{{ totalAll }}</span>
            <span class="cap">已用 {{ usedAll }}</span>
          </div>
        </div>
      </div>
    </el-card>

    <!-- ============ 空间列表 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">空间台账</span>
          <div class="filters">
            <el-select v-model="spaceQuery.orgId" placeholder="全部二级单位" clearable
                       filterable size="small" style="width: 200px" @change="reloadSpaces">
              <el-option v-for="c in colleges" :key="c.orgId"
                         :label="c.orgName" :value="c.orgId" />
            </el-select>
            <el-select v-model="spaceQuery.buildingId" placeholder="全部楼栋" clearable
                       size="small" style="width: 150px" @change="reloadSpaces">
              <el-option v-for="b in buildings" :key="b.buildingId"
                         :label="`${b.buildingName}（用房${b.roomCount}/工位${b.workstationCount}）`"
                         :value="b.buildingId" />
            </el-select>
            <el-select v-model="spaceQuery.status" placeholder="全部状态" clearable
                       size="small" style="width: 110px" @change="reloadSpaces">
              <el-option label="空闲" value="01" />
              <el-option label="占用" value="02" />
            </el-select>
            <el-input v-model="spaceQuery.keyword" placeholder="搜索名称/编码" clearable
                      size="small" style="width: 180px" @keyup.enter="reloadSpaces" />
            <el-button size="small" type="primary" @click="reloadSpaces">查询</el-button>
          </div>
        </div>
      </template>

      <el-table :data="spaces" v-loading="spaceLoading" stripe border size="small">
        <el-table-column prop="roomName" label="空间名称" min-width="130" />
        <el-table-column prop="buildingName" label="楼栋" width="110" />
        <el-table-column prop="floor" label="层" width="55" align="center" />
        <el-table-column prop="typeName" label="类型" width="90" align="center" />
        <el-table-column label="面积" width="90" align="center">
          <template #default="{ row }">
            {{ row.area ? row.area + ' ㎡' : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <el-tag :type="row.occupied ? 'warning' : 'success'" size="small">
              {{ row.occupied ? '占用' : '空闲' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="使用人" width="110">
          <template #default="{ row }">
            <span v-if="row.occupied">{{ row.empName }}（{{ row.empTitle }}）</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center">
          <template #default="{ row }">
            <el-button v-if="!row.occupied" link type="primary" size="small"
                       @click="openAssign(row)">分配</el-button>
            <template v-else>
              <el-button link type="warning" size="small"
                         @click="doRelease(row)">释放</el-button>
              <el-button link type="primary" size="small"
                         @click="openTransfer(row)">变更</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="spaceQuery.pageNum"
        v-model:page-size="spaceQuery.pageSize"
        :total="spaceTotal"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        size="small"
        style="margin-top: 12px; justify-content: flex-end"
        @current-change="loadSpaces"
        @size-change="reloadSpaces"
      />
    </el-card>

    <!-- ============ 超标计费 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">
            超标计费
            <el-tag size="small" type="info" style="margin-left:8px">
              单价 {{ price }} 元/㎡·年
            </el-tag>
          </span>
          <div class="filters">
            <el-select v-model="feeQuery.payStatus" placeholder="全部缴费状态" clearable
                       size="small" style="width: 130px" @change="reloadFees">
              <el-option label="未缴" value="0" />
              <el-option label="已缴" value="1" />
            </el-select>
            <el-input v-model="feeQuery.keyword" placeholder="搜索姓名/房间" clearable
                      size="small" style="width: 160px" @keyup.enter="reloadFees" />
            <el-button size="small" @click="openStandard">面积标准</el-button>
            <el-button size="small" type="warning" :loading="batching"
                       @click="doBatchCalc">年度批量计算</el-button>
          </div>
        </div>
      </template>

      <!-- 按职称汇总 -->
      <div class="fee-summary" v-if="feeStats.length">
        <span class="fs-label">按职称汇总：</span>
        <el-tag v-for="f in feeStats" :key="f.title" type="warning" effect="plain"
                size="small" class="fs-tag">
          {{ f.title }} {{ f.count }}张 / {{ f.amount }}元
        </el-tag>
      </div>

      <el-table :data="fees" v-loading="feeLoading" stripe border size="small">
        <el-table-column prop="feeId" label="单号" width="70" />
        <el-table-column prop="empName" label="姓名" width="90" />
        <el-table-column prop="titleAtTime" label="职称" width="80" />
        <el-table-column prop="roomName" label="房间" min-width="110" />
        <el-table-column label="实际/应配" width="110" align="center">
          <template #default="{ row }">
            {{ row.actualArea }} / {{ row.requiredArea }}
          </template>
        </el-table-column>
        <el-table-column label="超标面积" width="95" align="center">
          <template #default="{ row }">
            <span :class="{ danger: Number(row.excessArea) > 0 }">
              {{ row.excessArea }} ㎡
            </span>
          </template>
        </el-table-column>
        <el-table-column label="应缴金额" width="110" align="right">
          <template #default="{ row }">
            <strong>{{ row.amount }}</strong> 元
          </template>
        </el-table-column>
        <el-table-column prop="feeYear" label="年度" width="70" align="center" />
        <el-table-column label="缴费" width="85" align="center">
          <template #default="{ row }">
            <el-tag :type="row.payStatus === '1' ? 'success' : 'danger'" size="small">
              {{ row.payStatusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ row }">
            <el-button v-if="row.payStatus !== '1'" link type="primary" size="small"
                       @click="doPay(row)">登记缴费</el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="feeQuery.pageNum"
        v-model:page-size="feeQuery.pageSize"
        :total="feeTotal"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        size="small"
        style="margin-top: 12px; justify-content: flex-end"
        @current-change="loadFees"
        @size-change="reloadFees"
      />
    </el-card>

    <!-- ============ 分配弹窗 ============ -->
    <el-dialog v-model="assignVisible" title="分配空间" width="520px" destroy-on-close>
      <el-form :model="assignForm" label-width="90px">
        <el-form-item label="空间">
          <el-input :model-value="assignForm.roomName" disabled />
        </el-form-item>
        <el-form-item label="类型">
          <el-input :model-value="assignForm.typeName" disabled />
        </el-form-item>
        <el-form-item label="分配给">
          <el-select v-model="assignForm.empId" filterable placeholder="选择人员"
                     style="width: 100%">
            <el-option v-for="e in employees" :key="e.empId"
                       :label="`${e.empName}（${e.employeeTitle}）${e.empId}`"
                       :value="e.empId" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="scopeHint" label=" ">
          <el-alert :type="scopeHint.type" :title="scopeHint.text" :closable="false" show-icon />
        </el-form-item>
        <el-form-item v-if="assignCheck" label=" ">
          <SelfCheckResult :result="assignCheck" style="width:100%" />
        </el-form-item>
        <el-form-item label="起始日期">
          <el-date-picker v-model="assignForm.startDate" type="date"
                          value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doAssign">确认分配</el-button>
      </template>
    </el-dialog>

    <!-- ============ 变更弹窗 ============ -->
    <el-dialog v-model="transferVisible" title="变更空间" width="520px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="原空间">
          <el-input :model-value="transferForm.roomName" disabled />
        </el-form-item>
        <el-form-item label="使用人">
          <el-input :model-value="transferForm.empName" disabled />
        </el-form-item>
        <el-form-item label="新空间">
          <el-select v-model="transferForm.newRoomId" filterable placeholder="选择空闲空间"
                     style="width: 100%">
            <el-option v-for="r in freeSpaces" :key="r.roomId"
                       :label="`${r.roomName}（${r.buildingName}）${r.area ? ' ' + r.area + '㎡' : ''}`"
                       :value="r.roomId" />
          </el-select>
        </el-form-item>
        <el-form-item label="变更日期">
          <el-date-picker v-model="transferForm.changeDate" type="date"
                          value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="transferVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doTransfer">确认变更</el-button>
      </template>
    </el-dialog>

    <!-- ============ 面积标准弹窗 ============ -->
    <el-dialog v-model="standardVisible" title="办公面积标准" width="620px">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px">
        超标面积 = max(实际面积 − 应配面积, 0)；应缴金额 = 超标面积 × 单价
      </el-alert>
      <el-table :data="standards" border size="small">
        <el-table-column prop="standardTitle" label="职称" width="110" />
        <el-table-column prop="requiredArea" label="应配面积（㎡）" width="140" align="center" />
        <el-table-column prop="validFrom" label="生效日期" width="120" />
        <el-table-column prop="remark" label="备注" min-width="140" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { roomScope, listColleges } from '@/api/org'
import { checkAssign } from '@/api/selfcheck'
import SelfCheckResult from '@/components/SelfCheckResult.vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import {
  pageSpaces, listBuildings, officeStat,
  assign, release, transfer,
  listStandards, pageFees, batchCalc, payFee, feeStat, unitPrice
} from '@/api/office'
import { listEmployees } from '@/api/person'

// ---------------- 概览 ----------------
const stats = ref([])
const buildings = ref([])
const activeType = ref('')
const price = ref(120)

const totalAll = computed(() => stats.value.reduce((s, x) => s + x.total, 0))
const usedAll = computed(() => stats.value.reduce((s, x) => s + x.used, 0))

async function loadStats() {
  try {
    const res = await officeStat()
    stats.value = res.data || []
  } catch (e) { /* 拦截器已提示 */ }
}

async function loadBuildingList() {
  const res = await listBuildings()
  buildings.value = res.data || []
}

async function loadPrice() {
  try {
    const res = await unitPrice()
    price.value = res.data
  } catch (e) { /* 忽略 */ }
}

function filterByType(t) {
  activeType.value = t
  reloadSpaces()
}

// ---------------- 空间列表 ----------------
const spaces = ref([])
const spaceTotal = ref(0)
const spaceLoading = ref(false)

const spaceQuery = reactive({
  buildingId: '', status: '', keyword: '', orgId: '',
  pageNum: 1, pageSize: 20
})

/** 二级单位列表 */
const colleges = ref([])

async function loadSpaces() {
  spaceLoading.value = true
  try {
    const params = { pageNum: spaceQuery.pageNum, pageSize: spaceQuery.pageSize }
    if (activeType.value) params.roomType = activeType.value
    if (spaceQuery.buildingId) params.buildingId = spaceQuery.buildingId
    if (spaceQuery.status) params.status = spaceQuery.status
    if (spaceQuery.orgId) params.orgId = spaceQuery.orgId
    if (spaceQuery.keyword) params.keyword = spaceQuery.keyword

    const res = await pageSpaces(params)
    spaces.value = res.data?.records || []
    spaceTotal.value = res.data?.total || 0
  } catch (e) {
    spaces.value = []
  } finally {
    spaceLoading.value = false
  }
}

function reloadSpaces() {
  spaceQuery.pageNum = 1
  loadSpaces()
}

// ---------------- 分配 ----------------
const assignVisible = ref(false)
const scopeHint = ref(null)
const assignCheck = ref(null)

/** 分配自审查 */
async function runAssignCheck() {
  if (!assignForm.value.roomId || !assignForm.value.empId) {
    assignCheck.value = null
    return
  }
  try {
    const res = await checkAssign('office', {
      roomId: assignForm.value.roomId,
      empId: assignForm.value.empId
    })
    assignCheck.value = res.data
  } catch (e) {
    assignCheck.value = null
  }
}


const submitting = ref(false)
const employees = ref([])
let allEmployees = []   // 全量人员缓存
const assignForm = reactive({
  roomId: '', roomName: '', typeName: '', roomType: '',
  empId: '', startDate: new Date().toISOString().slice(0, 10)
})

// 选了人员就自动预检
let assignTimer = null
watch(
  () => assignForm.empId,
  () => {
    if (!assignVisible.value) return
    clearTimeout(assignTimer)
    assignTimer = setTimeout(runAssignCheck, 200)
  }
)


async function loadEmployees() {
  if (employees.value.length) return
  const res = await listEmployees()
  employees.value = res.data || []
}


/** 加载房间可分配的人员范围 */
async function loadRoomScope(roomId) {
  scopeHint.value = null
  try {
    const res = await roomScope(roomId)
    const d = res.data
    if (!d || !d.empIds) return
    const allowed = new Set(d.empIds)
    // 人员下拉框只保留同部门的人
    allEmployees = allEmployees.length ? allEmployees : employees.value.slice()
    employees.value = allEmployees.filter((e) => allowed.has(e.empId))
    scopeHint.value = {
      type: 'info',
      text: `该房间归属「${d.collegeName}」，只能分配给本单位人员（共 ${employees.value.length} 人可选）`
    }
  } catch (e) {
    // 拦截器已提示
  }
}

function openAssign(row) {
  assignCheck.value = null
  // 加载该房间可分配的人员范围
  loadRoomScope(row.roomId)
  assignForm.roomId = row.roomId
  assignForm.roomName = row.roomName
  assignForm.typeName = row.typeName
  assignForm.roomType = row.roomType
  assignForm.empId = ''
  assignForm.startDate = new Date().toISOString().slice(0, 10)
  assignVisible.value = true
  loadEmployees()
}

async function doAssign() {
  if (!assignForm.value.empId) {
    ElMessage.warning('请选择人员')
    return
  }
  // 提交前强制自审查
  await runAssignCheck()
  const chk = assignCheck.value
  if (chk && chk.errorCount > 0) {
    ElMessage.error(`当前申请有问题，共 ${chk.errorCount} 项需要修正，请查看提示`)
    return
  }

  if (!assignForm.empId) {
    ElMessage.warning('请选择人员')
    return
  }
  submitting.value = true
  try {
    await assign(assignForm.roomId, assignForm.empId,
                 assignForm.roomType === '01' ? 1 : 2, assignForm.startDate)
    ElMessage.success('分配成功')
    assignVisible.value = false
    loadAll()
  } finally {
    submitting.value = false
  }
}

// ---------------- 释放 ----------------
async function doRelease(row) {
  try {
    await ElMessageBox.confirm(
      `确认释放「${row.roomName}」（使用人 ${row.empName}）？`, '提示',
      { type: 'warning' })
  } catch { return }
  const today = new Date().toISOString().slice(0, 10)
  await release(row.usageId, today)
  ElMessage.success('已释放')
  loadAll()
}

// ---------------- 变更 ----------------
const transferVisible = ref(false)
const freeSpaces = ref([])
const transferForm = reactive({
  usageId: null, roomName: '', empName: '', newRoomId: '',
  changeDate: new Date().toISOString().slice(0, 10)
})

async function openTransfer(row) {
  transferForm.usageId = row.usageId
  transferForm.roomName = row.roomName
  transferForm.empName = row.empName
  transferForm.newRoomId = ''
  transferForm.changeDate = new Date().toISOString().slice(0, 10)

  // 取同一类型的空闲空间
  const res = await pageSpaces({
    roomType: row.roomType, status: '01', pageNum: 1, pageSize: 200
  })
  freeSpaces.value = res.data?.records || []
  transferVisible.value = true
}

async function doTransfer() {
  if (!transferForm.newRoomId) {
    ElMessage.warning('请选择新空间')
    return
  }
  submitting.value = true
  try {
    await transfer(transferForm.usageId, transferForm.newRoomId, transferForm.changeDate)
    ElMessage.success('变更成功')
    transferVisible.value = false
    loadAll()
  } finally {
    submitting.value = false
  }
}

// ---------------- 计费 ----------------
const fees = ref([])
const feeTotal = ref(0)
const feeLoading = ref(false)
const feeStats = ref([])
const batching = ref(false)

const feeQuery = reactive({
  keyword: '', payStatus: '', feeYear: 2026,
  pageNum: 1, pageSize: 20
})

async function loadFees() {
  feeLoading.value = true
  try {
    const params = { pageNum: feeQuery.pageNum, pageSize: feeQuery.pageSize }
    if (feeQuery.keyword) params.keyword = feeQuery.keyword
    if (feeQuery.payStatus) params.payStatus = feeQuery.payStatus
    if (feeQuery.feeYear) params.feeYear = feeQuery.feeYear

    const res = await pageFees(params)
    fees.value = res.data?.records || []
    feeTotal.value = res.data?.total || 0
  } catch (e) {
    fees.value = []
  } finally {
    feeLoading.value = false
  }
}

function reloadFees() {
  feeQuery.pageNum = 1
  loadFees()
}

async function loadFeeStat() {
  const res = await feeStat()
  feeStats.value = res.data || []
}

async function doBatchCalc() {
  try {
    await ElMessageBox.confirm(
      `将对全部在用的办公用房重新计算 ${feeQuery.feeYear} 年度超标费用，是否继续？`,
      '批量计费', { type: 'warning' })
  } catch { return }

  batching.value = true
  try {
    const res = await batchCalc(feeQuery.feeYear)
    const d = res.data
    ElMessage.success(
      `计算完成：生成 ${d.generated} 条，未超标 ${d.exempt} 条，跳过 ${d.skipped} 条，合计 ${d.totalAmount} 元`)
    loadFees()
    loadFeeStat()
  } finally {
    batching.value = false
  }
}

async function doPay(row) {
  try {
    await ElMessageBox.confirm(
      `确认登记「${row.empName}」${row.feeYear} 年度 ${row.amount} 元已缴？`,
      '缴费登记', { type: 'warning' })
  } catch { return }
  await payFee(row.feeId)
  ElMessage.success('缴费已登记')
  loadFees()
}

// ---------------- 面积标准 ----------------
const standardVisible = ref(false)
const standards = ref([])

async function openStandard() {
  const res = await listStandards()
  standards.value = res.data || []
  standardVisible.value = true
}

// ---------------- 初始化 ----------------
function loadAll() {
  loadStats()
  loadSpaces()
  loadFees()
  loadFeeStat()
}

onMounted(() => {
  // 加载二级单位列表
  listColleges().then((res) => {
    colleges.value = res.data || []
  }).catch(() => {})
  loadPrice()
  loadBuildingList()
  loadAll()
})
</script>

<style scoped>
.page { padding: 4px; }
.section { margin-bottom: 14px; }

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.title { font-weight: 600; font-size: 15px; }
.filters { display: flex; gap: 8px; align-items: center; }

/* 概览卡片 */
.stat-bar { display: flex; flex-wrap: wrap; gap: 10px; }
.stat-item {
  flex: 1 1 180px;
  min-width: 170px;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 12px 14px;
  cursor: pointer;
  transition: all .18s;
  background: #fafafa;
}
.stat-item:hover { border-color: #409eff; background: #f0f7ff; }
.stat-item.active {
  border-color: #409eff;
  background: #ecf5ff;
  box-shadow: 0 2px 8px rgba(64,158,255,.15);
}
.stat-name { font-size: 13px; color: #606266; margin-bottom: 6px; }
.stat-num { font-size: 12px; color: #909399; }
.stat-num .big { font-size: 22px; font-weight: 600; color: #303133; margin-right: 8px; }
.stat-num .cap { font-size: 12px; }
.rate { font-size: 11px; color: #909399; margin-top: 2px; }
.stat-item.reset { background: #f5f7fa; }

/* 计费汇总 */
.fee-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  padding: 10px 12px;
  background: #fdf6ec;
  border: 1px solid #faecd8;
  border-radius: 8px;
}
.fs-label { font-size: 13px; color: #e6a23c; font-weight: 600; }
.fs-tag { margin: 0; }

.muted { color: #c0c4cc; font-size: 12px; }
.danger { color: #f56c6c; font-weight: 600; }
</style>