<template>
  <div class="page">
    <el-dialog v-model="createVisible" title="新增通勤班次" width="520px">
      <el-form label-width="80px">
        <el-form-item label="日期"><el-date-picker v-model="form.workDate" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item>
        <el-form-item label="线路"><el-select v-model="form.routeId" style="width:100%"><el-option v-for="r in routes" :key="r.route_id" :label="r.start_point + ' → ' + r.end_point" :value="r.route_id" /></el-select></el-form-item>
        <el-form-item label="车辆"><el-select v-model="form.vehicleId" style="width:100%"><el-option v-for="v in vehicles" :key="v.vehicle_id" :label="v.plate_no" :value="v.vehicle_id" /></el-select></el-form-item>
        <el-form-item label="司机"><el-select v-model="form.driverId" filterable style="width:100%"><el-option v-for="p in drivers" :key="p.person_id" :label="p.name" :value="p.person_id" /></el-select></el-form-item>
        <el-form-item label="方向"><el-select v-model="form.direction" style="width:100%"><el-option label="去程" value="去程" /><el-option label="返程" value="返程" /></el-select></el-form-item>
        <el-form-item label="班次"><el-select v-model="form.slot" style="width:100%" @change="onSlotChange"><el-option v-for="s in TIME_SLOTS" :key="s.label" :label="s.label" :value="s.label" /></el-select></el-form-item>
      </el-form>
      <template #footer><el-button @click="createVisible = false">取消</el-button><el-button type="primary" @click="save">提交</el-button></template>
    </el-dialog>
    <div class="panel">
      <h3 class="panel-title"><el-icon><Van /></el-icon> 通勤校车班次</h3>
      <p class="muted">全校公开。按日期、线路、方向查询校车发车安排。</p>
      <div class="toolbar">
        <el-date-picker v-model="dates" type="daterange" value-format="YYYY-MM-DD"
                        start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" />
        <el-select v-model="routeId" placeholder="全部线路" clearable style="width: 220px">
          <el-option v-for="r in routes" :key="r.route_id" :label="`${r.start_point} → ${r.end_point}`" :value="r.route_id" />
        </el-select>
        <el-select v-model="direction" placeholder="全部方向" clearable style="width: 130px">
          <el-option label="去程" value="去程" />
          <el-option label="返程" value="返程" />
        </el-select>
        <el-button type="primary" :icon="Search" :loading="loading" @click="load">查询</el-button>
        <el-button v-if="isVehicleManager" type="success" @click="openCreate">新增班次</el-button>
      </div>

      <el-table :data="rows" v-loading="loading" stripe empty-text="该条件下没有班次">
        <el-table-column prop="work_date" label="日期" width="115" />
        <el-table-column label="线路" min-width="230">
          <template #default="{ row }">{{ row.start_point }} → {{ row.end_point }}</template>
        </el-table-column>
        <el-table-column prop="trip_direction" label="方向" width="80" />
        <el-table-column prop="departure_time" label="发车" width="90" />
        <el-table-column prop="arrive_time" label="到达" width="90" />
        <el-table-column prop="plate_no" label="车牌" width="110" />
        <el-table-column prop="driver_name" label="司机" width="90" />
        <el-table-column prop="reject_reason" label="驳回原因" width="150" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="(VEHICLE_SCHEDULE_STATUS[row.schedule_status] || {}).type || 'info'">
              {{ (VEHICLE_SCHEDULE_STATUS[row.schedule_status] || {}).label || row.schedule_status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="isOffice" label="操作" width="150">
          <template #default="{ row }">
            <el-button v-if="row.schedule_status === 0" link type="success" @click="setStatus(row, 1)">确认</el-button>
            <el-button v-if="row.schedule_status === 1" link type="primary" @click="setStatus(row, 2)">公示</el-button>
            <el-button v-if="row.schedule_status === 0 && isOffice" link type="danger" @click="reject(row)">驳回</el-button>
            <el-button v-if="row.schedule_status === 4 && isVehicleManager" link type="warning" @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { commuteApi, metaApi } from '../api'
import { VEHICLE_SCHEDULE_STATUS } from '../utils/dict'
import { session } from '../utils/session'

const rows = ref([])
const routes = ref([])
const dates = ref(null)
const routeId = ref()
const direction = ref()
const loading = ref(false)
const isVehicleManager = computed(() => session.user?.role === '部门管理员' && (session.user?.department || '').includes('车辆管理中心'))
const vehicles = ref([]), drivers = ref([])
const TIME_SLOTS = [
  { label: '07:00 - 07:45', dep: '07:00:00', arr: '07:45:00' },
  { label: '07:10 - 08:00', dep: '07:10:00', arr: '08:00:00' },
  { label: '07:30 - 08:05', dep: '07:30:00', arr: '08:05:00' },
  { label: '12:00 - 12:40', dep: '12:00:00', arr: '12:40:00' },
  { label: '17:30 - 18:15', dep: '17:30:00', arr: '18:15:00' }
]
function onSlotChange(label) {
  const s = TIME_SLOTS.find(x => x.label === label)
  if (s) { form.departureTime = s.dep; form.arriveTime = s.arr }
}
const createVisible = ref(false)
const editingId = ref(null)
const form = reactive({ workDate: '', routeId: null, vehicleId: null, driverId: null, direction: '去程', departureTime: '', arriveTime: '' })
function openEdit(row) {
  editingId.value = row.vschedule_id
  const slot = TIME_SLOTS.find(s => s.dep === row.departure_time && s.arr === row.arrive_time)
  Object.assign(form, {
    workDate: row.work_date, routeId: row.route_id, vehicleId: row.vehicle_id, driverId: row.driver_id,
    direction: row.trip_direction, departureTime: row.departure_time, arriveTime: row.arrive_time,
    slot: slot ? slot.label : ''
  })
  createVisible.value = true
}
async function reject(row) {
  const res = await ElMessageBox.prompt('请填写驳回原因', '驳回班次', {
    inputValidator: (v) => (v && v.trim() ? true : '必须填写驳回原因')
  }).catch(() => null)
  if (!res || !res.value) return
  try {
    await commuteApi.reject(row.vschedule_id, res.value.trim())
    ElMessage.success('已驳回')
    load()
  } catch (e) { ElMessage.error(e.message) }
}
function openCreate() {
  editingId.value = null
  Object.assign(form, { workDate: '', routeId: null, vehicleId: null, driverId: null, direction: '去程', departureTime: '', arriveTime: '' })
  createVisible.value = true
}
async function save() {
  try {
    if (editingId.value) {
      await commuteApi.update(editingId.value, { ...form })
      ElMessage.success('已修改并重新提交，待办公室确认')
    } else {
      await commuteApi.create({ ...form })
      ElMessage.success('班次已提交，待办公室确认')
    }
    createVisible.value = false
    load()
  } catch (e) { ElMessage.error(e.message) }
}

const isOffice = computed(() => (session.user?.department || '').includes('办公室') && session.user?.role !== '系统管理员')

async function setStatus(row, status) {
  try {
    await commuteApi.setStatus(row.vschedule_id, status)
    ElMessage.success(status === 1 ? '已确认' : '已公示')
    load()
  } catch (e) { ElMessage.error(e.message) }
}

async function load() {
  loading.value = true
  try {
    rows.value = (await commuteApi.list({
      dateFrom: dates.value?.[0], dateTo: dates.value?.[1],
      routeId: routeId.value ?? undefined, direction: direction.value || undefined
    })) || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try { vehicles.value = (await metaApi.vehicles()) || [] } catch { /* ignore */ }
  try { drivers.value = ((await metaApi.persons('后勤员工')) || []).filter(p => (p.position || '').includes('司机')) } catch { /* ignore */ }
  try { routes.value = (await commuteApi.routes()) || [] } catch { /* 下拉失败不影响查询 */ }
  load()
})
</script>

<style scoped>
.page { display: grid; gap: 20px; }
.panel { background: #fff; border-radius: 8px; padding: 24px; }
.toolbar { display: flex; flex-wrap: wrap; gap: 12px; margin: 18px 0; }
</style>
