<template>
  <div class="page">
    <!-- ============ 概览 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">办公工位概览</span>
          <el-button size="small" :icon="Refresh" @click="loadAll">刷新</el-button>
        </div>
      </template>

      <div class="stat-bar">
        <div class="stat-item big">
          <div class="stat-name">工位总数</div>
          <div class="stat-num"><span class="big">{{ stat.total }}</span> 个</div>
        </div>
        <div class="stat-item">
          <div class="stat-name">已占用</div>
          <div class="stat-num">
            <span class="big used">{{ stat.used }}</span> 个
          </div>
          <el-progress :percentage="stat.usageRate" :stroke-width="4"
                       :show-text="false" style="margin-top:6px" />
          <div class="rate">使用率 {{ stat.usageRate }}%</div>
        </div>
        <div class="stat-item">
          <div class="stat-name">空闲</div>
          <div class="stat-num"><span class="big free">{{ stat.free }}</span> 个</div>
        </div>
        <div class="stat-item">
          <div class="stat-name">使用人数</div>
          <div class="stat-num"><span class="big">{{ stat.people }}</span> 人</div>
          <div class="rate">人均 {{ stat.avgPerPerson }} 个</div>
        </div>
      </div>
    </el-card>

    <!-- ============ 工位台账 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">工位台账</span>
          <div class="filters">
            <el-select v-model="jobQuery.orgId" placeholder="全部二级单位" clearable
                       filterable size="small" style="width: 200px" @change="reloadJobs">
              <el-option v-for="c in colleges" :key="c.orgId"
                         :label="c.orgName" :value="c.orgId" />
            </el-select>
            <el-select v-model="jobQuery.buildingId" placeholder="全部楼栋" clearable
                       size="small" style="width: 160px" @change="reloadJobs">
              <el-option v-for="b in buildings" :key="b.buildingId"
                         :label="`${b.buildingName}（${b.used}/${b.total}）`"
                         :value="b.buildingId" />
            </el-select>
            <el-select v-model="jobQuery.status" placeholder="全部状态" clearable
                       size="small" style="width: 110px" @change="reloadJobs">
              <el-option label="空闲" value="01" />
              <el-option label="占用" value="02" />
            </el-select>
            <el-input v-model="jobQuery.keyword" placeholder="搜索工位名称/编码" clearable
                      size="small" style="width: 180px" @keyup.enter="reloadJobs" />
            <el-button size="small" type="primary" @click="reloadJobs">查询</el-button>
          </div>
        </div>
      </template>

      <el-table :data="jobs" v-loading="jobLoading" stripe border size="small"
                @selection-change="onSelectChange" ref="jobTableRef">
        <el-table-column type="selection" width="45" :selectable="row => !row.occupied" />
        <el-table-column prop="roomName" label="工位名称" min-width="130" />
        <el-table-column prop="roomCode" label="工位编码" width="120" />
        <el-table-column prop="buildingName" label="楼栋" width="120" />
        <el-table-column label="所属办公室" min-width="150">
          <template #default="{ row }">
            <span v-if="row.parentRoomName">
              {{ row.parentRoomName }}
              <el-tag size="small" type="info" effect="plain">座位 {{ row.officeCapacity }}</el-tag>
            </span>
            <span v-else class="muted">未关联</span>
          </template>
        </el-table-column>
        <el-table-column prop="floor" label="层" width="55" align="center" />
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <el-tag :type="row.occupied ? 'warning' : 'success'" size="small">
              {{ row.occupied ? '占用' : '空闲' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="使用人" width="140">
          <template #default="{ row }">
            <span v-if="row.occupied">{{ row.empName }}（{{ row.empTitle }}）</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="起始日期" width="110">
          <template #default="{ row }">
            {{ row.startDate || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center">
          <template #default="{ row }">
            <el-button v-if="!row.occupied" link type="primary" size="small"
                       @click="openAssign(row)">分配</el-button>
            <el-button v-else link type="warning" size="small"
                       @click="doRelease(row)">释放</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="batch-bar" v-if="selectedRows.length">
        已选 {{ selectedRows.length }} 个空闲工位
        <el-button size="small" type="primary" style="margin-left:12px"
                   @click="openBatchAssign">批量分配</el-button>
        <el-button size="small" @click="clearSelection">取消选择</el-button>
      </div>

      <el-pagination
        v-model:current-page="jobQuery.pageNum"
        v-model:page-size="jobQuery.pageSize"
        :total="jobTotal"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        size="small"
        style="margin-top: 12px; justify-content: flex-end"
        @current-change="loadJobs"
        @size-change="reloadJobs"
      />
    </el-card>

    <!-- ============ 按人员查询 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">人员工位查询</span>
          <div class="filters">
            <el-select v-model="queryEmpId" filterable placeholder="选择人员"
                       size="small" style="width: 220px" @change="loadByEmployee">
              <el-option v-for="e in employees" :key="e.empId"
                         :label="`${e.empName}（${e.employeeTitle}）`" :value="e.empId" />
            </el-select>
            <el-button size="small" type="danger" :disabled="!queryEmpId"
                       @click="doReleaseByEmployee">调动释放全部</el-button>
          </div>
        </div>
      </template>

      <el-table :data="empJobs" border size="small" v-if="empJobs.length">
        <el-table-column prop="roomName" label="工位名称" min-width="130" />
        <el-table-column prop="buildingName" label="楼栋" width="140" />
        <el-table-column prop="floor" label="层" width="70" align="center" />
        <el-table-column prop="startDate" label="占用起始" width="120" />
        <el-table-column label="操作" width="90" align="center">
          <template #default="{ row }">
            <el-button link type="warning" size="small"
                       @click="doReleaseByUsage(row)">释放</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else :description="queryEmpId ? '该人员当前未占用工位' : '请选择人员查询'"
                :image-size="60" />
    </el-card>

    <!-- ============ 分配弹窗 ============ -->
    <el-dialog v-model="assignVisible" title="分配工位" width="500px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="工位">
          <el-input :model-value="assignForm.roomName" disabled />
        </el-form-item>
        <el-form-item label="楼栋">
          <el-input :model-value="assignForm.buildingName" disabled />
        </el-form-item>
        <el-form-item label="所属办公室">
          <el-input :model-value="assignForm.parentRoomName || '未关联'" disabled />
        </el-form-item>
        <el-form-item label="分配给">
          <el-select v-model="assignForm.empId" filterable placeholder="选择人员"
                     style="width: 100%">
            <el-option v-for="e in employees" :key="e.empId"
                       :label="`${e.empName}（${e.employeeTitle}）`" :value="e.empId" />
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
      <el-alert type="info" :closable="false" show-icon style="margin-top:8px">
        工位允许一人占用多个，与办公用房不同
      </el-alert>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doAssign">确认分配</el-button>
      </template>
    </el-dialog>

    <!-- ============ 批量分配弹窗 ============ -->
    <el-dialog v-model="batchVisible" title="批量分配工位" width="520px" destroy-on-close>
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom:12px">
        将为 {{ selectedRows.length }} 个工位分配给同一人
      </el-alert>
      <div class="selected-list">
        <el-tag v-for="r in selectedRows" :key="r.roomId" size="small" type="info">
          {{ r.roomName }}
        </el-tag>
      </div>
      <el-form label-width="90px" style="margin-top:14px">
        <el-form-item label="分配给">
          <el-select v-model="batchForm.empId" filterable placeholder="选择人员"
                     style="width: 100%">
            <el-option v-for="e in employees" :key="e.empId"
                       :label="`${e.empName}（${e.employeeTitle}）`" :value="e.empId" />
          </el-select>
        </el-form-item>
        <el-form-item label="起始日期">
          <el-date-picker v-model="batchForm.startDate" type="date"
                          value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="batchVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doBatchAssign">确认分配</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { roomScope, listColleges } from '@/api/org'
import { checkAssign } from '@/api/selfcheck'
import SelfCheckResult from '@/components/SelfCheckResult.vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import {
  pageJobs, jobBuildings, jobStat, jobsByEmployee,
  assignJob, batchAssignJobs, releaseJob, releaseByEmployee
} from '@/api/job'
import { listEmployees } from '@/api/person'

const today = () => new Date().toISOString().slice(0, 10)

// ---------------- 概览 ----------------
const stat = ref({ total: 0, used: 0, free: 0, usageRate: 0, people: 0, avgPerPerson: 0 })
const buildings = ref([])
const employees = ref([])
let allEmployees = []   // 全量人员缓存

async function loadStat() {
  const res = await jobStat()
  stat.value = res.data || stat.value
}

async function loadBuildings() {
  const res = await jobBuildings()
  buildings.value = res.data || []
}

async function loadEmployees() {
  if (employees.value.length) return
  const res = await listEmployees()
  employees.value = res.data || []
}

// ---------------- 工位台账 ----------------
const jobs = ref([])
const jobTotal = ref(0)
const jobLoading = ref(false)
const selectedRows = ref([])
const jobTableRef = ref()

const jobQuery = reactive({
  buildingId: '', status: '', keyword: '', orgId: '',
  pageNum: 1, pageSize: 20
})

/** 二级单位列表 */
const colleges = ref([])

async function loadJobs() {
  jobLoading.value = true
  try {
    const params = { pageNum: jobQuery.pageNum, pageSize: jobQuery.pageSize }
    if (jobQuery.buildingId) params.buildingId = jobQuery.buildingId
    if (jobQuery.status) params.status = jobQuery.status
    if (jobQuery.orgId) params.orgId = jobQuery.orgId
    if (jobQuery.keyword) params.keyword = jobQuery.keyword

    const res = await pageJobs(params)
    jobs.value = res.data?.records || []
    jobTotal.value = res.data?.total || 0
  } catch (e) {
    jobs.value = []
  } finally {
    jobLoading.value = false
  }
}

function reloadJobs() {
  jobQuery.pageNum = 1
  loadJobs()
}

function onSelectChange(val) {
  selectedRows.value = val
}

function clearSelection() {
  jobTableRef.value?.clearSelection()
  selectedRows.value = []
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
    const res = await checkAssign('job', {
      roomId: assignForm.value.roomId,
      empId: assignForm.value.empId
    })
    assignCheck.value = res.data
  } catch (e) {
    assignCheck.value = null
  }
}


const submitting = ref(false)
const assignForm = reactive({
  roomId: '', roomName: '', buildingName: '', parentRoomName: '',
  empId: '', startDate: today()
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
  assignForm.buildingName = row.buildingName
  assignForm.parentRoomName = row.parentRoomName || ''
  assignForm.empId = ''
  assignForm.startDate = today()
  assignVisible.value = true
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
    await assignJob(assignForm.roomId, assignForm.empId, assignForm.startDate)
    ElMessage.success('工位分配成功')
    assignVisible.value = false
    loadAll()
  } finally {
    submitting.value = false
  }
}

// ---------------- 批量分配 ----------------
const batchVisible = ref(false)
const batchForm = reactive({ empId: '', startDate: today() })

function openBatchAssign() {
  batchForm.empId = ''
  batchForm.startDate = today()
  batchVisible.value = true
}

async function doBatchAssign() {
  if (!batchForm.empId) {
    ElMessage.warning('请选择人员')
    return
  }
  submitting.value = true
  try {
    const res = await batchAssignJobs(
      selectedRows.value.map(r => r.roomId), batchForm.empId, batchForm.startDate)
    const d = res.data
    ElMessage.success(`批量分配完成：成功 ${d.success} 个，失败 ${d.failed} 个`)
    batchVisible.value = false
    clearSelection()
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
  await releaseJob(row.usageId, today())
  ElMessage.success('已释放')
  loadAll()
}

async function doReleaseByUsage(row) {
  try {
    await ElMessageBox.confirm(
      `确认释放「${row.roomName}」？`, '提示', { type: 'warning' })
  } catch { return }
  await releaseJob(row.usageId, today())
  ElMessage.success('已释放')
  loadAll()
  loadByEmployee(queryEmpId.value)
}

// ---------------- 按人员查询 ----------------
const queryEmpId = ref('')
const empJobs = ref([])

async function loadByEmployee(empId) {
  if (!empId) {
    empJobs.value = []
    return
  }
  const res = await jobsByEmployee(empId)
  empJobs.value = res.data || []
}

async function doReleaseByEmployee() {
  const emp = employees.value.find(e => e.empId === queryEmpId.value)
  try {
    await ElMessageBox.confirm(
      `人员调动将释放「${emp?.empName}」名下全部工位，是否继续？`, '调动确认',
      { type: 'warning' })
  } catch { return }

  const res = await releaseByEmployee(queryEmpId.value, today())
  const d = res.data
  ElMessage.success(`已释放 ${d.count} 个工位：${d.releasedRooms.join('、')}`)
  loadAll()
  loadByEmployee(queryEmpId.value)
}

// ---------------- 初始化 ----------------
function loadAll() {
  loadStat()
  loadBuildings()
  loadJobs()
}

onMounted(() => {
  // 加载二级单位列表
  listColleges().then((res) => {
    colleges.value = res.data || []
  }).catch(() => {})
  loadEmployees()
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

/* 概览 */
.stat-bar { display: flex; flex-wrap: wrap; gap: 12px; }
.stat-item {
  flex: 1 1 160px;
  min-width: 150px;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 12px 16px;
  background: #fafafa;
}
.stat-item.big { background: #ecf5ff; border-color: #b3d8ff; }
.stat-name { font-size: 13px; color: #606266; margin-bottom: 6px; }
.stat-num { font-size: 12px; color: #909399; }
.stat-num .big { font-size: 24px; font-weight: 600; color: #303133; margin-right: 4px; }
.stat-num .big.used { color: #e6a23c; }
.stat-num .big.free { color: #67c23a; }
.rate { font-size: 11px; color: #909399; margin-top: 2px; }

/* 批量条 */
.batch-bar {
  margin-top: 12px;
  padding: 10px 14px;
  background: #ecf5ff;
  border: 1px solid #b3d8ff;
  border-radius: 8px;
  font-size: 13px;
  color: #409eff;
}

.selected-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-height: 120px;
  overflow-y: auto;
  padding: 10px;
  background: #f5f7fa;
  border-radius: 6px;
}

.muted { color: #c0c4cc; font-size: 12px; }
</style>