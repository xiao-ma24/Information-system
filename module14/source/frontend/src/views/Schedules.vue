<template>
  <div class="page">
    <div class="panel">
      <div class="filter-bar">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 260px"
        />
        <el-select v-model="query.personId" placeholder="全部人员" clearable filterable :disabled="onlyMine">
          <el-option v-for="p in staff" :key="p.person_id" :label="`${p.name} · ${p.position || ''}`" :value="p.person_id" />
        </el-select>
        <el-select v-model="query.status" placeholder="全部状态" clearable>
          <el-option v-for="(v, k) in SCHEDULE_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
        <el-checkbox v-model="onlyMine" @change="reload">只看我的</el-checkbox>
        <el-checkbox v-if="role === '后勤员工'" v-model="pendingOnly" @change="reload">只看待确认</el-checkbox>
        <el-button type="primary" :icon="Search" @click="reload">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
        <span class="spacer"></span>
        <el-upload :auto-upload="false" :show-file-list="false" accept=".xlsx,.xls" :on-change="onImportFile" style="display:inline-block;margin-right:8px"><el-button v-if="isOffice" :icon="Upload">导入 Excel</el-button></el-upload>
        <el-button v-if="isOffice" :icon="Download" @click="downloadTemplate">下载模板</el-button>
        <el-button v-if="isOffice" type="success" :icon="Plus" @click="openCreate">新建排班</el-button>
      </div>

      <el-table :data="rows" v-loading="loading" stripe style="width: 100%">
        <el-table-column label="日期" width="115">
          <template #default="{ row }">{{ formatDate(row.work_date) }}</template>
        </el-table-column>
        <el-table-column prop="person_name" label="人员" width="90" />
        <el-table-column prop="position" label="岗位" width="90" />
        <el-table-column prop="shift_type" label="班次" width="80" />
        <el-table-column label="工作时间" width="130">
          <template #default="{ row }">{{ row.start_time }} - {{ row.end_time }}</template>
        </el-table-column>
        <el-table-column prop="work_area" label="工作区域" min-width="140" />
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <StatusTag :value="row.schedule_status" :map="SCHEDULE_STATUS" />
          </template>
        </el-table-column>
        <el-table-column prop="creator_name" label="创建人" width="90" />
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.schedule_status === 0 && isOwner(row)"
              link
              type="success"
              @click="changeStatus(row, 1)"
            >确认</el-button>
            <el-button
              v-if="row.schedule_status !== 2 && isOwner(row)"
              link
              type="warning"
              @click="changeStatus(row, 2)"
            >取消</el-button>
            <el-button v-if="isOffice" link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        class="pager"
        @current-change="fetchList"
        @size-change="reload"
      />
    </div>

    <!-- 每日汇总 -->
    <div class="panel">
      <h3 class="panel-title">
        <el-icon><DataAnalysis /></el-icon> 每日排班人数汇总
        <el-button link type="primary" :icon="Refresh" @click="loadSummary">刷新</el-button>
      </h3>
      <el-table :data="summary" size="small" border style="width: 100%">
        <el-table-column label="日期" width="130">
          <template #default="{ row }">{{ formatDate(row.work_date) }}</template>
        </el-table-column>
        <el-table-column prop="total" label="总排班" width="100" />
        <el-table-column prop="morning" label="早班" width="100" />
        <el-table-column prop="afternoon" label="中班" width="100" />
        <el-table-column prop="night" label="晚班" width="100" />
      </el-table>
    </div>

    <!-- 新建排班 -->
    <el-dialog v-model="createVisible" title="新建排班" width="520px" destroy-on-close>
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-width="90px">
        <el-form-item label="人员" prop="personId">
          <el-select v-model="createForm.personId" filterable placeholder="请选择" style="width: 100%">
            <el-option v-for="p in staff" :key="p.person_id" :label="`${p.name} · ${p.department || ''}`" :value="p.person_id" />
          </el-select>
        </el-form-item>
        <el-form-item label="排班日期" prop="workDate">
          <el-date-picker v-model="createForm.workDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
        </el-form-item>
        <el-form-item label="班次" prop="shiftType">
          <el-radio-group v-model="createForm.shiftType" @change="onShiftChange">
            <el-radio v-for="s in SHIFTS" :key="s" :value="s">{{ s }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="开始时间" prop="startTime">
          <el-time-picker v-model="createForm.startTime" value-format="HH:mm:ss" placeholder="开始" style="width: 48%" />
          <span style="margin: 0 4%">至</span>
          <el-time-picker v-model="createForm.endTime" value-format="HH:mm:ss" placeholder="结束" style="width: 48%" />
        </el-form-item>
        <el-form-item label="工作区域" prop="workArea">
          <el-input v-model="createForm.workArea" maxlength="50" placeholder="如 教学楼A区、1号楼值班室" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import * as XLSX from 'xlsx'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import StatusTag from '../components/StatusTag.vue'
import { metaApi, scheduleApi } from '../api'
import { SCHEDULE_STATUS, SHIFTS } from '../utils/dict'
import { formatDate } from '../utils/format'
import { session } from '../utils/session'

/** 班次默认时间，选班次时自动填 */
const SHIFT_TIME = {
  早班: ['08:00:00', '12:00:00'],
  中班: ['12:00:00', '18:00:00'],
  晚班: ['18:00:00', '22:00:00']
}

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const role = computed(() => session.user?.role)
/** 编制 / 删除 / 取消排班：部门管理员 */
const isDeptAdmin = computed(() => role.value === '部门管理员')
/** 办公室：排班的主管科室，只有他们能编制和删除 */
const isOffice = computed(() => role.value !== '系统管理员' && (session.user?.department || '').includes('办公室'))
/** 确认排班：只能确认自己的 */
function isOwner(row) {
  return row.person_id === session.user?.personId
}

const staff = ref([])
const summary = ref([])
const dateRange = ref(defaultRange())

const query = reactive({ personId: null, status: null, page: 1, size: 20 })
/** 后勤员工默认只看自己，便于看到「确认」按钮 */
const onlyMine = ref(session.user?.role === '后勤员工')
/** 后勤员工默认只看待自己确认的班次，避免被日期范围过滤掉 */
const pendingOnly = ref(session.user?.role === '后勤员工')

function defaultRange() {
  const now = new Date()
  const fmt = (d) => d.toISOString().slice(0, 10)
  const start = new Date(now.getTime() - 3 * 86400000)
  const end = new Date(now.getTime() + 7 * 86400000)
  return [fmt(start), fmt(end)]
}

async function fetchList() {
  loading.value = true
  try {
    const data = await scheduleApi.list({
      dateFrom: pendingOnly.value ? undefined : dateRange.value?.[0],
      dateTo: pendingOnly.value ? undefined : dateRange.value?.[1],
      personId: onlyMine.value ? session.user?.personId : (query.personId ?? undefined),
      status: pendingOnly.value ? 0 : (query.status ?? undefined),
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

async function loadSummary() {
  if (!dateRange.value) return
  try {
    summary.value = await scheduleApi.daily(dateRange.value[0], dateRange.value[1])
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function reload() {
  query.page = 1
  fetchList()
  loadSummary()
}

function reset() {
  query.personId = null
  query.status = null
  dateRange.value = defaultRange()
  reload()
}

// ---------------- 状态操作 ----------------
async function changeStatus(row, status) {
  const label = status === 1 ? '确认' : '取消'
  try {
    await ElMessageBox.confirm(`确认${label}该条排班？`, '操作确认', { type: 'warning' })
    await scheduleApi.changeStatus(row.schedule_id, status)
    ElMessage.success(`已${label}`)
    fetchList()
    loadSummary()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作失败')
  }
}

async function onDelete(row) {
  try {
    await ElMessageBox.confirm('删除后不可恢复，确认删除？', '删除确认', { type: 'warning' })
    await scheduleApi.remove(row.schedule_id)
    ElMessage.success('已删除')
    fetchList()
    loadSummary()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作失败')
  }
}

// ---------------- 新建 ----------------
const createVisible = ref(false)
const submitting = ref(false)
const createRef = ref(null)
const createForm = reactive({
  personId: null,
  workDate: new Date().toISOString().slice(0, 10),
  shiftType: '早班',
  startTime: SHIFT_TIME['早班'][0],
  endTime: SHIFT_TIME['早班'][1],
  workArea: ''
})

const createRules = {
  personId: [{ required: true, message: '请选择人员', trigger: 'change' }],
  workDate: [{ required: true, message: '请选择日期', trigger: 'change' }],
  shiftType: [{ required: true, message: '请选择班次', trigger: 'change' }],
  workArea: [{ required: true, message: '请填写工作区域', trigger: 'blur' }]
}

function onShiftChange(v) {
  const t = SHIFT_TIME[v]
  if (t) {
    createForm.startTime = t[0]
    createForm.endTime = t[1]
  }
}

function openCreate() {
  createForm.personId = null
  createForm.workDate = new Date().toISOString().slice(0, 10)
  createForm.shiftType = '早班'
  createForm.startTime = SHIFT_TIME['早班'][0]
  createForm.endTime = SHIFT_TIME['早班'][1]
  createForm.workArea = ''
  createVisible.value = true
}

async function submitCreate() {
  const ok = await createRef.value.validate().catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    await scheduleApi.create({
      personId: createForm.personId,
      workDate: createForm.workDate,
      shiftType: createForm.shiftType,
      startTime: createForm.startTime,
      endTime: createForm.endTime,
      workArea: createForm.workArea
    })
    ElMessage.success('排班已创建')
    createVisible.value = false
    reload()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

function downloadTemplate() {
  const data = [
    ['工号', '日期', '班次', '开始时间', '结束时间', '工作区域'],
    ['1002', '2026-12-01', '早班', '08:00:00', '12:00:00', '教学楼A区'],
    ['1003', '2026-12-01', '中班', '12:00:00', '16:00:00', '教学楼A区']
  ]
  const ws = XLSX.utils.aoa_to_sheet(data)
  const wb = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(wb, ws, '排班')
  XLSX.writeFile(wb, '排班导入模板.xlsx')
}

async function onImportFile(file) {
  try {
    const buf = await file.raw.arrayBuffer()
    const wb = XLSX.read(buf, { type: 'array', cellDates: true })
    const rows = XLSX.utils.sheet_to_json(wb.Sheets[wb.SheetNames[0]], { raw: false, dateNF: 'yyyy-mm-dd' })
    if (!rows.length) return ElMessage.warning('表格没有数据')
    await ElMessageBox.confirm(`解析到 ${rows.length} 条排班，确认导入？`, '导入排班', { type: 'info' })
    let ok = 0
    const errors = []
    for (const r of rows) {
      const code = String(r['工号'] || '').trim()
      const person = staff.value.find((p) => String(p.person_code) === code)
      if (!person) { errors.push(`工号 ${code} 不存在`); continue }
      try {
        await scheduleApi.create({
          personId: person.person_id, workDate: String(r['日期'] || '').slice(0, 10),
          shiftType: String(r['班次'] || '').trim(), startTime: String(r['开始时间'] || '').trim(),
          endTime: String(r['结束时间'] || '').trim(), workArea: String(r['工作区域'] || '').trim()
        })
        ok++
      } catch (e) { errors.push(`${code} ${r['日期'] || ''}：${e.message}`) }
    }
    ElMessage.success(`导入完成：成功 ${ok} 条，失败 ${errors.length} 条`)
    if (errors.length) ElMessageBox.alert(errors.slice(0, 20).join('\n'), '失败明细', { type: 'warning' })
    reload()
  } catch (e) { if (e !== 'cancel') ElMessage.error(e.message || '导入失败') }
}
onMounted(async () => {
  fetchList()
  loadSummary()
  try {
    const ps = await metaApi.persons()
    staff.value = (ps || [])
      .filter((p) => p.person_category === '后勤员工')
      // 办公室编制全校班次；其他人（含非办公室的部门管理员）只看本部门，和后端 canManageSchedule 保持一致
      .filter((p) => isOffice.value || role.value === '系统管理员'
        || p.department === session.user?.department)
  } catch (e) {
    ElMessage.error(e.message)
  }
})
</script>

<style scoped>
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
</style>
