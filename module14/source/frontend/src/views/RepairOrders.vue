<template>
  <div class="page">
    <!-- 筛选 -->
    <div class="panel">
      <div class="filter-bar">
        <el-input v-model="query.orderNo" placeholder="报修单号" clearable @keyup.enter="reload" />
        <el-select v-model="query.status" placeholder="全部状态" clearable>
          <el-option v-for="(v, k) in REPAIR_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
        <el-select v-if="showReporterFilter" v-model="query.reporterId" placeholder="全部报修人" clearable filterable>
          <el-option v-for="p in persons" :key="p.person_id" :label="`${p.name}（${p.person_code}）`" :value="p.person_id" />
        </el-select>
        <el-date-picker
          v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
          range-separator="至" start-placeholder="报修起" end-placeholder="报修止"
          style="width: 250px"
        />
        <el-button type="primary" :icon="Search" @click="reload">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
        <span class="spacer"></span>
        <el-button v-if="isSelfOnly" type="success" :icon="Plus" @click="openCreate">新建工单</el-button>
      </div>

      <el-table :data="rows" v-loading="loading" stripe style="width: 100%" row-key="repair_id">
        <el-table-column prop="order_no" label="报修单号" width="165" />
        <el-table-column prop="reporter_name" label="报修人" width="90" />
        <el-table-column prop="location" label="报修地点" min-width="140" show-overflow-tooltip />
        <el-table-column prop="fault_type" label="故障类型" width="90" />
        <el-table-column label="紧急程度" width="95">
          <template #default="{ row }">
            <span class="dot" :style="{ background: URGENCY[row.urgency]?.color }"></span>
            {{ URGENCY[row.urgency]?.label || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <StatusTag :value="row.repair_status" :map="REPAIR_STATUS" />
          </template>
        </el-table-column>
        <el-table-column label="报修时间" width="135">
          <template #default="{ row }">{{ formatDateTime(row.reported_at) }}</template>
        </el-table-column>
        <el-table-column prop="handler_name" label="处理人" width="90">
          <template #default="{ row }">{{ row.handler_name || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <!-- 派发（受理）：只有部门管理员 -->
            <el-button
              v-if="row.repair_status === 0 && isOffice"
              link
              type="success"
              @click="openAccept(row)"
            >受理</el-button>
            <!-- 完成：只有该工单的处理人本人 -->
            <el-button
              v-if="row.repair_status === 1 && canFinish(row)"
              link
              type="success"
              @click="openFinish(row)"
            >完成</el-button>
            <!-- 取消：报修人本人（未受理）或部门管理员 -->
            <el-button
              v-if="canCancel(row)"
              link
              type="danger"
              @click="openCancel(row)"
            >取消</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        class="pager"
        @current-change="fetchList"
        @size-change="reload"
      />
    </div>

    <!-- 新建 -->
    <el-dialog v-model="createVisible" title="新建报修工单" width="560px" destroy-on-close>
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-width="90px">
        <el-form-item label="报修人" prop="reporterId">
          <el-select v-if="!isSelfOnly" v-model="createForm.reporterId" filterable placeholder="请选择" style="width: 100%">
            <el-option v-for="p in persons" :key="p.person_id" :label="`${p.name}（${p.person_code}）· ${p.person_category}`" :value="p.person_id" />
          </el-select>
          <div v-else class="self-reporter">
            {{ session.user?.name }}（{{ session.user?.businessId }}）
            <span class="muted">　只能为自己报修</span>
          </div>
        </el-form-item>
        <el-form-item label="报修地点" prop="location">
          <el-input v-model="createForm.location" maxlength="100" show-word-limit placeholder="如 1号楼301室" />
        </el-form-item>
        <el-form-item label="故障类型" prop="faultType">
          <el-select v-model="createForm.faultType" placeholder="请选择" style="width: 100%">
            <el-option v-for="d in faultTypes" :key="d.dict_code" :label="d.dict_label" :value="d.dict_label" />
          </el-select>
        </el-form-item>
        <el-form-item label="紧急程度" prop="urgency">
          <el-radio-group v-model="createForm.urgency">
            <el-radio v-for="(v, k) in URGENCY" :key="k" :value="Number(k)">{{ v.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="故障描述" prop="description">
          <el-input v-model="createForm.description" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请描述故障现象和诉求" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">提交</el-button>
      </template>
    </el-dialog>

    <!-- 受理 -->
    <el-dialog v-model="acceptVisible" title="受理工单" width="420px">
      <p class="muted">工单 {{ current?.order_no }}</p>
      <el-form label-width="80px">
        <el-form-item label="处理人">
          <el-select v-model="acceptForm.handlerId" filterable placeholder="选择维修人员" style="width: 100%">
            <el-option v-for="p in staff" :key="p.person_id" :label="`${p.name} · ${p.position || ''}`" :value="p.person_id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="acceptVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAccept">确认受理</el-button>
      </template>
    </el-dialog>

    <!-- 完成 -->
    <el-dialog v-model="finishVisible" title="完成工单" width="480px">
      <p class="muted">工单 {{ current?.order_no }}</p>
      <el-input v-model="finishForm.handleResult" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="填写维修结果、更换配件等" />
      <template #footer>
        <el-button @click="finishVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitFinish">确认完成</el-button>
      </template>
    </el-dialog>

    <!-- 取消 -->
    <el-dialog v-model="cancelVisible" title="取消工单" width="480px">
      <p class="muted">工单 {{ current?.order_no }}</p>
      <el-input v-model="cancelForm.cancelReason" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="请填写取消原因" />
      <template #footer>
        <el-button @click="cancelVisible = false">返回</el-button>
        <el-button type="danger" :loading="submitting" @click="submitCancel">确认取消</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="工单详情" width="640px">
      <el-descriptions v-if="current" :column="2" border size="small">
        <el-descriptions-item label="报修单号">{{ current.order_no }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <StatusTag :value="current.repair_status" :map="REPAIR_STATUS" />
        </el-descriptions-item>
        <el-descriptions-item label="报修人">{{ current.reporter_name }}</el-descriptions-item>
        <el-descriptions-item label="处理人">{{ current.handler_name || '—' }}</el-descriptions-item>
        <el-descriptions-item label="报修地点">{{ current.location }}</el-descriptions-item>
        <el-descriptions-item label="故障类型">{{ current.fault_type }}</el-descriptions-item>
        <el-descriptions-item label="紧急程度">{{ URGENCY[current.urgency]?.label }}</el-descriptions-item>
        <el-descriptions-item label="报修时间">{{ formatDateTime(current.reported_at) }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ formatDateTime(current.finished_at) }}</el-descriptions-item>
        <el-descriptions-item label="取消时间">{{ formatDateTime(current.cancelled_at) }}</el-descriptions-item>
        <el-descriptions-item label="故障描述" :span="2">{{ current.description }}</el-descriptions-item>
        <el-descriptions-item label="处理结果" :span="2">{{ current.handle_result || '—' }}</el-descriptions-item>
        <el-descriptions-item label="取消原因" :span="2">{{ current.cancel_reason || '—' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import StatusTag from '../components/StatusTag.vue'
import { repairApi, metaApi } from '../api'
import { REPAIR_STATUS, URGENCY } from '../utils/dict'
import { formatDateTime } from '../utils/format'
import { session } from '../utils/session'

/** 是否后勤内部人员：只有他们能受理/完成/取消，并能看到全部工单 */
const role = computed(() => session.user?.role)
/** 学生 / 教职工：只看本人 */
const isSelfOnly = computed(() => ['学生', '教职工'].includes(role.value))
/** 部门管理员：可派发、可取消任何工单 */
const isDeptAdmin = computed(() => role.value === '部门管理员')
/** 受理（派单）只有办公室 */
const isOffice = computed(() => role.value === '部门管理员' && (session.user?.department || '').includes('办公室'))
/** 能看全校工单：部门管理员、财务、系统管理员 */
const showReporterFilter = computed(() =>
  ['部门管理员', '系统管理员'].includes(role.value)
)

/** 完成：只有该工单的处理人本人 */
function canFinish(row) {
  return row.handler_id === session.user?.personId
}

/** 取消：报修人本人（未受理）或部门管理员 */
function canCancel(row) {
  if (row.repair_status !== 0 && row.repair_status !== 1) return false
  if (isOffice.value) return true
  return row.repair_status === 0 && row.reporter_id === session.user?.personId
}

// ---------------- 列表 ----------------
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const persons = ref([])
const staff = ref([])
const faultTypes = ref([])

const query = reactive({ orderNo: '', status: null, reporterId: null, page: 1, size: 10 })
/** 时间范围：[起, 止]，null 表示不限 */
const dateRange = ref(null)

async function fetchList() {
  loading.value = true
  try {
    const data = await repairApi.list({
      orderNo: query.orderNo || undefined,
      status: query.status ?? undefined,
      reporterId: query.reporterId ?? undefined,
      dateFrom: dateRange.value?.[0],
      dateTo: dateRange.value?.[1],
      page: query.page,
      size: query.size
    })
    rows.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

function reload() {
  query.page = 1
  fetchList()
}

function reset() {
  query.orderNo = ''
  query.status = null
  query.reporterId = null
  dateRange.value = null
  reload()
}

// ---------------- 新建 ----------------
const createVisible = ref(false)
const submitting = ref(false)
const createRef = ref(null)
const createForm = reactive({ reporterId: null, location: '', faultType: '', description: '', urgency: 1 })
const createRules = {
  reporterId: [{ required: true, message: '请选择报修人', trigger: 'change' }],
  location: [{ required: true, message: '请填写报修地点', trigger: 'blur' }],
  faultType: [{ required: true, message: '请选择故障类型', trigger: 'change' }],
  description: [{ required: true, message: '请填写故障描述', trigger: 'blur' }]
}

function openCreate() {
  createForm.reporterId = session.user?.personId ?? null
  createForm.location = ''
  createForm.faultType = ''
  createForm.description = ''
  createForm.urgency = 1
  createVisible.value = true
}

async function submitCreate() {
  const ok = await createRef.value.validate().catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    const created = await repairApi.create({ ...createForm })
    ElMessage.success(`工单已创建：${created.order_no}`)
    createVisible.value = false
    reload()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

// ---------------- 受理 / 完成 / 取消 ----------------
const current = ref(null)
const acceptVisible = ref(false)
const finishVisible = ref(false)
const cancelVisible = ref(false)
const acceptForm = reactive({ handlerId: null })
const finishForm = reactive({ handleResult: '' })
const cancelForm = reactive({ cancelReason: '' })

function openDetail(row) {
  current.value = row
  detailVisible.value = true
}
const detailVisible = ref(false)

function openAccept(row) {
  current.value = row
  acceptForm.handlerId = null
  acceptVisible.value = true
}

function openFinish(row) {
  current.value = row
  finishForm.handleResult = ''
  finishVisible.value = true
}

function openCancel(row) {
  current.value = row
  cancelForm.cancelReason = ''
  cancelVisible.value = true
}

async function submitAccept() {
  if (!acceptForm.handlerId) {
    ElMessage.warning('请选择处理人')
    return
  }
  submitting.value = true
  try {
    await repairApi.changeStatus(current.value.repair_id, { status: 1, handlerId: acceptForm.handlerId })
    ElMessage.success('已受理')
    acceptVisible.value = false
    fetchList()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function submitFinish() {
  if (!finishForm.handleResult.trim()) {
    ElMessage.warning('请填写处理结果')
    return
  }
  submitting.value = true
  try {
    await repairApi.changeStatus(current.value.repair_id, { status: 2, handleResult: finishForm.handleResult })
    ElMessage.success('工单已完成')
    finishVisible.value = false
    fetchList()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function submitCancel() {
  if (!cancelForm.cancelReason.trim()) {
    ElMessage.warning('请填写取消原因')
    return
  }
  submitting.value = true
  try {
    await repairApi.changeStatus(current.value.repair_id, { status: 3, cancelReason: cancelForm.cancelReason })
    ElMessage.success('工单已取消')
    cancelVisible.value = false
    fetchList()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  fetchList()
  try {
    const [ps, ds] = await Promise.all([metaApi.persons(), metaApi.dictItems('fault_type')])
    persons.value = (ps || []).filter((p) =>
      // 后勤员工只能看到/选择本部门的人；管理部门看全部
      showReporterFilter.value || p.department === session.user?.department)
    staff.value = (ps || []).filter((p) => p.person_category === '后勤员工')
    faultTypes.value = ds || []
  } catch (e) {
    ElMessage.error(e.message)
  }
})
</script>

<style scoped>
.dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 6px;
  vertical-align: middle;
}

.pager {
  margin-top: 14px;
  justify-content: flex-end;
}

.self-reporter {
  padding: 0 11px;
  line-height: 32px;
  background: #f5f7fa;
  border-radius: 4px;
  width: 100%;
  font-size: 14px;
}
</style>
