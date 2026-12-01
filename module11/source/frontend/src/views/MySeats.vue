<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post } from '../api'

const bookings = ref([])
const credit = ref({})
const violations = ref([])
const status = { 0: '待签到', 1: '使用中', 2: '已完成', 3: '已取消', 4: '超时未到', 5: '已违约' }
const vStatus = { 1: '已扣分', 2: '申诉中', 3: '已撤销' }

async function load() {
  try {
    bookings.value = await get('/api/seat/my')
    const c = await get('/api/seat/credit/me')
    credit.value = c.credit
    violations.value = c.violations
  } catch (e) { ElMessage.error(e.message) }
}
onMounted(load)

async function act(row, action) {
  try {
    if (action === 'cancel') await ElMessageBox.confirm('确定取消这条预约申请吗？', '确认取消', { type: 'warning' })
    await post(`/api/seat/${row.booking_id}/action`, { action })
    ElMessage.success('操作成功')
    load()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message); load() }
}

function bookingStatus(row) {
  if (row.booking_type === 2 && row.booking_status === 0 && row.approve_status === 0) return '待审批'
  if (row.booking_type === 2 && row.approve_status === 2) return '已驳回'
  return status[row.booking_status] || '未知状态'
}

async function appeal(row) {
  try {
    const r = await ElMessageBox.prompt('申诉理由', '违约申诉')
    await post(`/api/seat/violation/${row.violation_id}/appeal`, { reason: r.value })
    ElMessage.success('申诉已提交')
    load()
  } catch (e) { if (e !== 'cancel') ElMessage.error(e.message || String(e)) }
}
</script>

<template>
  <el-row :gutter="16">
    <el-col :xs="24" :xl="16">
      <el-card shadow="never" header="我的预约">
        <p class="booking-note">研修间申请须经馆员批准，在预约开始后的15分钟内签到；开始前可撤回或取消。</p>
        <el-table :data="bookings" size="small">
          <el-table-column label="单号" width="150">
            <template #default="s">{{ s.row.booking_no || s.row.room_apply_no }}</template>
          </el-table-column>
          <el-table-column label="对象" width="120">
            <template #default="s">{{ s.row.booking_type === 1 ? s.row.seat_id : '研修间 ' + (s.row.room_no || s.row.room_id) }}</template>
          </el-table-column>
          <el-table-column prop="use_date" label="日期" width="110" />
          <el-table-column label="时段" width="90">
            <template #default="s">{{ s.row.start_at }}:00-{{ s.row.end_at }}:00</template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="s">
              <el-tag size="small" :type="s.row.booking_status === 0 ? 'primary' : s.row.booking_status === 1 ? 'success' : s.row.booking_status >= 4 ? 'danger' : 'info'">{{ bookingStatus(s.row) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" min-width="190">
            <template #default="s">
              <template v-if="s.row.booking_type === 1">
                <el-button v-if="s.row.booking_status === 0" size="small" type="primary" @click="act(s.row, 'checkin')">签到</el-button>
                <el-button v-if="s.row.booking_status === 0" size="small" @click="act(s.row, 'cancel')">取消</el-button>
                <el-button v-if="s.row.booking_status === 1 && !s.row.leave_at" size="small" @click="act(s.row, 'leave')">暂离</el-button>
                <el-button v-if="s.row.booking_status === 1 && s.row.leave_at" size="small" @click="act(s.row, 'back')">回馆</el-button>
                <el-button v-if="s.row.booking_status === 1" size="small" type="warning" @click="act(s.row, 'checkout')">离馆</el-button>
              </template>
              <template v-else-if="s.row.booking_type === 2">
                <el-button v-if="s.row.booking_status === 0 && s.row.approve_status === 1" size="small" type="primary" @click="act(s.row, 'checkin')">签到</el-button>
                <el-button v-if="s.row.booking_status === 0 && [0, 1].includes(s.row.approve_status)" size="small" @click="act(s.row, 'cancel')">{{ s.row.approve_status === 0 ? '撤回' : '取消' }}</el-button>
                <el-button v-if="s.row.booking_status === 1" size="small" type="warning" @click="act(s.row, 'checkout')">结束使用</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </el-col>
    <el-col :xs="24" :xl="8" class="credit-column">
      <el-card shadow="never" header="座位信用">
        <div class="score">
          <div class="num">{{ credit.credit_score ?? '-' }}</div>
          <div class="lab">信用分（低于60冻结预约）</div>
        </div>
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item label="在途预约">{{ credit.active_cnt ?? '暂无档案' }}</el-descriptions-item>
          <el-descriptions-item label="累计违约">{{ credit.violation_total ?? '暂无档案' }}</el-descriptions-item>
          <el-descriptions-item label="冻结至" :span="2">{{ credit.credit_score == null ? '暂无档案' : (credit.freeze_until || '未冻结') }}</el-descriptions-item>
        </el-descriptions>
        <div class="vlist">
          <div v-for="v in violations" :key="v.violation_id" class="vrow">
            <span>{{ v.violation_no }} · 扣{{ v.deduct_score }}分</span>
            <span>
              <el-tag size="small">{{ vStatus[v.handle_status] }}</el-tag>
              <el-button v-if="v.handle_status === 1" size="small" text type="primary" @click="appeal(v)">申诉</el-button>
            </span>
          </div>
          <p v-if="!violations.length" class="empty">暂无违约记录</p>
        </div>
      </el-card>
    </el-col>
  </el-row>
</template>

<style scoped>
.credit-column { margin-top: 0; }
.booking-note { margin: 0 0 12px; color: #606266; font-size: 13px; }
@media (max-width: 1919px) { .credit-column { margin-top: 16px; } }
.score { text-align: center; padding: 10px 0 16px; }
.num { font-size: 40px; font-weight: 700; color: #409eff; }
.lab { color: #909399; font-size: 12px; }
.vlist { margin-top: 14px; }
.vrow { display: flex; justify-content: space-between; align-items: center; padding: 6px 0; border-bottom: 1px dashed #ebeef5; font-size: 13px; }
.empty { color: #c0c4cc; font-size: 13px; }
</style>
