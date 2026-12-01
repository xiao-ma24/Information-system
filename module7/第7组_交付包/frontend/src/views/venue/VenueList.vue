<template>
  <div class="page">
    <!-- ============ 场地概览 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">教学场地</span>
          <el-button size="small" :icon="Refresh" @click="loadAll">刷新</el-button>
        </div>
      </template>

      <!-- 类型统计条 -->
      <div class="stat-bar">
        <div
          v-for="s in stats"
          :key="s.subtype"
          class="stat-item"
          :class="{ active: activeSubtype === s.subtype }"
          @click="filterBySubtype(s.subtype)"
        >
          <div class="stat-name">{{ s.subtypeName }}</div>
          <div class="stat-num">
            <span class="big">{{ s.count }}</span> 间
            <span class="cap">/ {{ s.totalCapacity }} 座</span>
          </div>
        </div>
        <div
          class="stat-item reset"
          :class="{ active: activeSubtype === '' }"
          @click="filterBySubtype('')"
        >
          <div class="stat-name">全部</div>
          <div class="stat-num">
            <span class="big">{{ totalCount }}</span> 间
            <span class="cap">/ {{ totalCapacity }} 座</span>
          </div>
        </div>
      </div>

      <!-- 实验室专业方向二级筛选 -->
      <div v-if="activeSubtype === '0405'" class="lab-bar">
        <span class="lab-label">实验室方向：</span>
        <el-tag
          class="lab-tag"
          :type="activeLab === '' ? 'primary' : 'info'"
          :effect="activeLab === '' ? 'dark' : 'plain'"
          @click="filterByLab('')"
        >
          全部 {{ labTotal }} 间
        </el-tag>
        <el-tag
          v-for="l in labStats"
          :key="l.category"
          class="lab-tag"
          :type="activeLab === l.category ? 'primary' : 'info'"
          :effect="activeLab === l.category ? 'dark' : 'plain'"
          @click="filterByLab(l.category)"
        >
          {{ l.categoryName }} {{ l.count }} 间 / {{ l.totalCapacity }} 座
        </el-tag>
      </div>

      <!-- 筛选条件 -->
      <div class="filter-row">
        <el-select v-model="activeBuilding" placeholder="全部楼栋" clearable
                   size="small" style="width: 160px" @change="reloadRooms">
          <el-option v-for="b in buildings" :key="b.buildingId"
                     :label="`${b.buildingName}（${b.count}）`" :value="b.buildingId" />
        </el-select>
        <el-input v-model="keyword" placeholder="搜索教室名称 / 编号" clearable
                  size="small" style="width: 220px" @keyup.enter="reloadRooms" />
        <el-button size="small" type="primary" @click="reloadRooms">查询</el-button>
        <el-button size="small" @click="resetFilter">重置</el-button>
        <span class="count-hint">共 {{ roomsTotal }} 间</span>
      </div>

      <el-row :gutter="16" v-loading="roomsLoading">
        <el-col v-for="r in rooms" :key="r.roomId" :xs="24" :sm="12" :md="8" :lg="6">
          <div class="room-card">
            <div class="room-head">
              <span class="room-name">{{ r.roomName }}</span>
              <el-tag :type="statusTagType(r.roomStatus)" size="small">
                {{ statusText(r.roomStatus) }}
              </el-tag>
            </div>

            <div class="room-subtype">
              <el-tag type="info" size="small" effect="plain">{{ r.subtypeName }}</el-tag>
              <el-tag v-if="r.labCategoryName" type="warning" size="small"
                      effect="plain" style="margin-left:4px">{{ r.labCategoryName }}</el-tag>
              <span class="building-tag">{{ r.buildingName }}</span>
            </div>

            <div class="room-meta">
              <span>编号 {{ r.roomCode }}</span>
              <span>容量 {{ r.capacity ?? '-' }} 人</span>
              <span>楼层 {{ r.floor ?? '-' }}</span>
              <span v-if="r.computerNum">机位 {{ r.computerNum }}</span>
            </div>

            <div v-if="r.equipDesc" class="room-equip">{{ r.equipDesc }}</div>

            <div class="room-actions">
              <el-button size="small" type="primary" plain
                         :disabled="r.roomStatus === '03' || r.roomStatus === '04'"
                         @click="openApply(r)">
                申请借用
              </el-button>
              <el-button size="small" @click="showDevices(r)">设备</el-button>
            </div>
          </div>
        </el-col>
      </el-row>

      <el-empty v-if="!rooms.length && !roomsLoading" description="没有符合条件的教室" />

      <el-pagination
        v-model:current-page="roomsQuery.pageNum"
        v-model:page-size="roomsQuery.pageSize"
        :total="roomsTotal"
        :page-sizes="[24, 48, 96]"
        layout="total, sizes, prev, pager, next, jumper"
        size="small"
        style="margin-top: 16px; justify-content: flex-end"
        @current-change="loadRooms"
        @size-change="reloadRooms"
      />
    </el-card>

    <!-- ============ 借用记录 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">借用记录</span>
          <div class="filters">
            <el-select v-model="query.roomId" placeholder="全部场地" clearable
                       size="small" style="width: 150px" @change="loadBorrows">
              <el-option v-for="r in rooms" :key="r.roomId"
                         :label="r.roomName" :value="r.roomId" />
            </el-select>
            <el-select v-model="query.auditStatus" placeholder="全部状态" clearable
                       size="small" style="width: 120px" @change="loadBorrows">
              <el-option label="待审核" value="0" />
              <el-option label="已通过" value="1" />
              <el-option label="已退回" value="2" />
            </el-select>
            <el-input v-model="query.borrowDate" type="date" size="small"
                      style="width: 145px" @change="loadBorrows" />
            <el-button size="small" @click="resetQuery">重置</el-button>
          </div>
        </div>
      </template>

      <el-table :data="borrows" v-loading="loading" stripe border size="small">
        <el-table-column prop="borrowId" label="单号" width="70" />
        <el-table-column prop="roomName" label="场地" min-width="120" />
        <el-table-column prop="empName" label="申请人" width="90" />
        <el-table-column prop="borrowDate" label="日期" width="110" />
        <el-table-column label="时段" width="150">
          <template #default="{ row }">
            {{ row.timeStart?.slice(0, 5) }} - {{ row.timeEnd?.slice(0, 5) }}
          </template>
        </el-table-column>
        <el-table-column prop="personNum" label="人数" width="70" align="center" />
        <el-table-column prop="purpose" label="用途" min-width="120" show-overflow-tooltip />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.auditStatus)" size="small">
              {{ row.auditStatusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="rejectReason" label="退回原因" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'reject-text': row.rejectReason }">
              {{ row.rejectReason || '—' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center">
          <template #default="{ row }">
            <template v-if="row.auditStatus === '0'">
              <el-button link type="primary" size="small"
                         @click="doAudit(row, '1')">通过</el-button>
              <el-button link type="warning" size="small"
                         @click="doAudit(row, '2')">退回</el-button>
              <el-button link type="danger" size="small"
                         @click="doCancel(row)">撤销</el-button>
            </template>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        size="small"
        style="margin-top: 12px; justify-content: flex-end"
        @current-change="loadBorrows"
        @size-change="loadBorrows"
      />
    </el-card>

    <!-- ============ 申请弹窗 ============ -->
    <el-dialog v-model="applyVisible" title="借用场地" width="560px" destroy-on-close>
      <el-form :model="form" :rules="rules" ref="formRef" label-width="90px">
        <el-form-item label="场地">
          <el-input :model-value="form.roomName" disabled />
        </el-form-item>
        <el-form-item label="日期" prop="borrowDate">
          <el-date-picker v-model="form.borrowDate" type="date" value-format="YYYY-MM-DD"
                          placeholder="选择日期" style="width: 100%"
                          :disabled-date="disablePast" @change="loadOccupiedInForm" />
        </el-form-item>
        <el-form-item label="时段" prop="timeStart" required>
          <div class="time-row">
            <el-time-picker v-model="form.timeStart" placeholder="开始"
                            value-format="HH:mm:ss" format="HH:mm"
                            style="width: 130px" />
            <span class="dash">至</span>
            <el-time-picker v-model="form.timeEnd" placeholder="结束"
                            value-format="HH:mm:ss" format="HH:mm"
                            style="width: 130px" />
          </div>
        </el-form-item>
        <el-form-item v-if="occupied.length" label="已占用">
          <div class="occupied">
            <el-tag v-for="o in occupied" :key="o.borrowId" type="danger" size="small">
              {{ o.timeStart?.slice(0, 5) }} - {{ o.timeEnd?.slice(0, 5) }}
            </el-tag>
          </div>
        </el-form-item>
        <el-form-item label="使用人数" prop="personNum">
          <el-input-number v-model="form.personNum" :min="1"
                           :max="form.capacity || 9999" style="width: 160px" />
          <span class="hint">场地容量 {{ form.capacity ?? '未设置' }} 人</span>
        </el-form-item>
        <el-form-item label="申请人" prop="empId">
          <el-select v-model="form.empId" filterable placeholder="选择申请人" style="width: 100%">
            <el-option v-for="e in employees" :key="e.empId"
                       :label="`${e.empName}（${e.empId}）`" :value="e.empId" />
          </el-select>
        </el-form-item>
        <el-form-item label="用途">
          <el-input v-model="form.purpose" type="textarea" :rows="2"
                    placeholder="如：数据结构课程、课题组讨论" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- ============ 设备清单弹窗 ============ -->
    <el-dialog v-model="deviceVisible" :title="`${deviceRoom} 的设备清单`" width="720px">
      <div class="device-toolbar">
        <el-select v-model="newAssetId" filterable clearable placeholder="选择要关联的资产"
                   size="small" style="flex: 1">
          <el-option v-for="a in assets" :key="a.assetId"
                     :label="`${a.assetName}（${a.assetNo}）${a.spec ? ' · ' + a.spec : ''}`"
                     :value="a.assetId" />
        </el-select>
        <el-input-number v-model="newQuantity" :min="1" size="small"
                         style="width: 110px" />
        <el-button size="small" type="primary" :loading="savingDevice"
                   :disabled="!newAssetId" @click="doSaveDevice">
          关联
        </el-button>
      </div>

      <el-table :data="devices" border size="small" style="margin-top: 12px">
        <el-table-column prop="assetNo" label="资产编号" width="140" />
        <el-table-column prop="assetName" label="名称" min-width="110" />
        <el-table-column prop="spec" label="规格" min-width="150" show-overflow-tooltip />
        <el-table-column label="数量" width="130" align="center">
          <template #default="{ row }">
            <el-input-number v-model="row.quantity" :min="1" size="small"
                             style="width: 100px" @change="doUpdateQty(row)" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ row }">
            <el-button link type="danger" size="small"
                       @click="doRemoveDevice(row)">撤除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!devices.length" description="该场地暂未关联设备，可在上方添加"
                :image-size="60" />
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import {
  listVenues, listOccupied, applyBorrow, venueStat,
  pageVenues, listBuildings,
  pageBorrow, auditBorrow, cancelBorrow, listDevices,
  listAssets, saveDevice, removeDevice, labStat
} from '@/api/venue'
import { listEmployees } from '@/api/person'

// ---------------- 场地 ----------------
const rooms = ref([])
const stats = ref([])
const buildings = ref([])
const roomsTotal = ref(0)
const roomsLoading = ref(false)
/** 借用记录列表的加载状态 */
const loading = ref(false)
const activeSubtype = ref('')
const activeLab = ref('')
const labStats = ref([])
const labTotal = computed(() => labStats.value.reduce((s, x) => s + x.count, 0))
const activeBuilding = ref('')
const keyword = ref('')

const roomsQuery = reactive({ pageNum: 1, pageSize: 24 })

const totalCount = computed(() =>
  stats.value.reduce((s, x) => s + x.count, 0))
const totalCapacity = computed(() =>
  stats.value.reduce((s, x) => s + x.totalCapacity, 0))

const STATUS_MAP = {
  '01': { text: '空闲', type: 'success' },
  '02': { text: '占用', type: 'warning' },
  '03': { text: '维修中', type: 'info' },
  '04': { text: '停用', type: 'danger' }
}

function statusText(s) {
  return STATUS_MAP[s]?.text || '未知'
}
function statusTagType(s) {
  return STATUS_MAP[s]?.type || 'info'
}

async function loadRooms() {
  roomsLoading.value = true
  try {
    const params = {
      pageNum: roomsQuery.pageNum,
      pageSize: roomsQuery.pageSize
    }
    if (activeSubtype.value) params.subtype = activeSubtype.value
    if (activeBuilding.value) params.buildingId = activeBuilding.value
    if (activeLab.value) params.labCategory = activeLab.value
    if (keyword.value) params.keyword = keyword.value

    const res = await pageVenues(params)
    rooms.value = res.data?.records || []
    roomsTotal.value = res.data?.total || 0
  } catch (e) {
    rooms.value = []
    roomsTotal.value = 0
  } finally {
    roomsLoading.value = false
  }
}

/** 筛选条件变化时回到第一页 */
function reloadRooms() {
  roomsQuery.pageNum = 1
  loadRooms()
}

function resetFilter() {
  activeSubtype.value = ''
  activeBuilding.value = ''
  keyword.value = ''
  roomsQuery.pageNum = 1
  loadRooms()
}

async function loadLabStats() {
  try {
    const res = await labStat()
    labStats.value = (res.data || []).filter(l => l.count > 0)
  } catch (e) {
    labStats.value = []
  }
}

async function loadStats() {
  try {
    const res = await venueStat()
    stats.value = (res.data || []).filter(s => s.count > 0)
  } catch (e) {
    // 忽略
  }
}

async function loadBuildingList() {
  try {
    const res = await listBuildings()
    buildings.value = res.data || []
  } catch (e) {
    buildings.value = []
  }
}

function filterBySubtype(code) {
  activeSubtype.value = code
  activeLab.value = ''
  if (code === '0405' && !labStats.value.length) {
    loadLabStats()
  }
  reloadRooms()
}

function filterByLab(code) {
  activeLab.value = code
  reloadRooms()
}

function loadAll() {
  loadStats()
  loadBuildingList()
  loadRooms()
  loadBorrows()
}

// ---------------- 借用记录 ----------------
const borrows = ref([])
const total = ref(0)
const query = reactive({
  roomId: '',
  auditStatus: '',
  borrowDate: '',
  pageNum: 1,
  pageSize: 10
})

async function loadBorrows() {
  loading.value = true
  try {
    const params = {}
    Object.keys(query).forEach(k => {
      if (query[k] !== '' && query[k] !== null) params[k] = query[k]
    })
    const res = await pageBorrow(params)
    borrows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.roomId = ''
  query.auditStatus = ''
  query.borrowDate = ''
  query.pageNum = 1
  loadBorrows()
}

function statusType(s) {
  return s === '1' ? 'success' : s === '2' ? 'danger' : 'warning'
}

async function doAudit(row, result) {
  const label = result === '1' ? '通过' : '退回'
  const timeRange = `${row.borrowDate} ${row.timeStart?.slice(0, 5)}-${row.timeEnd?.slice(0, 5)}`

  let reason = null

  if (result === '2') {
    // 退回：必须填写原因
    try {
      const r = await ElMessageBox.prompt(
        `请填写退回「${row.roomName}」${timeRange} 的原因：`,
        '退回申请',
        {
          type: 'warning',
          inputPlaceholder: '如：该时段已有课程安排，请改约其他时间',
          inputValidator: (v) => (v && v.trim().length > 0) || '退回原因不能为空'
        }
      )
      reason = r.value
    } catch {
      return
    }
  } else {
    try {
      await ElMessageBox.confirm(
        `确认通过「${row.roomName}」${timeRange} 的申请？`,
        '审核确认',
        { type: 'warning' }
      )
    } catch {
      return
    }
  }

  try {
    await auditBorrow(row.borrowId, result, '2026000003', reason)
    ElMessage.success(`已${label}`)
  } catch (e) {
    // 二次冲突校验失败时后端已把状态改为退回，这里重新拉取
  } finally {
    loadBorrows()
    loadRooms()
  }
}

async function doCancel(row) {
  try {
    await ElMessageBox.confirm('确认撤销该申请？', '提示', { type: 'warning' })
  } catch {
    return
  }
  await cancelBorrow(row.borrowId)
  ElMessage.success('已撤销')
  loadBorrows()
}

// ---------------- 申请弹窗 ----------------
const applyVisible = ref(false)
const submitting = ref(false)
const formRef = ref()
const employees = ref([])
const occupied = ref([])

const form = reactive({
  roomId: '',
  roomName: '',
  capacity: null,
  empId: '',
  borrowDate: '',
  timeStart: '',
  timeEnd: '',
  personNum: 1,
  purpose: ''
})

const rules = {
  borrowDate: [{ required: true, message: '请选择日期', trigger: 'change' }],
  timeStart: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  timeEnd: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
  personNum: [{ required: true, message: '请填写人数', trigger: 'blur' }],
  empId: [{ required: true, message: '请选择申请人', trigger: 'change' }]
}

function disablePast(date) {
  const t = new Date()
  t.setHours(0, 0, 0, 0)
  return date < t
}

function openApply(room) {
  form.roomId = room.roomId
  form.roomName = room.roomName
  form.capacity = room.capacity
  form.empId = ''
  form.borrowDate = ''
  form.timeStart = ''
  form.timeEnd = ''
  form.personNum = 1
  form.purpose = ''
  occupied.value = []
  applyVisible.value = true
  if (!employees.value.length) loadEmployees()
}

async function loadEmployees() {
  const res = await listEmployees()
  employees.value = res.data || []
}

async function loadOccupiedInForm(date) {
  if (!date || !form.roomId) return
  const res = await listOccupied(form.roomId, date)
  occupied.value = res.data || []
}

async function submitApply() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (form.timeStart && form.timeEnd && form.timeEnd <= form.timeStart) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return
  }
  submitting.value = true
  try {
    await applyBorrow({
      roomId: form.roomId,
      empId: form.empId,
      borrowDate: form.borrowDate,
      timeStart: form.timeStart,
      timeEnd: form.timeEnd,
      personNum: form.personNum,
      purpose: form.purpose
    })
    ElMessage.success('申请已提交，等待审核')
    applyVisible.value = false
    loadBorrows()
  } finally {
    submitting.value = false
  }
}

// ---------------- 设备 ----------------
const deviceVisible = ref(false)
const deviceRoom = ref('')
const deviceRoomId = ref('')
const devices = ref([])
const assets = ref([])
const newAssetId = ref('')
const newQuantity = ref(1)
const savingDevice = ref(false)

async function showDevices(room) {
  deviceRoom.value = room.roomName
  deviceRoomId.value = room.roomId
  newAssetId.value = ''
  newQuantity.value = 1
  deviceVisible.value = true
  await Promise.all([loadDevices(room.roomId), loadAssets()])
}

async function loadDevices(roomId) {
  const res = await listDevices(roomId || deviceRoomId.value)
  devices.value = res.data || []
}

async function loadAssets() {
  if (assets.value.length) return
  const res = await listAssets()
  assets.value = res.data || []
}

async function doSaveDevice() {
  if (!newAssetId.value) return
  savingDevice.value = true
  try {
    await saveDevice(deviceRoomId.value, newAssetId.value, newQuantity.value)
    ElMessage.success('设备关联已保存')
    newAssetId.value = ''
    newQuantity.value = 1
    await loadDevices()
  } finally {
    savingDevice.value = false
  }
}

async function doUpdateQty(row) {
  await saveDevice(deviceRoomId.value, row.assetId, row.quantity)
  ElMessage.success('数量已更新')
}

async function doRemoveDevice(row) {
  try {
    await ElMessageBox.confirm(
      `确认撤除「${row.assetName}」与该场地的关联？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await removeDevice(row.relId)
  ElMessage.success('已撤除')
  await loadDevices()
}

onMounted(() => {
  loadStats()
  loadBuildingList()
  loadRooms()
  loadBorrows()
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
.filters { display: flex; gap: 8px; }

/* ---- 类型统计条 ---- */
.stat-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 18px;
}
.stat-item {
  flex: 1 1 130px;
  min-width: 120px;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 10px 12px;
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
.stat-name { font-size: 12px; color: #606266; margin-bottom: 4px; }
.stat-num { font-size: 12px; color: #909399; }
.stat-num .big { font-size: 18px; font-weight: 600; color: #303133; }
.stat-num .cap { margin-left: 4px; }
.stat-item.reset { background: #f5f7fa; }

/* ---- 筛选行 ---- */
.filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}
.count-hint { font-size: 13px; color: #909399; margin-left: auto; }
.building-tag {
  font-size: 12px;
  color: #409eff;
  margin-left: 8px;
}

.room-subtype { margin-bottom: 6px; }
.room-equip {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  margin-bottom: 10px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.room-card {
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 12px;
  transition: box-shadow .2s;
  background: #fff;
}
.room-card:hover { box-shadow: 0 2px 10px rgba(0,0,0,.08); }

.room-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.room-name { font-weight: 600; font-size: 14px; }

.room-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 12px;
  color: #909399;
  margin-bottom: 10px;
}
.room-actions { display: flex; gap: 8px; }

.time-row { display: flex; align-items: center; gap: 8px; }
.dash { color: #909399; }
.hint { margin-left: 10px; font-size: 12px; color: #909399; }
.occupied { display: flex; flex-wrap: wrap; gap: 6px; }
.muted { color: #c0c4cc; font-size: 12px; }
.reject-text { color: #f56c6c; font-size: 12px; }
.device-toolbar { display: flex; gap: 10px; align-items: center; }

/* ---- 实验室方向条 ---- */
.lab-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
  padding: 10px 12px;
  background: #fdf6ec;
  border: 1px solid #faecd8;
  border-radius: 8px;
}
.lab-label { font-size: 13px; color: #e6a23c; font-weight: 600; }
.lab-tag { cursor: pointer; transition: all .18s; }
.lab-tag:hover { transform: translateY(-1px); }
</style>