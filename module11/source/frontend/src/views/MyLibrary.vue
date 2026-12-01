<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api'

const tab = ref('borrow')
const borrows = ref([])
const reserves = ref([])
const fines = ref([])
const messages = ref([])

async function load() {
  try {
    borrows.value = await get('/api/circ/my-borrows')
    reserves.value = await get('/api/circ/my-reserves')
    fines.value = await get('/api/fine/my')
    messages.value = await get('/api/message/my')
  } catch (e) { ElMessage.error(e.message) }
}
onMounted(load)

async function renew(row) {
  try { await post(`/api/circ/renew/${row.borrow_id}`); ElMessage.success('续借成功'); load() }
  catch (e) { ElMessage.error(e.message) }
}
async function cancelReserve(row) {
  try { await post(`/api/circ/reserve/${row.reserve_id}/cancel`); ElMessage.success('已取消'); load() }
  catch (e) { ElMessage.error(e.message) }
}
async function collectReserve(row) {
  try { await post('/api/circ/borrow', { barcode: row.hold_barcode }); ElMessage.success('借阅成功'); load() }
  catch (e) { ElMessage.error(e.message); load() }
}
async function read(row) {
  try { await post(`/api/message/${row.msg_id}/read`); load() } catch (e) { ElMessage.error(e.message) }
}

const borrowStatus = { 0: '在借', 1: '已还', 2: '超期', 3: '遗失' }
const reserveStatus = { 0: '有效', 1: '到书', 2: '已借', 3: '过期', 4: '取消' }
const fineType = { 1: '超期', 2: '遗失', 3: '损坏' }
const payStatus = { 0: '未缴', 1: '已缴', 2: '减免' }
</script>

<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <el-tab-pane label="在借/借阅历史" name="borrow">
        <el-table :data="borrows" size="small">
          <el-table-column prop="borrow_no" label="借书单号" width="160" />
          <el-table-column prop="reader_title" label="书名" min-width="180" />
          <el-table-column prop="borrow_date" label="借出日期" width="150" />
          <el-table-column prop="due_date" label="应还日期" width="110" />
          <el-table-column prop="return_date" label="归还日期" width="150" />
          <el-table-column prop="renew_count" label="续借" width="60" />
          <el-table-column label="状态" width="80">
            <template #default="s"><el-tag size="small" :type="s.row.display_status === 0 ? 'primary' : s.row.display_status === 2 ? 'danger' : 'info'">{{ borrowStatus[s.row.display_status] }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="s">
              <el-button v-if="s.row.display_status === 0" size="small" @click="renew(s.row)">续借</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="我的预约" name="reserve">
        <el-table :data="reserves" size="small">
          <el-table-column prop="reserve_no" label="预约单号" width="160" />
          <el-table-column prop="reader_title" label="书名" min-width="180" />
          <el-table-column prop="reserve_date" label="预约时间" width="160" />
          <el-table-column label="保留副本" width="190">
            <template #default="s">{{ s.row.hold_barcode || (s.row.reserve_status === 1 ? '历史记录未绑定，请联系馆员' : '-') }}</template>
          </el-table-column>
          <el-table-column prop="hold_until" label="保留截止" width="160" />
          <el-table-column label="状态" width="80">
            <template #default="s"><el-tag size="small">{{ reserveStatus[s.row.reserve_status] }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="140">
            <template #default="s">
              <el-button v-if="s.row.reserve_status === 1 && s.row.hold_barcode" size="small" type="primary" @click="collectReserve(s.row)">借阅</el-button>
              <el-button v-if="[0,1].includes(s.row.reserve_status)" size="small" @click="cancelReserve(s.row)">取消</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="罚款" name="fine">
        <el-table :data="fines" size="small">
          <el-table-column prop="fine_no" label="罚款单号" width="160" />
          <el-table-column prop="reader_title" label="相关图书" min-width="150" />
          <el-table-column label="类型" width="80">
            <template #default="s">{{ fineType[s.row.fine_type] }}</template>
          </el-table-column>
          <el-table-column prop="fine_amount" label="金额" width="90" />
          <el-table-column label="缴费状态" width="90">
            <template #default="s"><el-tag size="small" :type="s.row.pay_status === 0 ? 'danger' : 'success'">{{ payStatus[s.row.pay_status] }}</el-tag></template>
          </el-table-column>
          <el-table-column label="处理方式" min-width="140"><template #default="s">{{ s.row.pay_status === 0 ? '请到馆员处办理' : '已处理' }}</template></el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="消息" name="msg">
        <el-table :data="messages" size="small">
          <el-table-column prop="msg_no" label="流水号" width="160" />
          <el-table-column prop="content" label="内容" min-width="300" />
          <el-table-column prop="send_time" label="时间" width="160" />
          <el-table-column label="状态" width="100">
            <template #default="s">
              <el-button v-if="!s.row.read_status" size="small" text type="primary" @click="read(s.row)">标记已读</el-button>
              <el-tag v-else size="small" type="info">已读</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>
