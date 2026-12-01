<template>
  <div class="page">
    <div class="panel">
      <div class="filter-bar">
        <el-select v-model="query.status" placeholder="全部状态" clearable>
          <el-option v-for="(v, k) in REQUISITION_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
        <el-select v-model="query.department" placeholder="全部部门" clearable filterable :disabled="role === '后勤员工'">
          <el-option v-for="d in departments" :key="d" :label="d" :value="d" />
        </el-select>
        <el-date-picker
          v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
          range-separator="至" start-placeholder="申请起" end-placeholder="申请止"
          style="width: 250px"
        />
        <el-checkbox v-model="onlyMine" @change="reload">只看我的</el-checkbox>
        <el-button type="primary" :icon="Search" @click="reload">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
        <span class="spacer"></span>
        <el-button v-if="canCreate" type="success" :icon="Plus" @click="openCreate">新建申领</el-button>
      </div>

      <el-table
        :data="rows"
        v-loading="loading"
        stripe
        row-key="requisition_id"
        style="width: 100%"
        @expand-change="onExpand"
      >
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="detail-box">
              <el-table :data="itemsMap[row.requisition_id] || []" size="small" border>
                <el-table-column prop="item_name" label="物品名称" min-width="160" />
                <el-table-column prop="spec" label="规格" width="140" />
                <el-table-column prop="unit" label="单位" width="70" />
                <el-table-column prop="quantity" label="申领数量" width="100" />
                <el-table-column prop="stock_qty" label="当前库存" width="100" />
              </el-table>
              <div v-if="row.remark" class="remark muted">备注：{{ row.remark }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="requisition_no" label="申领单号" width="165" />
        <el-table-column prop="applicant_name" label="申领人" width="90" />
        <el-table-column prop="department" label="部门" width="130" />
        <el-table-column prop="purpose" label="申领用途" min-width="180" show-overflow-tooltip />
        <el-table-column prop="item_count" label="明细" width="70" align="center" />
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <StatusTag :value="row.requisition_status" :map="REQUISITION_STATUS" />
          </template>
        </el-table-column>
        <el-table-column label="核对" width="130">
          <template #default="{ row }">
            <div class="check-line">
              <span class="muted">计划</span>
              <StatusTag :value="row.plan_check_status" :map="CHECK_STATUS" />
            </div>
            <div class="check-line">
              <span class="muted">预算</span>
              <StatusTag :value="row.budget_check_status" :map="CHECK_STATUS" />
            </div>
          </template>
        </el-table-column>
        <el-table-column label="申请日期" width="110">
          <template #default="{ row }">{{ formatDate(row.apply_date) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.requisition_status === 0 && isOffice"
              link
              type="primary"
              @click="openApprove(row)"
            >审批</el-button>
            <el-button
              v-if="row.requisition_status === 1 && row.plan_check_status === 0 && isPlan"
              link
              type="primary"
              @click="openCheck(row, 'plan')"
            >计划核对</el-button>
            <el-button
              v-if="row.requisition_status === 1 && row.budget_check_status === 0 && isFinance"
              link
              type="primary"
              @click="openCheck(row, 'budget')"
            >预算核对</el-button>
            <el-button
              v-if="canCancel(row)"
              link
              type="danger"
              @click="onCancel(row)"
            >取消</el-button>
            <span v-if="row.requisition_status === 2" class="muted done-tip">已移交物资管理</span>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        class="pager"
        @current-change="fetchList"
        @size-change="reload"
      />
    </div>

    <!-- 新建申领 -->
    <el-dialog v-model="createVisible" title="新建申领单" width="720px" destroy-on-close>
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="申领人" prop="applicantId">
              <el-select v-model="createForm.applicantId" filterable placeholder="请选择" style="width: 100%" @change="onApplicantChange">
                <el-option v-for="p in persons" :key="p.person_id" :label="`${p.name}（${p.person_code}）`" :value="p.person_id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属部门" prop="department">
              <el-input v-model="createForm.department" placeholder="领用部门" :disabled="role === '后勤员工'" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="申领用途" prop="purpose">
          <el-input v-model="createForm.purpose" maxlength="200" show-word-limit placeholder="如 教学楼A区日常保洁消耗品补充" />
        </el-form-item>

        <el-divider content-position="left">申领明细</el-divider>

        <div v-for="(item, idx) in createForm.items" :key="idx" class="item-row">
          <el-select
            v-model="item.itemId"
            filterable
            placeholder="选择消耗品"
            style="flex: 1"
            @change="(v) => onItemChange(idx, v)"
          >
            <el-option
              v-for="c in consumables"
              :key="c.consumable_id"
              :label="`${c.item_name}（库存 ${c.stock_qty} ${c.unit}）`"
              :value="c.consumable_id"
            />
          </el-select>
          <span class="unit muted">{{ item.unit }}</span>
          <el-input-number v-model="item.quantity" :min="0.01" :max="99999" :precision="2" :controls="false" style="width: 120px" />
          <el-button link type="danger" :icon="Delete" @click="removeItem(idx)" :disabled="createForm.items.length === 1" />
        </div>
        <el-button link type="primary" :icon="Plus" @click="addItem">添加一行</el-button>
        <div class="total-line muted">
          合计 {{ createForm.items.length }} 项 / {{ totalQty }} 件
        </div>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">提交申领</el-button>
      </template>
    </el-dialog>

    <!-- 审批 -->
    <el-dialog v-model="approveVisible" title="审批申领单" width="440px">
      <p class="muted">{{ current?.requisition_no }} · {{ current?.applicant_name }}</p>
      <el-form label-width="90px">
        <el-form-item label="审批结果">
          <el-radio-group v-model="approveForm.pass">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="!approveForm.pass" label="驳回理由">
          <el-input v-model="approveForm.reason" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApprove">确认审批</el-button>
      </template>
    </el-dialog>

    <!-- 核对（计划 / 预算） -->
    <el-dialog v-model="checkVisible" :title="checkType === 'plan' ? '计划核对' : '预算核对'" width="480px">
      <p class="muted">{{ current?.requisition_no }}</p>
      <el-form label-width="80px">
        <el-form-item label="核对人">
          <el-select v-model="checkForm.checkBy" filterable style="width: 100%">
            <el-option v-for="p in checkerOptions" :key="p.person_id" :label="`${p.name} · ${p.department || ''}`" :value="p.person_id" />
          </el-select>
        </el-form-item>
        <el-form-item label="核对结果">
          <el-radio-group v-model="checkForm.pass">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">退回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="意见">
          <el-input v-model="checkForm.remark" type="textarea" :rows="2" maxlength="200" show-word-limit :placeholder="checkForm.pass ? '选填' : '退回时必填原因'" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="checkVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCheck">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import StatusTag from '../components/StatusTag.vue'
import { requisitionApi, metaApi } from '../api'
import { CHECK_STATUS, REQUISITION_STATUS } from '../utils/dict'
import { formatDate } from '../utils/format'
import { session } from '../utils/session'

// ---------------- 当前身份与可执行动作 ----------------
const role = computed(() => session.user?.role)
/** 审批、计划核对：部门管理员 */
const isDeptAdmin = computed(() => role.value === '部门管理员')
/** 预算核对：财务室的人（不是独立角色，按部门判断） */
const isFinance = computed(() => session.user?.department === '财务室')
/** 审批：仅办公室 */
const isOffice = computed(() => (session.user?.department || '').includes('办公室') && role.value !== '系统管理员')
/** 计划核对：仅计划管理科 */
const isPlan = computed(() => (session.user?.department || '').includes('计划管理科') && role.value === '部门管理员')
/** 提交申领：后勤员工、部门管理员 */
const canCreate = computed(() => ['后勤员工', '部门管理员'].includes(role.value))

/** 取消：申领人本人（未生成最终单前）或部门管理员 */
function canCancel(row) {
  const st = row.requisition_status
  if (st !== 0 && st !== 1) return false
  return row.applicant_id === session.user?.personId
}

// ---------------- 列表 ----------------
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const departments = ref([])
const persons = ref([])
const staff = ref([])
/** 可做"单位负责人审批"的人：与后端 canApproveRequisition 完全一致 —— 岗位含 主任/科长/处长，且不是财务室 */
const approverOptions = computed(() =>
  staff.value.filter(
    (p) => /主任|科长|处长/.test(p.position || '') && !(p.department || '').includes('财务室')
  )
)
/** 计划核对：计划管理科 */
const planCheckerOptions = computed(() => staff.value.filter((p) => p.department === '计划管理科'))
/** 预算核对：财务室 */
const budgetCheckerOptions = computed(() => staff.value.filter((p) => p.department === '财务室'))
/** 当前核对弹窗该列哪些人 */
const checkerOptions = computed(() =>
  checkType.value === 'plan' ? planCheckerOptions.value : budgetCheckerOptions.value
)
const consumables = ref([])
const itemsMap = reactive({})

const query = reactive({ status: null, department: '', page: 1, size: 10 })
/** 只看本人提交的申领 */
const onlyMine = ref(false)
/** 时间范围：[起, 止]，null 表示不限 */
const dateRange = ref(null)

async function fetchList() {
  loading.value = true
  try {
    const data = await requisitionApi.list({
      status: query.status ?? undefined,
      department: query.department || undefined,
      applicantId: onlyMine.value ? session.user?.personId : undefined,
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
  query.status = null
  query.department = ''
  dateRange.value = null
  reload()
}

/** 展开行时才拉明细，避免一次查全部 */
async function onExpand(row, expandedRows) {
  const opened = expandedRows.some((r) => r.requisition_id === row.requisition_id)
  if (!opened || itemsMap[row.requisition_id]) return
  try {
    const detail = await requisitionApi.detail(row.requisition_id)
    itemsMap[row.requisition_id] = detail.items || []
  } catch (e) {
    ElMessage.error(e.message)
  }
}

// ---------------- 新建 ----------------
const createVisible = ref(false)
const submitting = ref(false)
const createRef = ref(null)
const createForm = reactive({ applicantId: null, department: '', purpose: '', items: [] })
const createRules = {
  applicantId: [{ required: true, message: '请选择申领人', trigger: 'change' }],
  department: [{ required: true, message: '请填写部门', trigger: 'blur' }],
  purpose: [{ required: true, message: '请填写申领用途', trigger: 'blur' }]
}

const totalQty = computed(() =>
  createForm.items.reduce((s, i) => s + Number(i.quantity || 0), 0).toFixed(2)
)

function addItem() {
  createForm.items.push({ itemId: null, quantity: 1, unit: '' })
}

function removeItem(idx) {
  createForm.items.splice(idx, 1)
}

function onItemChange(idx, id) {
  const c = consumables.value.find((x) => x.consumable_id === id)
  createForm.items[idx].unit = c ? c.unit : ''
}

function onApplicantChange(id) {
  const p = persons.value.find((x) => x.person_id === id)
  if (p && !createForm.department) createForm.department = p.department || ''
}

function openCreate() {
  createForm.applicantId = session.user?.personId ?? null
  createForm.department = role.value === '后勤员工' ? (session.user?.department || '') : ''
  createForm.purpose = ''
  createForm.items = []
  addItem()
  createVisible.value = true
}

async function submitCreate() {
  const ok = await createRef.value.validate().catch(() => false)
  if (!ok) return
  const items = createForm.items.filter((i) => i.itemId && Number(i.quantity) > 0)
  if (!items.length) {
    ElMessage.warning('请至少添加一条有效明细')
    return
  }
  submitting.value = true
  try {
    const created = await requisitionApi.create({
      applicantId: createForm.applicantId,
      department: createForm.department,
      purpose: createForm.purpose,
      items: items.map((i) => ({ itemType: 1, itemId: i.itemId, quantity: Number(i.quantity) }))
    })
    ElMessage.success(`申领单已创建：${created.requisition_no}`)
    createVisible.value = false
    reload()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

// ---------------- 审批 / 核对 / 取消 ----------------
const current = ref(null)
const approveVisible = ref(false)
const checkVisible = ref(false)
const checkType = ref('plan')
const approveForm = reactive({ pass: true, reason: '' })
const checkForm = reactive({ checkBy: null, pass: true, remark: '' })

function openApprove(row) {
  current.value = row
  approveForm.pass = true
  approveForm.reason = ''
  approveVisible.value = true
}

async function submitApprove() {
  if (!approveForm.pass && !approveForm.reason.trim()) {
    ElMessage.warning('驳回时必须填写理由')
    return
  }
  submitting.value = true
  try {
    await requisitionApi.approve(current.value.requisition_id, { pass: approveForm.pass, reason: approveForm.reason })
    ElMessage.success(approveForm.pass ? '已通过' : '已驳回')
    approveVisible.value = false
    fetchList()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

function openCheck(row, type) {
  current.value = row
  checkType.value = type
  checkForm.checkBy = session.user?.personId ?? null
  checkForm.pass = true
  checkForm.remark = ''
  checkVisible.value = true
}

async function submitCheck() {
  if (!checkForm.checkBy) {
    ElMessage.warning('请选择核对人')
    return
  }
  if (!checkForm.pass && !checkForm.remark.trim()) {
    ElMessage.warning('退回时必须填写原因')
    return
  }
  submitting.value = true
  try {
    const body = { checkBy: checkForm.checkBy, pass: checkForm.pass, remark: checkForm.remark }
    if (checkType.value === 'plan') {
      await requisitionApi.planCheck(current.value.requisition_id, body)
    } else {
      await requisitionApi.budgetCheck(current.value.requisition_id, body)
    }
    ElMessage.success(checkForm.pass ? '核对通过' : '已退回')
    checkVisible.value = false
    delete itemsMap[current.value.requisition_id]
    fetchList()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function onCancel(row) {
  try {
    await ElMessageBox.confirm(`确认取消申领单 ${row.requisition_no}？`, '取消确认', { type: 'warning' })
    await requisitionApi.cancel(row.requisition_id)
    ElMessage.success('已取消')
    fetchList()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作失败')
  }
}

onMounted(async () => {
  fetchList()
  try {
    const [ds, ps, cs] = await Promise.all([
      metaApi.departments(),
      metaApi.persons(),
      metaApi.consumables()
    ])
    departments.value = ds || []
    persons.value = ps || []
    // 核对人 / 审批人候选必须包含「部门管理员」：
    // 财务室只1个负责人（其余是会计）、计划管理科只1个科长，若只取后勤员工，
    // 默认的当前用户（负责人/科长）不在选项里，下拉会显示成裸的 person_id
    staff.value = (ps || []).filter(
      (p) => p.person_category === '后勤员工' || p.person_category === '部门管理员'
    )
    consumables.value = cs || []
  } catch (e) {
    ElMessage.error(e.message)
  }
})
</script>

<style scoped>
.detail-box {
  padding: 10px 20px 14px 48px;
  background: #fafafa;
}

.remark {
  margin-top: 8px;
  font-size: 12.5px;
}

.check-line {
  display: flex;
  gap: 4px;
  align-items: center;
  font-size: 12px;
  line-height: 1.7;
}

.pager {
  margin-top: 14px;
  justify-content: flex-end;
}

.item-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.unit {
  width: 40px;
  font-size: 12px;
}

.total-line {
  margin-top: 8px;
  font-size: 12.5px;
}
</style>
