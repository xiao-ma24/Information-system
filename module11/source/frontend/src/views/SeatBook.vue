<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Armchair } from '@lucide/vue'
import { get, post } from '../api'
import SeatReferenceDialog from '../components/SeatReferenceDialog.vue'

const zones = ref([])
const seats = ref([])
const rooms = ref([])
const bookings = ref([])
const zoneId = ref('')
const building = ref('西楼')
const floor = ref(3)
const planOpen = ref(false)
const referenceOpen = ref(false)
const tomorrow = new Date()
tomorrow.setDate(tomorrow.getDate() + 1)
const date = ref(tomorrow.toLocaleDateString('sv-SE'))
const startHours = Array.from({ length: 14 }, (_, i) => i + 8)
const endHours = startHours.map(hour => hour + 1)
const sel = reactive({ seatId: null, start: 8, end: 10 })
const roomForm = reactive({ roomId: '', slot: '9-11', purpose: '' })
const tab = ref('seat')
let seatRequest = 0
const buildingOf = zone => zone.zone_name.includes('西楼') ? '西楼' : zone.zone_name.includes('东楼') ? '东楼' : '未分类'
const buildings = computed(() => [...new Set(zones.value.map(buildingOf))])
const floors = computed(() => [...new Set(zones.value.filter(zone => buildingOf(zone) === building.value).map(zone => Number(zone.floor)).filter(Number.isFinite))].sort((a, b) => a - b))
const filteredZones = computed(() => zones.value.filter(zone => buildingOf(zone) === building.value && Number(zone.floor) === floor.value))
const selectedSeat = computed(() => seats.value.find(seat => seat.seat_id === sel.seatId))
const currentBookings = computed(() => bookings.value.filter(item => item.booking_type === 1 && [0, 1].includes(item.booking_status)))
const currentZone = computed(() => zones.value.find(zone => zone.zone_id === zoneId.value))
const libraryTotal = computed(() => zones.value.reduce((sum, zone) => sum + Number(zone.actual_seat_total || 0), 0))
const freeCount = computed(() => seats.value.filter(s => Number(s.booked) === 0 && s.seat_status === 0).length)

async function loadZones() {
  zones.value = await get('/api/seat/zones')
  if (zones.value.length) {
    const first = zones.value[0]
    building.value = buildingOf(first)
    floor.value = Number(first.floor)
    await selectLocation()
  }
  rooms.value = await get('/api/seat/rooms')
  await loadBookings()
}
async function selectLocation() {
  if (!floors.value.includes(floor.value)) floor.value = floors.value[0]
  zoneId.value = filteredZones.value[0]?.zone_id || ''
  await loadSeats()
}
async function loadBookings() { bookings.value = await get('/api/seat/my') }
async function loadSeats() {
  const request = ++seatRequest
  if (!zoneId.value || !date.value) { seats.value = []; sel.seatId = null; return }
  const result = await get('/api/seat/seats?zoneId=' + encodeURIComponent(zoneId.value) + '&date=' + encodeURIComponent(date.value))
  if (request !== seatRequest) return
  seats.value = result
  sel.seatId = null
}
onMounted(loadZones)

function pick(seat) {
  if (seat.seat_status === 4 || seat.seat_status === 5) return
  sel.seatId = seat.seat_id
}

async function book() {
  if (!sel.seatId) return ElMessage.warning('请先点选座位')
  if (sel.end - sel.start < 1 || sel.end - sel.start > 4) return ElMessage.warning('时段请选择1-4小时')
  try {
    const d = await post('/api/seat/book', { seatId: sel.seatId, date: date.value, startHour: sel.start, endHour: sel.end, source: 3 })
    ElMessage.success('预约成功 ' + d.booking_no + '，请在开始后15分钟内签到')
    await Promise.all([loadSeats(), loadBookings()])
  } catch (e) { ElMessage.error(e.message) }
}
async function cancelBooking(id) {
  try {
    await post('/api/seat/' + id + '/action', { action: 'cancel' })
    ElMessage.success('预约已取消')
    await Promise.all([loadSeats(), loadBookings()])
  } catch (e) { ElMessage.error(e.message) }
}

async function applyRoom() {
  try {
    const no = await post('/api/seat/room/apply', { roomId: roomForm.roomId, date: date.value, slot: roomForm.slot, purpose: roomForm.purpose })
    ElMessage.success('申请已提交，单号 ' + no + '，等待馆员审批')
  } catch (e) { ElMessage.error(e.message) }
}

</script>

<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <el-tab-pane label="座位预约" name="seat">
        <div class="location-filters">
          <label><span>楼栋</span><el-select v-model="building" aria-label="选择楼栋" @change="selectLocation"><el-option v-for="name in buildings" :key="name" :label="name" :value="name" /></el-select></label>
          <label><span>楼层</span><el-select v-model="floor" aria-label="选择楼层" @change="selectLocation"><el-option v-for="number in floors" :key="number" :label="number + '层'" :value="number" /></el-select></label>
          <label><span>区域</span><el-select v-model="zoneId" aria-label="选择区域" placeholder="暂无区域" :disabled="!filteredZones.length" @change="loadSeats"><el-option v-for="z in filteredZones" :key="z.zone_id" :label="z.zone_name" :value="z.zone_id" /></el-select></label>
          <div class="plan-actions">
            <el-button class="plan-button" @click="referenceOpen = true">查看座位图参考</el-button>
            <el-button class="plan-button" :disabled="floor < 1 || floor > 4" @click="planOpen = true">楼层疏散图</el-button>
          </div>
        </div>
        <div class="bar filters">
          <label><span>预约日期</span><el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" aria-label="选择日期" @change="loadSeats" /></label>
          <label><span>开始时间</span><el-select v-model="sel.start" aria-label="开始时间"><el-option v-for="h in startHours" :key="h" :label="h + ':00'" :value="h" /></el-select></label>
          <label><span>结束时间</span><el-select v-model="sel.end" aria-label="结束时间"><el-option v-for="h in endHours" :key="h" :label="h + ':00'" :value="h" /></el-select></label>
        </div>
        <div class="seat-layout">
          <div class="seat-map">
            <div class="map-heading">
              <div><h3>{{ currentZone ? currentZone.zone_name : '选择座位' }}</h3><span v-if="currentZone">开放 {{ currentZone.open_time }}</span></div>
              <span class="seat-counts">空闲 <b>{{ freeCount }}</b> / {{ seats.length }} 座 · 开放区域 {{ libraryTotal }} 座</span>
            </div>
            <p class="seat-note">按座位编号排列，位置不代表实际布局</p>
            <div v-if="seats.length" class="desks">
                  <button v-for="s in seats" :key="s.seat_id" type="button" class="seat"
                    :class="{ picked: sel.seatId === s.seat_id, booked: s.booked > 0, occupied: s.seat_status === 2 || s.seat_status === 3, kaoyan: s.seat_type === 2 }"
                    :aria-label="s.seat_id" :aria-pressed="sel.seatId === s.seat_id" :title="s.seat_id + (s.seat_type === 2 ? '（考研专用）' : '')" @click="pick(s)"><Armchair :size="15" :stroke-width="1.8" /><span class="seat-no">{{ s.seat_id.slice(-3) }}</span></button>
            </div>
            <el-empty v-else :description="zoneId ? '该区域暂无座位台账' : '该楼层暂无座位台账'" :image-size="64" />
            <div class="legend"><span><i class="free"></i>空闲</span><span><i class="booked"></i>当日有预约</span><span><i class="occupied"></i>占用 / 暂离</span><span><i class="selected"></i>已选择</span><span><i class="kaoyan-key"></i>考研专用</span></div>
          </div>
          <div class="selection">
            <h3>已选座位</h3>
            <div class="selection-details"><div><small>座位编号</small><strong>{{ sel.seatId || '请选择座位' }}</strong></div><div><small>座位类型</small><strong>{{ selectedSeat ? (selectedSeat.seat_type === 2 ? '考研' : '普通') : '--' }}</strong></div></div>
            <div class="selection-time"><span>预约日期</span><b>{{ date }}</b></div>
            <div class="selection-time"><span>使用时段</span><b>{{ sel.start }}:00 - {{ sel.end }}:00</b></div>
            <el-button type="primary" :disabled="!sel.seatId" @click="book">提交预约</el-button>
          </div>
        </div>
        <div class="booking-heading"><h3>我的当前预约</h3><router-link to="/my-seats">查看全部 →</router-link></div>
        <el-table :data="currentBookings" size="small">
          <el-table-column prop="booking_no" label="预约单号" min-width="160" />
          <el-table-column prop="seat_id" label="座位" min-width="110" />
          <el-table-column prop="use_date" label="日期" min-width="110" />
          <el-table-column label="时段" min-width="100"><template #default="s">{{ s.row.start_at }}:00 - {{ s.row.end_at }}:00</template></el-table-column>
          <el-table-column label="状态" width="90"><template #default="s"><el-tag size="small" :type="s.row.booking_status === 1 ? 'success' : 'info'">{{ s.row.booking_status === 1 ? '使用中' : '待签到' }}</el-tag></template></el-table-column>
          <el-table-column label="操作" width="85"><template #default="s"><el-button v-if="s.row.booking_status === 0" text type="primary" @click="cancelBooking(s.row.booking_id)">取消</el-button></template></el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="研修间申请" name="room">
        <el-form label-width="90px" style="max-width: 460px">
          <el-form-item label="研修间">
            <el-select v-model="roomForm.roomId" style="width: 240px">
              <el-option v-for="r in rooms" :key="r.room_id" :label="`${r.room_no}（${r.capacity}人）`" :value="r.room_id" />
            </el-select>
          </el-form-item>
          <el-form-item label="日期"><el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" /></el-form-item>
          <el-form-item label="时段">
            <el-select v-model="roomForm.slot" style="width: 160px">
              <el-option label="9-11" value="9-11" /><el-option label="14-16" value="14-16" /><el-option label="16-18" value="16-18" /><el-option label="19-21" value="19-21" />
            </el-select>
          </el-form-item>
          <el-form-item label="用途"><el-input v-model="roomForm.purpose" placeholder="如课题组讨论" /></el-form-item>
          <el-button type="primary" @click="applyRoom">提交申请</el-button>
        </el-form>
      </el-tab-pane>
    </el-tabs>
  </el-card>
  <SeatReferenceDialog v-model="referenceOpen" :floor="floor" :building="building" />
  <el-dialog v-model="planOpen" :title="floor + '层疏散图'" width="min(1100px, 94vw)" destroy-on-close>
    <p class="plan-caption">图书馆官网发布的楼层疏散图，供查看楼层方位。</p>
    <img class="floorplan" :src="'/m11/floorplans/floor-' + floor + '.jpg'" :alt="'北京科技大学图书馆' + floor + '层疏散图'" />
    <template #footer><a class="source-link" href="https://lib.ustb.edu.cn/engine2/m/0/5944852/6928990?p=1171265&amp;t=14350498&amp;currentBranch=1" target="_blank" rel="noopener noreferrer">查看图书馆馆藏分布</a></template>
  </el-dialog>
</template>

<style scoped>
.location-filters { display: grid; grid-template-columns: 1fr 1fr 2fr auto; gap: 12px; align-items: end; margin-bottom: 15px; }
.filters { display: grid; grid-template-columns: 1.5fr 1fr 1fr; gap: 12px; margin-bottom: 24px; }
.location-filters label, .filters label { min-width: 0; display: flex; flex-direction: column; gap: 7px; color: #63766e; font-size: 12px; }
.location-filters label > *, .filters label > * { width: 100% !important; }
.plan-actions { display: flex; gap: 8px; flex-wrap: wrap; }.plan-actions .el-button + .el-button { margin-left: 0; }
.floorplan { display: block; max-width: 100%; height: auto; margin: 0 auto; }.plan-caption { color: #63766e; font-size: 13px; margin: 0 0 12px; }.source-link { color: #176c64; font-size: 13px; }
.seat-layout { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(250px, 1fr); gap: 28px; }
.map-heading, .booking-heading { display: flex; justify-content: space-between; align-items: baseline; gap: 10px; }
h3 { font-size: 15px; margin: 0; color: #243b34; }
.map-heading { margin-bottom: 18px; }.map-heading span { color: #8b9a95; font-size: 12px; }.map-heading div { display: flex; gap: 12px; align-items: baseline; }
.seat-counts { color: #63766e; font-size: 12px; white-space: nowrap; }.seat-counts b { color: #176c64; font-size: 15px; }
.desks { display: grid; grid-template-columns: repeat(auto-fill, minmax(44px, 1fr)); gap: 6px; min-height: 112px; align-content: start; max-height: 560px; overflow-y: auto; padding: 4px 6px 4px 2px; }
.seat-note { font-size: 12px; color: #66756d; }
.seat { height: 44px; border: 1px solid #cbdcd5; border-radius: 4px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 1px; cursor: pointer; background: #fff; color: #41544d; padding: 0; }
.seat-no { font-size: 10px; font-weight: 600; line-height: 1; }
.seat:hover { border-color: #176c64; }.seat.booked { background: #f3f0e5; border-color: #e7d9ad; }.seat.occupied { background: #e8eeec; color: #778b84; }.seat.picked { color: #fff; background: #176c64; border-color: #176c64; }.seat.kaoyan { border-style: dashed; }
.legend i.kaoyan-key { border-style: dashed; border-color: #8a9c95; }
.legend { display: flex; flex-wrap: wrap; gap: 15px; margin: 17px 0; color: #788982; font-size: 11px; }.legend span { display: flex; align-items: center; gap: 6px; }.legend i { width: 11px; height: 11px; border: 1px solid #cbdcd5; background: white; }.legend i.booked { background: #f3f0e5; border-color: #e7d9ad; }.legend i.occupied { background: #e8eeec; }.legend i.selected { background: #176c64; border-color: #176c64; }
.selection { border-left: 1px solid #e4ece8; padding-left: 27px; }.selection h3 { margin-bottom: 18px; }.selection-details { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-bottom: 15px; }.selection-details > div { background: #f4f8f6; padding: 14px; min-width: 0; }.selection-details small { display: block; color: #87978f; font-size: 11px; margin-bottom: 8px; }.selection-details strong { font-size: 16px; overflow-wrap: anywhere; }.selection-time { display: flex; justify-content: space-between; gap: 8px; padding: 8px 0; font-size: 12px; color: #87978f; }.selection-time b { color: #485d54; font-weight: 500; }.selection .el-button { width: 100%; margin-top: 18px; }
.booking-heading { margin: 30px 0 13px; }.booking-heading a { color: #176c64; font-size: 12px; text-decoration: none; }
@media (max-width: 900px) { .seat-layout { grid-template-columns: 1fr; }.selection { border-left: 0; border-top: 1px solid #e4ece8; padding: 20px 0 0; } }
@media (max-width: 600px) { .location-filters, .filters { grid-template-columns: 1fr 1fr; }.location-filters label:nth-child(3), .plan-actions, .filters label:first-child { grid-column: 1 / -1; }.desks { max-height: 440px; }.map-heading { flex-wrap: wrap; } }
</style>
