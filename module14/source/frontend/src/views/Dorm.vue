<template>
  <div class="page">
    <!-- 台账总览（仅宿管 / 系统管理员） -->
    <el-row v-if="isManager" :gutter="16">
      <el-col v-for="c in cards" :key="c.label" :xs="12" :md="6">
        <div class="stat" :style="{ borderTopColor: c.color }">
          <div class="stat-label">{{ c.label }}</div>
          <div class="stat-value num-strong" :style="{ color: c.color }">{{ c.value }}</div>
          <div class="stat-hint muted">{{ c.hint }}</div>
        </div>
      </el-col>
    </el-row>

    <div class="panel">
      <el-tabs v-model="tab">
        <!-- ================= 我的申请（学生 / 教职工） ================= -->
        <el-tab-pane v-if="!isManager" label="我的申请" name="myApplies">
          <div class="filter-bar">
            <el-date-picker
              v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
              range-separator="至" start-placeholder="申请起" end-placeholder="申请止"
              style="width: 250px"
            />
            <el-button type="primary" :icon="Search" @click="loadMyApplies">查询</el-button>
            <span class="spacer"></span>
            <el-button v-if="user.role === '学生'" type="success" :icon="Plus" @click="openApply">提交申请</el-button>
          </div>
          <el-table :data="myApplies" v-loading="loading" stripe style="width: 100%" empty-text="还没有提交过申请">
            <el-table-column prop="apply_no" label="申请单号" width="160" />
            <el-table-column label="类型" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="row.apply_type === 1 ? 'primary' : 'warning'" effect="plain">
                  {{ APPLY_TYPE[row.apply_type] }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="semester" label="学期" width="120" />
            <el-table-column label="期望入住" width="110">
              <template #default="{ row }">{{ formatDate(row.expect_checkin_date) }}</template>
            </el-table-column>
            <el-table-column label="期望退宿" width="110">
              <template #default="{ row }">{{ formatDate(row.expect_checkout_date) }}</template>
            </el-table-column>
            <el-table-column label="分配床位" width="140">
              <template #default="{ row }">
                {{ row.dorm_no ? `${row.dorm_no}-${row.bed_no}` : '—' }}
              </template>
            </el-table-column>
            <el-table-column label="状态" width="95">
              <template #default="{ row }">
                <StatusTag :value="row.approve_status" :map="APPLY_STATUS" />
              </template>
            </el-table-column>
            <el-table-column prop="approve_opinion" label="审批意见" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.approve_opinion || '—' }}</template>
            </el-table-column>
            <el-table-column label="提交时间" width="140">
              <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ================= 我的入住（学生 / 教职工） ================= -->
        <el-tab-pane v-if="!isManager" label="我的入住" name="myLiving">
          <el-empty v-if="!myCheckin" description="当前没有在住记录" :image-size="90" />
          <el-descriptions v-else :column="2" border>
            <el-descriptions-item label="楼栋房间">{{ myCheckin.dorm_no }}</el-descriptions-item>
            <el-descriptions-item label="床位号">{{ myCheckin.bed_no }}</el-descriptions-item>
            <el-descriptions-item label="入住日期">{{ formatDate(myCheckin.checkin_date) }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag size="small" type="success" effect="plain">在住</el-tag>
            </el-descriptions-item>
          </el-descriptions>
        </el-tab-pane>

        <!-- ================= 台账 ================= -->
        <el-tab-pane v-if="isManager" label="宿舍台账" name="rooms">
          <div class="filter-bar">
            <el-select v-model="roomBuilding" placeholder="全部楼栋" clearable @change="loadRooms">
              <el-option v-for="b in buildings" :key="b.building_id" :label="b.building_name" :value="b.building_id" />
            </el-select>
            <el-button :icon="Refresh" @click="loadRooms">刷新</el-button>
            <span class="spacer"></span>
            <span class="muted">点击行左侧箭头查看床位</span>
          </div>
          <el-table :data="rooms" v-loading="loading" stripe style="width: 100%" row-key="dorm_id"
                    @expand-change="onExpandRoom">
            <el-table-column type="expand">
              <template #default="{ row }">
                <div class="bed-box">
                  <el-table :data="bedMap[row.dorm_id] || []" size="small" border>
                    <el-table-column prop="bed_no" label="床位号" width="90" />
                    <el-table-column label="状态" width="100">
                      <template #default="{ row: b }">
                        <StatusTag :value="b.bed_status" :map="BED_STATUS" />
                      </template>
                    </el-table-column>
                    <el-table-column label="现住人" width="120">
                      <template #default="{ row: b }">{{ b.occupant_name || '—' }}</template>
                    </el-table-column>
                    <el-table-column label="入住日期" width="120">
                      <template #default="{ row: b }">{{ formatDate(b.checkin_date) }}</template>
                    </el-table-column>
                  </el-table>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="dorm_no" label="宿舍号" width="140" />
            <el-table-column prop="building_name" label="楼栋" width="110" />
            <el-table-column prop="room_no" label="房间号" width="90" />
            <el-table-column prop="floor_no" label="楼层" width="70" />
            <el-table-column prop="room_type" label="房型" width="90" />
            <el-table-column label="入住/床位" width="110" align="center">
              <template #default="{ row }">{{ row.living_count }} / {{ row.actual_beds }}</template>
            </el-table-column>
            <el-table-column prop="manager_name" label="宿管员" width="100" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <StatusTag :value="row.dorm_status" :map="DORM_STATUS" />
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ================= 申请审批 ================= -->
        <el-tab-pane v-if="isManager" label="申请审批" name="applies">
          <div class="filter-bar">
            <el-select v-model="applyQuery.status" placeholder="全部状态" clearable @change="loadApplies">
              <el-option v-for="(v, k) in APPLY_STATUS" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
            <el-select v-model="applyQuery.type" placeholder="全部类型" clearable @change="loadApplies">
              <el-option label="住宿申请" :value="1" />
              <el-option label="退宿申请" :value="2" />
            </el-select>
            <el-date-picker
              v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
              range-separator="至" start-placeholder="申请日期起" end-placeholder="申请日期止"
              style="width: 250px"
            />
            <el-button :icon="Refresh" @click="loadApplies">刷新</el-button>
          </div>
          <el-table :data="applies" v-loading="loading" stripe style="width: 100%">
            <el-table-column prop="apply_no" label="申请单号" width="160" />
            <el-table-column prop="applicant_name" label="申请人" width="90" />
            <el-table-column prop="department" label="院系/部门" width="160" show-overflow-tooltip />
            <el-table-column label="类型" width="95">
              <template #default="{ row }">
                <el-tag size="small" :type="row.apply_type === 1 ? 'primary' : 'warning'" effect="plain">
                  {{ APPLY_TYPE[row.apply_type] }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="分配床位" width="130">
              <template #default="{ row }">{{ row.dorm_no ? `${row.dorm_no}-${row.bed_no}` : '—' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="95">
              <template #default="{ row }">
                <StatusTag :value="row.approve_status" :map="APPLY_STATUS" />
              </template>
            </el-table-column>
            <el-table-column prop="apply_reason" label="申请原因" min-width="160" show-overflow-tooltip />
            <el-table-column label="操作" width="220" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.approve_status === 0" link type="primary" @click="openApprove(row)">审批</el-button>

              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ================= 调换 ================= -->
        <el-tab-pane v-if="isManager" label="床位调换" name="change">
          <div class="toolbar">
            <span class="muted">为在住人员更换床位（立即生效，无需二次审批）</span>
            <el-button type="primary" :icon="Switch" @click="openChange">办理调换</el-button>
          </div>
          <el-table :data="changes" v-loading="loading" size="small" border style="width: 100%">
            <el-table-column prop="person_name" label="人员" width="100" />
            <el-table-column label="原床位" width="180">
              <template #default="{ row }">{{ row.old_dorm_no }}-{{ row.old_bed_no }}</template>
            </el-table-column>
            <el-table-column label="新床位" width="180">
              <template #default="{ row }">{{ row.new_dorm_no }}-{{ row.new_bed_no }}</template>
            </el-table-column>
            <el-table-column prop="apply_reason" label="原因" min-width="180" show-overflow-tooltip />
            <el-table-column label="调换日期" width="120">
              <template #default="{ row }">{{ formatDate(row.change_date) }}</template>
            </el-table-column>
            <el-table-column prop="approver_name" label="经办人" width="100" />
          </el-table>
        </el-tab-pane>

        <!-- ================= 记录 ================= -->
        <el-tab-pane v-if="isManager" label="出入记录" name="records">
          <div class="filter-bar">
            <el-date-picker
              v-model="recordRange" type="daterange" value-format="YYYY-MM-DD"
              range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期"
              style="width: 250px"
            />
            <el-button type="primary" :icon="Search" @click="loadRecords">查询</el-button>
            <el-button :icon="Refresh" @click="resetRecords">重置</el-button>
          </div>
          <el-divider content-position="left">当前在住</el-divider>
          <el-table :data="checkins" size="small" border style="width: 100%" max-height="300">
            <el-table-column prop="person_name" label="人员" width="110" />
            <el-table-column label="床位" width="200">
              <template #default="{ row }">{{ row.dorm_no }}-{{ row.bed_no }}</template>
            </el-table-column>
            <el-table-column label="入住日期" width="120">
              <template #default="{ row }">{{ formatDate(row.checkin_date) }}</template>
            </el-table-column>
            <el-table-column prop="operator_name" label="办理人" width="110" />
          </el-table>

          <el-divider content-position="left">退宿记录</el-divider>
          <el-table :data="checkouts" size="small" border style="width: 100%" max-height="300">
            <el-table-column prop="person_name" label="人员" width="110" />
            <el-table-column label="床位" width="200">
              <template #default="{ row }">{{ row.dorm_no }}-{{ row.bed_no }}</template>
            </el-table-column>
            <el-table-column label="核验" width="100">
              <template #default="{ row }">
                <StatusTag :value="row.item_check_result" :map="ITEM_CHECK" />
              </template>
            </el-table-column>
            <el-table-column label="结算金额" width="110" align="right">
              <template #default="{ row }">{{ formatMoney(row.settlement_amount) }}</template>
            </el-table-column>
            <el-table-column label="退宿日期" width="120">
              <template #default="{ row }">{{ formatDate(row.checkout_date) }}</template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 提交申请（学生） -->
    <el-dialog v-model="applyVisible" title="提交住宿 / 退宿申请" width="520px" destroy-on-close>`n      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"`n        title="仅受理退宿后重新入住申请；新生入住由学校统一安排，不在本系统办理。" />
      <el-form ref="applyRef" :model="applyForm" :rules="applyRules" label-width="110px">
        <el-form-item label="申请类型" prop="applyType">
          <el-radio-group v-model="applyForm.applyType">
            <el-radio :value="1">住宿申请</el-radio>
            <el-radio :value="2">退宿申请</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="学期">
          <el-input v-model="applyForm.semester" placeholder="如 2026-2027-1" />
        </el-form-item>
        <el-form-item v-if="applyForm.applyType === 1" label="期望入住日期" prop="expectCheckinDate">
          <el-date-picker v-model="applyForm.expectCheckinDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item v-else label="期望退宿日期" prop="expectCheckoutDate">
          <el-date-picker v-model="applyForm.expectCheckoutDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item v-if="applyForm.applyType === 1" label="房型需求">
          <el-select v-model="applyForm.roomType" clearable style="width: 100%">
            <el-option label="单人间" value="单人间" />
            <el-option label="双人间" value="双人间" />
            <el-option label="四人间" value="四人间" />
            <el-option label="六人间" value="六人间" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请原因" prop="applyReason">
          <el-input v-model="applyForm.applyReason" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">提交</el-button>
      </template>
    </el-dialog>

    <!-- 审批 -->
    <el-dialog v-model="approveVisible" title="审批申请" width="520px">
      <p class="muted">{{ current?.apply_no }} · {{ current?.applicant_name }} · {{ APPLY_TYPE[current?.apply_type] }}</p>
      <el-form label-width="90px">
        <el-form-item label="审批结果">
          <el-radio-group v-model="approveForm.pass">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="approveForm.pass && current?.apply_type === 1" label="分配床位">
          <el-select v-model="approveForm.bedId" filterable placeholder="选择空床位" style="width: 100%">
            <el-option
              v-for="b in freeBedList" :key="b.bed_id"
              :label="`${b.building_name} ${b.dorm_no}-${b.bed_no}（${b.room_type}）`"
              :value="b.bed_id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="审批意见">
          <el-input v-model="approveForm.opinion" type="textarea" :rows="2"
                    :placeholder="approveForm.pass ? '选填' : '驳回时必填'" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApprove">提交</el-button>
      </template>
    </el-dialog>

    <!-- 办理退宿 -->
    <el-dialog v-model="checkoutVisible" title="办理退宿" width="480px">
      <p class="muted">{{ current?.apply_no }} · {{ current?.applicant_name }}</p>
      <el-form label-width="100px">
        <el-form-item label="物品核验">
          <el-radio-group v-model="checkoutForm.itemCheckResult">
            <el-radio :value="1">通过</el-radio>
            <el-radio :value="2">需补办</el-radio>
            <el-radio :value="0">待核验</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="结算金额">
          <el-input-number v-model="checkoutForm.settlementAmount" :precision="2" :controls="false" style="width: 100%" />
          <div class="muted small">正数为应补缴，负数为应退还</div>
        </el-form-item>
        <el-form-item label="退宿日期">
          <el-date-picker v-model="checkoutForm.checkoutDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="checkoutForm.remark" maxlength="200" placeholder="欠费、损坏赔偿等" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="checkoutVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCheckout">确认退宿</el-button>
      </template>
    </el-dialog>

    <!-- 调换 -->
    <el-dialog v-model="changeVisible" title="床位调换" width="480px">
      <el-form label-width="90px">
        <el-form-item label="在住人员">
          <el-select v-model="changeForm.personId" filterable placeholder="选择人员" style="width: 100%">
            <el-option
              v-for="c in checkins" :key="c.person_id"
              :label="`${c.person_name}（现住 ${c.dorm_no}-${c.bed_no}）`"
              :value="c.person_id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="新床位">
          <el-select v-model="changeForm.newBedId" filterable placeholder="选择空床位" style="width: 100%">
            <el-option
              v-for="b in freeBedList" :key="b.bed_id"
              :label="`${b.building_name} ${b.dorm_no}-${b.bed_no}（${b.room_type}）`"
              :value="b.bed_id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="调换原因">
          <el-input v-model="changeForm.reason" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="changeVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitChange">确认调换</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search, Switch } from '@element-plus/icons-vue'
import StatusTag from '../components/StatusTag.vue'
import { dormApi } from '../api'
import { APPLY_STATUS, APPLY_TYPE, BED_STATUS, DORM_STATUS, ITEM_CHECK } from '../utils/dict'
import { formatDate, formatDateTime, formatMoney } from '../utils/format'
import { session } from '../utils/session'

const user = computed(() => session.user)

/** 宿管岗（物业 + 宿管）或系统管理员 → 管理视角；其余是学生视角 */
const isManager = computed(() => {
  const u = user.value
  if (!u) return false
  if (u.role === '系统管理员') return true
  return (u.department || '').includes('物业') && /负责人|宿管|宿舍管理/.test(u.position || '')
})

const tab = ref(isManager.value ? 'rooms' : 'myApplies')
/** 申请列表的时间范围 */
const dateRange = ref(null)
/** 出入记录的时间范围 */
const recordRange = ref(null)
const loading = ref(false)
const submitting = ref(false)

// ---------------- 台账 ----------------
const overview = reactive({})
const buildings = ref([])
const rooms = ref([])
const bedMap = reactive({})
const roomBuilding = ref(null)

const cards = computed(() => [
  { label: '楼栋', value: overview.buildingCount ?? '—', hint: '学生公寓', color: '#409eff' },
  { label: '房间', value: overview.roomCount ?? '—', hint: '含维修 / 停用', color: '#67c23a' },
  { label: '床位', value: overview.bedCount ?? '—', hint: '带独立床位号', color: '#e6a23c' },
  { label: '在住人数', value: overview.livingCount ?? '—', hint: `空床 ${overview.bedFree ?? 0} 个`, color: '#909399' }
])

async function loadOverview() {
  try {
    Object.assign(overview, await dormApi.overview())
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadBuildings() {
  try {
    buildings.value = (await dormApi.buildings()) || []
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadRooms() {
  if (!isManager.value) return
  loading.value = true
  try {
    rooms.value = (await dormApi.rooms({ buildingId: roomBuilding.value || undefined })) || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function onExpandRoom(row, expanded) {
  const opened = expanded.some((r) => r.dorm_id === row.dorm_id)
  if (!opened || bedMap[row.dorm_id]) return
  try {
    bedMap[row.dorm_id] = await dormApi.beds(row.dorm_id)
  } catch (e) {
    ElMessage.error(e.message)
  }
}

// ---------------- 申请 ----------------
const applies = ref([])
const myApplies = ref([])
const applyQuery = reactive({ status: null, type: null })

async function loadApplies() {
  loading.value = true
  try {
    const data = await dormApi.applies({
      status: applyQuery.status ?? undefined,
      type: applyQuery.type ?? undefined,
      dateFrom: dateRange.value?.[0],
      dateTo: dateRange.value?.[1],
      page: 1,
      size: 100
    })
    applies.value = data.list || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function loadMyApplies() {
  loading.value = true
  try {
    const data = await dormApi.applies({
      dateFrom: dateRange.value?.[0],
      dateTo: dateRange.value?.[1],
      page: 1, size: 50
    })
    myApplies.value = data.list || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

const myCheckin = ref(null)

async function loadMyCheckin() {
  try {
    const list = await dormApi.checkins(user.value?.personId)
    myCheckin.value = (list || []).find((c) => c.status === 1) || null
  } catch (e) {
    ElMessage.error(e.message)
  }
}

// ---------------- 提交申请 ----------------
const applyVisible = ref(false)
const applyRef = ref(null)
const applyForm = reactive({
  applyType: 1, semester: '2026-2027-1', roomType: '',
  expectCheckinDate: '', expectCheckoutDate: '', applyReason: ''
})
const applyRules = {
  applyType: [{ required: true, message: '请选择申请类型', trigger: 'change' }],
  expectCheckinDate: [{ required: true, message: '请选择期望入住日期', trigger: 'change' }],
  expectCheckoutDate: [{ required: true, message: '请选择期望退宿日期', trigger: 'change' }],
  applyReason: [{ required: true, message: '请填写申请原因', trigger: 'blur' }]
}

function openApply() {
  applyForm.applyType = 1
  applyForm.semester = '2026-2027-1'
  applyForm.roomType = ''
  applyForm.expectCheckinDate = ''
  applyForm.expectCheckoutDate = ''
  applyForm.applyReason = ''
  applyVisible.value = true
}

async function submitApply() {
  const r = applyRef.value
  // 只校验当前显示的日期字段
  const fields = applyForm.applyType === 1
    ? ['applyType', 'expectCheckinDate', 'applyReason']
    : ['applyType', 'expectCheckoutDate', 'applyReason']
  const ok = await r.validateField(fields).catch(() => false)
  if (ok === false) return

  submitting.value = true
  try {
    const d = await dormApi.submitApply({ ...applyForm })
    ElMessage.success(`申请已提交：${d.apply_no}`)
    applyVisible.value = false
    loadMyApplies()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

// ---------------- 审批 ----------------
const approveVisible = ref(false)
const current = ref(null)
const freeBedList = ref([])
const approveForm = reactive({ pass: true, bedId: null, opinion: '' })

async function loadFreeBeds() {
  try {
    freeBedList.value = (await dormApi.freeBeds()) || []
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function openApprove(row) {
  current.value = row
  approveForm.pass = true
  approveForm.bedId = null
  approveForm.opinion = ''
  await loadFreeBeds()
  approveVisible.value = true
}

async function submitApprove() {
  if (!approveForm.pass && !approveForm.opinion.trim()) {
    ElMessage.warning('驳回时必须填写审批意见')
    return
  }
  if (approveForm.pass && current.value.apply_type === 1 && !approveForm.bedId) {
    ElMessage.warning('住宿申请通过时必须指定床位')
    return
  }
  submitting.value = true
  try {
    await dormApi.approve(current.value.apply_id, { ...approveForm })
    ElMessage.success(approveForm.pass ? '已通过' : '已驳回')
    approveVisible.value = false
    loadApplies()
    loadOverview()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

// ---------------- 入住 / 退宿 ----------------
const checkins = ref([])
const checkouts = ref([])
const changes = ref([])

function resetRecords() {
  recordRange.value = null
  loadRecords()
}

async function loadRecords() {
  try {
    const [ci, co, ch] = await Promise.all([
      dormApi.checkins(undefined, recordRange.value?.[0], recordRange.value?.[1]),
      dormApi.checkouts(recordRange.value?.[0], recordRange.value?.[1]),
      dormApi.changes(recordRange.value?.[0], recordRange.value?.[1])
    ])
    checkins.value = (ci || []).filter((c) => c.status === 1)
    checkouts.value = (co || []).filter((c) => c.status === 2)
    changes.value = ch || []
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function onCheckin(row) {
  try {
    await ElMessageBox.confirm(`确认为 ${row.applicant_name} 办理入住？`, '入住确认', { type: 'info' })
    await dormApi.checkin(row.apply_id, {})
    ElMessage.success('入住办理完成')
    loadApplies()
    loadOverview()
    loadRecords()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作失败')
  }
}

const checkoutVisible = ref(false)
const checkoutForm = reactive({ itemCheckResult: 1, settlementAmount: 0, checkoutDate: '', remark: '' })

function openCheckout(row) {
  current.value = row
  checkoutForm.itemCheckResult = 1
  checkoutForm.settlementAmount = 0
  checkoutForm.checkoutDate = new Date().toISOString().slice(0, 10)
  checkoutForm.remark = ''
  checkoutVisible.value = true
}

async function submitCheckout() {
  submitting.value = true
  try {
    await dormApi.checkout(current.value.apply_id, { ...checkoutForm })
    ElMessage.success('退宿办理完成，床位已释放')
    checkoutVisible.value = false
    loadApplies()
    loadOverview()
    loadRecords()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

// ---------------- 调换 ----------------
const changeVisible = ref(false)
const changeForm = reactive({ personId: null, newBedId: null, reason: '' })

async function openChange() {
  changeForm.personId = null
  changeForm.newBedId = null
  changeForm.reason = ''
  await Promise.all([loadFreeBeds(), loadRecords()])
  changeVisible.value = true
}

async function submitChange() {
  if (!changeForm.personId || !changeForm.newBedId) {
    ElMessage.warning('请选择人员和新床位')
    return
  }
  if (!changeForm.reason.trim()) {
    ElMessage.warning('请填写调换原因')
    return
  }
  submitting.value = true
  try {
    await dormApi.change({ ...changeForm })
    ElMessage.success('调换完成')
    changeVisible.value = false
    loadRecords()
    loadOverview()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  if (isManager.value) {
    loadOverview()
    loadBuildings()
    loadRooms()
    loadApplies()
    loadRecords()
  } else {
    loadMyApplies()
    loadMyCheckin()
  }
})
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
.stat-label { color: #606266; font-size: 13px; }
.stat-value { font-size: 28px; line-height: 1.2; margin: 6px 0 2px; }
.stat-hint { font-size: 12px; }
.spacer { flex: 1; }
.toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.bed-box { padding: 8px 20px 12px 48px; background: #fafafa; }
.small { font-size: 12px; }
</style>
