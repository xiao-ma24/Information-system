<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api'
import { useRoute } from 'vue-router'

const route = useRoute()
const tab = ref(['room', 'vio', 'seat'].includes(route.query.tab) ? route.query.tab : 'room')
const apps = ref([])
const violations = ref([])
const zones = ref([])
const zoneId = ref('')
const seats = ref([])

async function load() {
  apps.value = await get('/api/seat/room-applications')
  violations.value = await get('/api/seat/violations?scope=appeal')
  zones.value = await get('/api/seat/zones')
  if (!zoneId.value && zones.value.length) { zoneId.value = zones.value[0].zone_id; loadSeats() }
}
async function loadSeats() { seats.value = await get(`/api/seat/zone-seats?zoneId=${zoneId.value}`) }
onMounted(load)

async function review(row, pass) {
  await post(`/api/seat/room-applications/${row.booking_id}/review`, { pass })
  ElMessage.success(pass ? '已批准' : '已驳回'); load()
}
async function judge(row, pass) {
  await post(`/api/seat/violations/${row.violation_id}/review`, { pass, note: pass ? '申诉成立' : '维持原判' })
  ElMessage.success('处理完成'); load()
}
async function toggleSeat(row) {
  const target = row.seat_status === 4 ? 0 : 4
  await post('/api/seat/seats', { exists: true, seatId: row.seat_id, seatStatus: target, disableReason: target === 4 ? '馆员停用' : null })
  ElMessage.success('已更新'); loadSeats()
}
const vType = { 1: '未签到', 2: '暂离超时', 3: '逾期未退' }
const sStatus = { 0: '空闲', 1: '已预约', 2: '占用', 3: '暂离', 4: '停用', 5: '维修' }
</script>

<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <el-tab-pane label="研修间审批" name="room">
        <el-table :data="apps" size="small">
          <el-table-column prop="room_apply_no" label="申请单号" width="160" />
          <el-table-column prop="student_id" label="申请人" width="110" />
          <el-table-column prop="room_no" label="研修间" width="100" />
          <el-table-column prop="use_date" label="日期" width="110" />
          <el-table-column label="时段" width="100">
            <template #default="s">{{ s.row.start_at }}:00-{{ s.row.end_at }}:00</template>
          </el-table-column>
          <el-table-column prop="purpose" label="用途" min-width="140" />
          <el-table-column label="操作" width="150">
            <template #default="s">
              <el-button size="small" type="success" @click="review(s.row, true)">批准</el-button>
              <el-button size="small" type="danger" @click="review(s.row, false)">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>
        <p v-if="!apps.length" class="empty">暂无待审批申请</p>
      </el-tab-pane>
      <el-tab-pane label="违约申诉复核" name="vio">
        <el-table :data="violations" size="small">
          <el-table-column prop="violation_no" label="违约单号" width="160" />
          <el-table-column prop="student_id" label="读者" width="110" />
          <el-table-column label="类型" width="100">
            <template #default="s">{{ vType[s.row.violation_type] }}</template>
          </el-table-column>
          <el-table-column prop="deduct_score" label="扣分" width="70" />
          <el-table-column prop="appeal_reason" label="申诉理由" min-width="160" />
          <el-table-column label="操作" width="150">
            <template #default="s">
              <el-button size="small" type="success" @click="judge(s.row, true)">成立回补</el-button>
              <el-button size="small" type="danger" @click="judge(s.row, false)">维持</el-button>
            </template>
          </el-table-column>
        </el-table>
        <p v-if="!violations.length" class="empty">暂无待复核申诉</p>
      </el-tab-pane>
      <el-tab-pane label="座位资源" name="seat">
        <el-select v-model="zoneId" style="width: 220px; margin-bottom: 10px" @change="loadSeats">
          <el-option v-for="z in zones" :key="z.zone_id" :label="z.zone_name" :value="z.zone_id" />
        </el-select>
        <el-table :data="seats" size="small">
          <el-table-column prop="seat_id" label="座位" width="140" />
          <el-table-column label="类型" width="100">
            <template #default="s">{{ s.row.seat_type === 2 ? '考研专用' : '普通' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="s"><el-tag size="small" :type="s.row.seat_status === 4 ? 'danger' : 'info'">{{ sStatus[s.row.seat_status] }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="disable_reason" label="备注" min-width="120" />
          <el-table-column label="操作" width="110">
            <template #default="s">
              <el-button size="small" @click="toggleSeat(s.row)">{{ s.row.seat_status === 4 ? '恢复启用' : '停用' }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>

<style scoped>.empty { color: #c0c4cc; font-size: 13px; }</style>
