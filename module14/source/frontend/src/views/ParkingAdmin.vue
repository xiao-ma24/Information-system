<template>
  <div class="page">
    <div class="panel">
      <h3 class="panel-title"><el-icon><Van /></el-icon> 车辆管理（办公室）</h3>
      <el-tabs v-model="tab">
        <el-tab-pane label="出入与缴费记录" name="records">
          <div class="toolbar">
            <el-input v-model="plate" placeholder="车牌号" clearable style="width: 150px" />
            <el-date-picker v-model="dates" type="daterange" value-format="YYYY-MM-DD"
                            start-placeholder="开始日期" end-placeholder="结束日期" style="width: 250px" />
            <el-button type="primary" :icon="Search" @click="loadRecords">查询</el-button>
          </div>
          <el-table :data="records" v-loading="loading" stripe empty-text="没有记录">
            <el-table-column prop="plate_no" label="车牌号" width="110" />
            <el-table-column prop="owner_name" label="车主" width="90" />
            <el-table-column prop="owner_dept" label="部门" min-width="130" />
            <el-table-column prop="entry_time" label="入场" min-width="160" />
            <el-table-column prop="exit_time" label="离场" min-width="160" />
            <el-table-column label="收费" width="90">
              <template #default="{ row }">¥{{ Number(row.fee || 0).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column prop="pay_status" label="缴费状态" width="100" />
          </el-table>
          <el-pagination v-if="total > size" :current-page="page" :page-size="size" :total="total"
                         layout="total, prev, pager, next" @update:current-page="changePage" />
        </el-tab-pane>

        <el-tab-pane label="包年车辆" name="permits">
          <div class="toolbar">
            <el-button type="success" :icon="Plus" @click="openCreate">新增包年车辆</el-button>
          </div>
          <el-table :data="permits" v-loading="permitLoading" stripe empty-text="还没有包年车辆">
            <el-table-column prop="plate_no" label="车牌号" width="120" />
            <el-table-column prop="owner_name" label="车主" width="100" />
            <el-table-column prop="owner_dept" label="部门" min-width="150" />
            <el-table-column prop="valid_from" label="生效日期" width="120" />
            <el-table-column prop="valid_to" label="截止日期" width="120" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 && row.valid_to ? 'success' : (row.status === 1 ? 'info' : 'warning')" size="small">
                  {{ row.status === 1 ? (row.valid_to ? '生效' : '已登记') : (row.valid_to ? '待缴费' : '待办理') }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button link type="danger" @click="removePermit(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="createVisible" title="新增包年车辆" width="480px">
      <el-form label-width="90px">
        <el-form-item label="车牌号"><el-select v-model="form.plateNo" filterable placeholder="选择老师已登记的车牌" style="width: 100%"><el-option v-for="v in teacherVehicles" :key="v.plate_no" :label="v.plate_no + ' · ' + v.owner_name" :value="v.plate_no" /></el-select></el-form-item>
        <el-form-item label="车主"><el-input :model-value="ownerName" disabled placeholder="选择车牌后自动带出" /></el-form-item>
        <el-form-item label="生效日期">
          <el-date-picker v-model="form.validFrom" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="截止日期">
          <el-date-picker v-model="form.validTo" type="date" value-format="YYYY-MM-DD" style="width: 100%" disabled />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { parkingAdminApi, metaApi } from '../api'

const tab = ref('records')
const records = ref([]), permits = ref([]), owners = ref([]), teacherVehicles = ref([])
const plate = ref(''), dates = ref(null)
const page = ref(1), size = ref(20), total = ref(0)
const loading = ref(false), permitLoading = ref(false), saving = ref(false)
const createVisible = ref(false)
const form = reactive({ plateNo: null, ownerPersonId: null, validFrom: '', validTo: '' })
const ownerName = computed(() => {
  const v = teacherVehicles.value.find(x => x.plate_no === form.plateNo)
  return v ? v.owner_name + '（' + (v.department || '') + '）' : ''
})
watch(() => form.validFrom, (v) => {
  if (!v) { form.validTo = ''; return }
  const d = new Date(v)
  d.setFullYear(d.getFullYear() + 1)
  d.setDate(d.getDate() - 1)
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  form.validTo = d.getFullYear() + '-' + m + '-' + day
})

async function loadRecords() {
  loading.value = true
  try {
    const r = await parkingAdminApi.records({
      plate: plate.value || undefined, dateFrom: dates.value?.[0], dateTo: dates.value?.[1],
      page: page.value, size: size.value
    })
    records.value = r.list; total.value = r.total
  } catch (e) { ElMessage.error(e.message) } finally { loading.value = false }
}
function changePage(v) { page.value = v; loadRecords() }

async function loadPermits() {
  permitLoading.value = true
  try { permits.value = (await parkingAdminApi.permits()) || [] }
  catch (e) { ElMessage.error(e.message) } finally { permitLoading.value = false }
}

function openCreate() {
  form.plateNo = null; form.ownerPersonId = null; form.validFrom = ''; form.validTo = ''
  createVisible.value = true
}
async function save() {
  saving.value = true
  try {
    await parkingAdminApi.createPermit({ ...form })
    ElMessage.success('已新增包年车辆，并生成一年租车位费账单')
    createVisible.value = false
    await loadPermits()
  } catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
async function removePermit(row) {
  await ElMessageBox.confirm(`删除/停用 ${row.plate_no} 的包年记录？`, '确认').catch(() => Promise.reject())
  try {
    await parkingAdminApi.deletePermit(row.permit_id)
    ElMessage.success('已删除')
    await loadPermits()
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(async () => {
  loadRecords(); loadPermits()
  try { teacherVehicles.value = (await parkingAdminApi.teacherVehicles()) || [] } catch { /* 下拉失败不影响列表 */ }
})
</script>

<style scoped>
.page { display: grid; gap: 20px; }
.panel { background: #fff; border-radius: 8px; padding: 24px; }
.toolbar { display: flex; flex-wrap: wrap; gap: 12px; margin: 8px 0 16px; }
.el-pagination { margin-top: 16px; justify-content: flex-end; }
</style>
