<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post } from '../api'
import { printReceipt } from '../print'

const tab = ref('circ')
const input = ref('')
const barcode = ref('')
const reader = ref(null)
const borrows = ref([])
const fines = ref([])
const busy = ref(false)
const fineDialog = ref(false)
const fineBorrow = ref(null)
const fineForm = ref({ type: 2, amount: null })

async function lookup() {
  reader.value = null
  if (!input.value) return
  try { reader.value = await get(`/api/circ/readers/lookup?id=${encodeURIComponent(input.value)}`) }
  catch (e) { ElMessage.error(e.message) }
}
async function loadBorrows() { borrows.value = await get('/api/circ/borrows?scope=active') }
async function loadFines() { fines.value = await get('/api/fine?scope=unpaid') }
onMounted(() => { loadBorrows(); loadFines() })

async function borrow(barcode) {
  if (!reader.value) return ElMessage.warning('先查询读者')
  busy.value = true
  try {
    const d = await post('/api/circ/borrow', { barcode, readerBusinessId: reader.value.student_id || reader.value.emp_id })
    ElMessage.success('借出成功 ' + d.borrowNo)
    lookup(); loadBorrows()
  } catch (e) { ElMessage.error(e.message) } finally { busy.value = false }
}
async function submitBorrow() {
  if (!barcode.value.trim()) return ElMessage.warning('请输入图书条码')
  await borrow(barcode.value.trim())
  barcode.value = ''
}
async function giveBack(barcode) {
  try {
    const d = await post('/api/circ/return', { barcode })
    ElMessage.success(d.fineNo ? ('已归还，超期生成罚款 ' + d.fineNo) : '归还成功')
    loadBorrows(); loadFines()
  } catch (e) { ElMessage.error(e.message) }
}
async function backFrom(row) { giveBack(row.barcode) }
async function pay(row) {
  try {
    await ElMessageBox.confirm(`确认已线下收取罚款 ${row.fine_amount} 元？`, '登记收款', { type: 'warning' })
    await post(`/api/fine/${row.fine_id}/pay`)
    ElMessage.success('已登记收款'); loadFines()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || String(e)) }
}
async function waive(row) { await post(`/api/fine/${row.fine_id}/waive`); ElMessage.success('已减免'); loadFines() }
function openFine(row) {
  fineBorrow.value = row
  fineForm.value = { type: 2, amount: null }
  fineDialog.value = true
}
async function registerFine() {
  if (!fineForm.value.amount || fineForm.value.amount <= 0) return ElMessage.warning('请输入罚款金额')
  busy.value = true
  try {
    const result = await post('/api/fine', { borrowId: fineBorrow.value.borrow_id, ...fineForm.value })
    ElMessage.success('罚款已登记 ' + result.fineNo)
    fineDialog.value = false
    await loadFines()
  } catch (e) { ElMessage.error(e.message) } finally { busy.value = false }
}

const status = { 0: '在借', 1: '已还', 2: '超期', 3: '遗失' }
const fineType = { 1: '超期', 2: '遗失', 3: '损坏' }
function printBorrow(row) {
  printReceipt('借书凭条', [
    ['借书单号', row.borrow_no], ['证件号', row.student_id || row.emp_id], ['书名', row.reader_title],
    ['图书条码', row.barcode], ['应还日期', row.due_date], ['状态', status[row.borrow_status]]
  ])
}
function printFine(row) {
  printReceipt('罚款单', [
    ['罚款单号', row.fine_no], ['证件号', row.student_id || row.emp_id], ['罚款类型', fineType[row.fine_type] || row.fine_type],
    ['金额(元)', row.fine_amount], ['缴费状态', row.pay_status === 0 ? '未缴' : row.pay_status === 1 ? '已缴' : '减免']
  ])
}
</script>

<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <el-tab-pane label="借书工作台" name="circ">
        <div class="desk-head"><div><h3>借书办理</h3><span>查询读者，输入图书条码办理借阅</span></div></div>
        <div class="desk-fields">
          <div><label>读者证号</label><div class="bar"><el-input v-model="input" placeholder="请输入学号或工号" @keyup.enter="lookup" /><el-button @click="lookup">查询读者</el-button></div></div>
          <div><label>图书条码</label><div class="bar"><el-input v-model="barcode" placeholder="请输入图书条码" :disabled="!reader" @keyup.enter="submitBorrow" /><el-button type="primary" :disabled="!reader" :loading="busy" @click="submitBorrow">确认借出</el-button></div></div>
        </div>
        <el-descriptions v-if="reader" :column="4" border size="small" class="rd">
          <el-descriptions-item label="读者编号">{{ reader.reader_id }}</el-descriptions-item>
          <el-descriptions-item label="证件号">{{ reader.student_id || reader.emp_id }}</el-descriptions-item>
          <el-descriptions-item label="在借">{{ reader.active_cnt }} 册</el-descriptions-item>
          <el-descriptions-item label="未缴罚款">{{ reader.unpaid_cnt }} 笔</el-descriptions-item>
        </el-descriptions>
        <div class="table-heading"><h3>当前在借清单</h3><span>共 {{ borrows.length }} 条</span></div>
        <el-table :data="borrows" size="small">
          <el-table-column prop="borrow_no" label="单号" width="150" />
          <el-table-column prop="student_id" label="证件号" width="110" />
          <el-table-column prop="reader_title" label="书名" min-width="180" />
          <el-table-column prop="barcode" label="条码" width="140" />
          <el-table-column prop="due_date" label="应还" width="110" />
          <el-table-column label="状态" width="80">
            <template #default="s"><el-tag size="small" :type="s.row.display_status === 2 ? 'danger' : 'primary'">{{ status[s.row.display_status] }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="230">
            <template #default="s"><el-button size="small" type="success" @click="backFrom(s.row)">还书</el-button><el-button size="small" @click="openFine(s.row)">登记罚款</el-button><el-button size="small" @click="printBorrow(s.row)">凭条</el-button></template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="罚款管理" name="fine">
        <el-table :data="fines" size="small">
          <el-table-column prop="fine_no" label="罚款单号" width="160" />
          <el-table-column prop="student_id" label="证件号" width="110" />
          <el-table-column label="类型" width="90"><template #default="s">{{ fineType[s.row.fine_type] }}</template></el-table-column>
          <el-table-column prop="fine_amount" label="金额" width="90" />
          <el-table-column label="操作" width="240">
            <template #default="s">
              <el-button size="small" type="primary" @click="pay(s.row)">登记收款</el-button>
              <el-button size="small" @click="waive(s.row)">减免</el-button>
              <el-button size="small" @click="printFine(s.row)">罚款单</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
    <el-dialog v-model="fineDialog" title="登记遗失或损坏罚款" width="min(480px, 92vw)">
      <el-form label-position="top">
        <el-form-item label="借阅记录">{{ fineBorrow?.borrow_no }} / {{ fineBorrow?.reader_title }}</el-form-item>
        <el-form-item label="罚款类型"><el-radio-group v-model="fineForm.type"><el-radio :value="2">遗失</el-radio><el-radio :value="3">损坏</el-radio></el-radio-group></el-form-item>
        <el-form-item label="馆员核定金额（元）"><el-input-number v-model="fineForm.amount" :min="0.01" :max="999999.99" :precision="2" /></el-form-item>
      </el-form>
      <p>仅登记罚款，不自动变更借阅或馆藏状态；收款仍需单独登记。</p>
      <template #footer><el-button @click="fineDialog = false">取消</el-button><el-button type="primary" :loading="busy" @click="registerFine">确认登记</el-button></template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.bar { display: flex; gap: 10px; margin-bottom: 12px; }
.rd { margin-bottom: 12px; }
.desk-head h3, .table-heading h3 { margin: 0; font-size: 15px; color: #243b34; }.desk-head span, .table-heading span { color: #8b9a95; font-size: 12px; }.desk-head { margin-bottom: 20px; }.desk-head span { display: block; margin-top: 7px; }.desk-fields { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }.desk-fields label { display: block; font-size: 12px; color: #63766e; margin-bottom: 8px; }.table-heading { display: flex; justify-content: space-between; align-items: center; margin: 24px 0 12px; }
@media (max-width: 750px) { .desk-fields { grid-template-columns: 1fr; gap: 0; } }
</style>
