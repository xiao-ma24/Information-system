<template>
  <div class="page">
    <!-- 统计 -->
    <el-row :gutter="14" class="stat-row">
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card" :class="{ active: activeType === '' }"
                 @click="switchType('')">
          <div class="stat-name">全部申请</div>
          <div class="stat-num">{{ stat.total || 0 }} <span class="unit">项</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card" :class="{ active: activeType === 'venue' }"
                 @click="switchType('venue')">
          <div class="stat-name">场地借用</div>
          <div class="stat-num">{{ venueCount }} <span class="unit">项</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card" :class="{ active: activeType === 'equipment' }"
                 @click="switchType('equipment')">
          <div class="stat-name">设备借用</div>
          <div class="stat-num">{{ equipCount }} <span class="unit">项</span></div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never" class="stat-card warn">
          <div class="stat-name">待审核</div>
          <div class="stat-num">{{ stat.pending || 0 }} <span class="unit">项</span></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 申请入口 -->
    <el-card shadow="never" class="apply-entry">
      <div class="entry-head">
        <span class="card-title">发起新申请</span>
        <span class="entry-tip">提交后由资产管理人员审核</span>
      </div>
      <div class="entry-btns">
        <div class="entry-item" @click="openVenueApply">
          <el-icon class="entry-icon"><Calendar /></el-icon>
          <div>
            <div class="ei-title">借用教学场地</div>
            <div class="ei-desc">教室、实验室、会议室</div>
          </div>
        </div>
        <div class="entry-item" @click="openAssetApply">
          <el-icon class="entry-icon"><Box /></el-icon>
          <div>
            <div class="ei-title">借用设备资产</div>
            <div class="ei-desc">家具、电子设备、仪器</div>
          </div>
        </div>
        <div class="entry-item disabled">
          <el-icon class="entry-icon"><House /></el-icon>
          <div>
            <div class="ei-title">申请周转住房</div>
            <div class="ei-desc">需先通过人才资格核验</div>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 申请记录 -->
    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <span class="card-title">我的申请记录</span>
          <div>
            <el-button type="warning" plain size="small" @click="scrapVisible = true">
              申请报废设备
            </el-button>
            <el-button :icon="Refresh" size="small" @click="load">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="records" v-loading="loading" border stripe empty-text="还没有提交过申请">
        <el-table-column prop="typeName" label="类型" width="140">
          <template #default="{ row }">
            <el-tag size="small" :type="typeTag(row.type)" effect="plain">{{ row.typeName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="target" label="申请对象" min-width="180" show-overflow-tooltip />
        <el-table-column prop="detail" label="申请内容" min-width="220" show-overflow-tooltip />
        <el-table-column prop="purpose" label="用途" min-width="140" show-overflow-tooltip />
        <el-table-column prop="applyTime" label="申请日期" width="110" />
        <el-table-column label="审核状态" width="105" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="statusTag(row.statusText)">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="审核意见" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'reject-reason': row.statusText === '已驳回' }">
              {{ row.rejectReason || '—' }}
            </span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 场地借用申请弹窗 -->
    <el-dialog v-model="venueVisible" title="申请借用教学场地" width="620px" destroy-on-close>
      <!-- 自审查结果 -->
      <SelfCheckResult :result="venueCheck" />

      <el-form :model="venueForm" label-width="90px">
        <el-form-item label="选择场地" required>
          <el-select
            v-model="venueForm.roomId"
            filterable
            remote
            :remote-method="searchVenue"
            :loading="venueLoading"
            placeholder="输入教室名称或门牌号搜索"
            style="width: 100%"
          >
            <el-option
              v-for="r in venueList"
              :key="r.roomId"
              :value="r.roomId"
              :label="`${r.roomName}（${r.buildingName} · ${r.capacity}人）`"
            >
              <div class="opt-flex">
                <span>{{ r.roomName }}</span>
                <span class="opt-sub">{{ r.buildingName }} · {{ r.capacity }}人</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="借用日期" required>
          <el-date-picker
            v-model="venueForm.borrowDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择日期"
            :disabled-date="disablePast"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="时间段" required>
          <el-time-picker
            v-model="venueForm.timeRange"
            is-range
            range-separator="至"
            start-placeholder="开始"
            end-placeholder="结束"
            format="HH:mm"
            value-format="HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="使用人数" required>
          <el-input-number v-model="venueForm.personNum" :min="1" :max="500" />
        </el-form-item>
        <el-form-item label="用途说明">
          <el-input v-model="venueForm.purpose" type="textarea" :rows="2"
                    placeholder="如：课题组研讨、学生答疑" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="venueVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitVenue">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 设备借用申请弹窗 -->
    <el-dialog v-model="assetVisible" title="申请借用设备资产" width="620px" destroy-on-close>
      <!-- 自审查结果 -->
      <SelfCheckResult :result="assetCheck" />

      <el-form :model="assetForm" label-width="90px">
        <el-form-item label="选择设备" required>
          <el-select
            v-model="assetForm.assetId"
            filterable
            remote
            :remote-method="searchAsset"
            :loading="assetLoading"
            placeholder="输入设备名称或编号搜索"
            style="width: 100%"
          >
            <el-option
              v-for="a in assetList"
              :key="a.assetId"
              :value="a.assetId"
              :label="`${a.assetName}（${a.assetNo}）`"
            >
              <div class="opt-flex">
                <span>{{ a.assetName }}</span>
                <span class="opt-sub">{{ a.assetNo }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="借用开始" required>
          <el-date-picker v-model="assetForm.borrowDate" type="date" value-format="YYYY-MM-DD"
                          placeholder="开始日期" :disabled-date="disablePast" style="width: 100%" />
        </el-form-item>
        <el-form-item label="预计归还" required>
          <el-date-picker v-model="assetForm.dueDate" type="date" value-format="YYYY-MM-DD"
                          placeholder="归还日期" :disabled-date="disablePast" style="width: 100%" />
        </el-form-item>
        <el-form-item label="用途说明">
          <el-input v-model="assetForm.purpose" type="textarea" :rows="2"
                    placeholder="如：课堂教学演示" />
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="借用须知"
        description="设备借用需经资产管理人员审核，超过归还日期未还会产生超期费用。"
        class="dialog-tip"
      />
      <template #footer>
        <el-button @click="assetVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAsset">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 报废申请弹窗 -->
    <MyScrapDialog v-model="scrapVisible" />

  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Calendar, Box, House } from '@element-plus/icons-vue'
import { myApplies, myApplyStat, venueOptions, assetOptions } from '@/api/myApply'
import { checkVenue, checkAsset } from '@/api/selfcheck'
import SelfCheckResult from '@/components/SelfCheckResult.vue'
import { applyBorrow as applyVenueBorrow } from '@/api/venue'
import { borrowAsset } from '@/api/equipment'
import { USER_KEY } from '@/api/request'
import MyScrapDialog from '@/views/equipment/MyScrapDialog.vue'

const records = ref([])
const stat = ref({})
const activeType = ref('')
const loading = ref(false)

const venueCount = computed(() => records.value.filter(r => r.type === 'venue').length)
const equipCount = computed(() => records.value.filter(r => r.type === 'equipment').length)

// ---- 场地申请 ----
const venueVisible = ref(false)

/** 报废申请弹窗 */
const scrapVisible = ref(false)
const venueList = ref([])
const venueLoading = ref(false)
const venueForm = ref({})

// ---- 设备申请 ----
const assetVisible = ref(false)
const assetList = ref([])
const assetLoading = ref(false)
const assetForm = ref({})

const submitting = ref(false)

// ---- 自审查结果 ----
const venueCheck = ref(null)
const assetCheck = ref(null)

/** 场地预检 */
async function runVenueCheck() {
  const f = venueForm.value || {}
  if (!f.roomId) {
    venueCheck.value = null
    return
  }
  try {
    const res = await checkVenue({
      roomId: f.roomId,
      empId: currentEmpId(),
      borrowDate: f.borrowDate,
      timeStart: f.timeRange?.[0],
      timeEnd: f.timeRange?.[1],
      personNum: f.personNum
    })
    venueCheck.value = res.data
  } catch (e) {
    venueCheck.value = null
  }
}

/** 设备预检 */
async function runAssetCheck() {
  const f = assetForm.value || {}
  if (!f.assetId) {
    assetCheck.value = null
    return
  }
  try {
    const res = await checkAsset({
      assetId: f.assetId,
      empId: currentEmpId(),
      borrowDate: f.borrowDate,
      dueDate: f.dueDate,
      offsite: false
    })
    assetCheck.value = res.data
  } catch (e) {
    assetCheck.value = null
  }
}

/** 当前登录人工号 */
function currentEmpId() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || '{}').empId
  } catch {
    return null
  }
}

// 场地表单变化时自动预检（延迟 300ms 防抖）
let venueTimer = null
watch(
  () => venueForm.value,
  () => {
    if (!venueVisible.value) return
    clearTimeout(venueTimer)
    venueTimer = setTimeout(runVenueCheck, 300)
  },
  { deep: true }
)

// 设备表单变化时自动预检
let assetTimer = null
watch(
  () => assetForm.value,
  () => {
    if (!assetVisible.value) return
    clearTimeout(assetTimer)
    assetTimer = setTimeout(runAssetCheck, 300)
  },
  { deep: true }
)

function typeTag(type) {
  return type === 'venue' ? 'primary' : type === 'equipment' ? 'warning' : 'success'
}

function statusTag(text) {
  if (!text) return 'info'
  if (text.startsWith('待')) return 'warning'
  if (text === '已驳回') return 'danger'
  return 'success'
}

function disablePast(date) {
  return date.getTime() < Date.now() - 86400000
}

async function load() {
  loading.value = true
  try {
    const [listRes, statRes] = await Promise.all([
      myApplies({ type: activeType.value || undefined }),
      myApplyStat()
    ])
    records.value = listRes.data.records || []
    stat.value = statRes.data || {}
  } catch (e) {
    records.value = []
  } finally {
    loading.value = false
  }
}

function switchType(t) {
  activeType.value = t
  load()
}

// ---- 场地 ----
async function searchVenue(kw) {
  venueLoading.value = true
  try {
    const res = await venueOptions({ keyword: kw })
    venueList.value = res.data || []
  } finally {
    venueLoading.value = false
  }
}

function openVenueApply() {
  venueForm.value = { personNum: 20 }
  venueCheck.value = null
  venueList.value = []
  venueVisible.value = true
  searchVenue('')
}

async function submitVenue() {
  const f = venueForm.value
  if (!f.roomId) return ElMessage.warning('请选择场地')
  if (!f.borrowDate) return ElMessage.warning('请选择借用日期')
  if (!f.timeRange || f.timeRange.length !== 2) return ElMessage.warning('请选择时间段')
  if (!f.personNum) return ElMessage.warning('请填写使用人数')

  // 提交前强制自审查：有任何 error 直接拦住
  await runVenueCheck()
  const chk = venueCheck.value
  if (chk && chk.errorCount > 0) {
    ElMessage.error(`当前申请有问题，共 ${chk.errorCount} 项需要修正，请查看提示`)
    return
  }

  submitting.value = true
  try {
    const user = JSON.parse(localStorage.getItem(USER_KEY) || '{}')
    await applyVenueBorrow({
      roomId: f.roomId,
      empId: user.empId,
      borrowDate: f.borrowDate,
      timeStart: f.timeRange[0],
      timeEnd: f.timeRange[1],
      personNum: f.personNum,
      purpose: f.purpose
    })
    ElMessage.success('借用申请已提交，等待审核')
    venueVisible.value = false
    load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

// ---- 设备 ----
async function searchAsset(kw) {
  assetLoading.value = true
  try {
    const res = await assetOptions({ keyword: kw })
    assetList.value = res.data || []
  } finally {
    assetLoading.value = false
  }
}

function openAssetApply() {
  assetForm.value = {}
  assetCheck.value = null
  assetList.value = []
  assetVisible.value = true
  searchAsset('')
}

async function submitAsset() {
  const f = assetForm.value
  if (!f.assetId) return ElMessage.warning('请选择设备')
  if (!f.borrowDate) return ElMessage.warning('请选择开始日期')
  if (!f.dueDate) return ElMessage.warning('请选择归还日期')
  if (f.dueDate < f.borrowDate) return ElMessage.warning('归还日期不能早于开始日期')

  // 提交前强制自审查
  await runAssetCheck()
  const chk = assetCheck.value
  if (chk && chk.errorCount > 0) {
    ElMessage.error(`当前申请有问题，共 ${chk.errorCount} 项需要修正，请查看提示`)
    return
  }

  submitting.value = true
  try {
    const user = JSON.parse(localStorage.getItem(USER_KEY) || '{}')
    await borrowAsset(f.assetId, user.empId, f.borrowDate, f.dueDate, f.purpose)
    ElMessage.success('借用申请已提交，等待审核')
    assetVisible.value = false
    load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page { padding: 4px; }

.stat-row { margin-bottom: 14px; }
.stat-card {
  cursor: pointer;
  text-align: center;
  transition: all 0.16s;
  border: 2px solid transparent;
}
.stat-card :deep(.el-card__body) { padding: 16px 12px; }
.stat-card:hover { border-color: #c6e2ff; }
.stat-card.active { border-color: #409eff; background: #ecf5ff; }
.stat-name { font-size: 13px; color: #909399; margin-bottom: 8px; }
.stat-num { font-size: 26px; font-weight: 600; color: #303133; }
.stat-card.warn .stat-num { color: #e6a23c; }
.stat-num .unit { font-size: 13px; color: #909399; font-weight: normal; }

/* 申请入口 */
.apply-entry { margin-bottom: 14px; }
.entry-head { display: flex; align-items: baseline; gap: 10px; margin-bottom: 14px; }
.entry-tip { font-size: 12px; color: #909399; }
.entry-btns { display: flex; gap: 14px; flex-wrap: wrap; }

.entry-item {
  flex: 1;
  min-width: 200px;
  display: flex;
  align-items: center;
  gap: 13px;
  padding: 16px 18px;
  border: 1px solid #e4e7ed;
  border-radius: 9px;
  cursor: pointer;
  transition: all 0.16s;
}
.entry-item:hover { border-color: #409eff; background: #f5f9ff; }
.entry-item.disabled { opacity: 0.55; cursor: not-allowed; }
.entry-item.disabled:hover { border-color: #e4e7ed; background: #fff; }

.entry-icon {
  font-size: 26px;
  color: #409eff;
  flex-shrink: 0;
}
.ei-title { font-size: 14px; font-weight: 600; color: #303133; margin-bottom: 3px; }
.ei-desc { font-size: 12px; color: #909399; }

.card-head { display: flex; justify-content: space-between; align-items: center; }
.card-title { font-weight: 600; font-size: 15px; }

.reject-reason { color: #f56c6c; }

.opt-flex { display: flex; justify-content: space-between; align-items: center; gap: 14px; }
.opt-sub { font-size: 12px; color: #909399; }

.dialog-tip { margin-top: 10px; }
</style>