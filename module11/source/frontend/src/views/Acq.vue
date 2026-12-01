<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post } from '../api'
import { useRoute } from 'vue-router'

const route = useRoute()
const tab = ref(['rec', 'po', 'receive'].includes(route.query.tab) ? route.query.tab : 'rec')

const recs = ref([])
const recScope = ref('pending')
const orders = ref([])
const diffs = ref([])
const orderSaving = ref(false)
const checkinSaving = ref(false)
const history = ref({ show: false, orderNo: '', rows: [] })
const batchAvailable = ref(false)

const form = reactive({ orderNo: '', isbn: '', title: '', author: '', publisher: '', classNo: '', subject: '', qty: 1, locationId: 'RM3F-A' })
const orderForm = reactive({ supplierId: '', orderDate: '', amount: 0, isbn: '', title: '', author: '', publisher: '', publishInfo: '', plannedCopies: 1 })

const openOrders = computed(() => orders.value.filter(o => o.order_status !== 2))
const diffType = { '01': 'ISBN不符', '02': '书名不符', '03': '数量超出' }
const diffStatus = { 0: '待处理', 1: '退货', 2: '换货', 3: '已处理' }
const status = { 0: '待审', 1: '采纳', 2: '不采纳', 3: '到书' }

async function load() {
  try {
    const [recommendations, purchaseOrders] = await Promise.all([
      get(`/api/recommend?scope=${recScope.value}`),
      get('/api/purchase/orders')
    ])
    recs.value = recommendations
    orders.value = purchaseOrders
  } catch (e) { ElMessage.error(e.message) }
}
async function loadDiffs() {
  try { diffs.value = await get('/api/purchase/diffs') }
  catch { diffs.value = [] }
}
onMounted(async () => {
  try { batchAvailable.value = (await get('/api/purchase/capabilities')).batchReceiving === true }
  catch { batchAvailable.value = false }
  await load()
  await loadDiffs()
})

async function review(row, accept) {
  try {
    const result = await ElMessageBox.prompt(accept ? '审核意见（可选）' : '请填写不采纳的理由', accept ? '采纳荐购' : '不采纳荐购', {
      inputType: 'textarea', inputValidator: value => {
        const note = (value || '').trim()
        return note.length > 200 ? '审核意见不能超过200字' : (!accept && !note ? '请填写理由' : true)
      }
    })
    await post(`/api/recommend/${row.rec_id}/review`, { accept, note: (result.value || '').trim() })
    ElMessage.success(accept ? '已采纳' : '已拒绝')
    load()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || String(e)) }
}

async function fillFromRec() {
  if (!orderForm.isbn.trim() && !orderForm.title.trim()) return ElMessage.warning('先填 ISBN 或书名')
  try {
    const d = await get(`/api/recommend/lookup?isbn=${encodeURIComponent(orderForm.isbn.trim())}&title=${encodeURIComponent(orderForm.title.trim())}`)
    if (!d || !d.rec_no) return ElMessage.warning('没有找到已采纳的荐购')
    orderForm.isbn = d.isbn || orderForm.isbn
    orderForm.title = d.reader_title || orderForm.title
    orderForm.author = d.author || orderForm.author
    orderForm.publisher = d.publisher || orderForm.publisher
    orderForm.publishInfo = d.publish_info || orderForm.publishInfo
    ElMessage.success('已带入荐购 ' + d.rec_no)
  } catch (e) { ElMessage.error(e.message) }
}

async function createOrder() {
  if (!batchAvailable.value) return ElMessage.warning('当前服务尚未启用新版采购验收')
  if (!orderForm.supplierId.trim() || !orderForm.orderDate || !orderForm.isbn.trim() || !orderForm.title.trim()) {
    return ElMessage.warning('请填写供应商、日期、ISBN和书名')
  }
  orderSaving.value = true
  try {
    const no = await post('/api/purchase/orders', { ...orderForm, supplierId: orderForm.supplierId.trim() })
    ElMessage.success('采购订单已创建：' + no)
    form.orderNo = no
    form.isbn = orderForm.isbn
    form.title = orderForm.title
    orderForm.supplierId = ''
    orderForm.amount = 0
    orderForm.isbn = orderForm.title = ''
    orderForm.plannedCopies = 1
    await load()
  } catch (e) { ElMessage.error(e.message) }
  finally { orderSaving.value = false }
}

function selectOrder(row) {
  form.orderNo = row.order_no
  form.isbn = row.order_isbn || ''
  form.title = row.order_title || ''
}
function goReceive(row) {
  selectOrder(row)
  tab.value = 'receive'
}
async function checkin() {
  if (!batchAvailable.value) return ElMessage.warning('当前服务尚未启用新版采购验收')
  if (!form.orderNo || !form.isbn || !form.title) return ElMessage.warning('订单号/ISBN/书名必填')
  checkinSaving.value = true
  try {
    const d = await post('/api/purchase/checkin', { ...form, qty: Number(form.qty) })
    if (d.result === 'DIFF') {
      ElMessage.warning(`已生成差异单 ${d.diffNo}：${d.reason}`)
    } else {
      ElMessage.success(`验收完成 ${d.checkinNo}，新增 ${d.copies} 册待编目`)
    }
    await load()
    await loadDiffs()
  } catch (e) { ElMessage.error(e.message) }
  finally { checkinSaving.value = false }
}

async function showHistory(row) {
  if (!batchAvailable.value) return ElMessage.warning('当前服务尚未启用新版采购验收')
  try {
    history.value = { show: true, orderNo: row.order_no, rows: await get(`/api/purchase/orders/${encodeURIComponent(row.order_no)}/checkins`) }
  } catch (e) { ElMessage.error(e.message) }
}
</script>

<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <el-tab-pane label="荐购审核" name="rec">
        <div class="rec-filter">
          <el-radio-group v-model="recScope" size="small" @change="load">
            <el-radio-button value="pending">待审核</el-radio-button>
            <el-radio-button value="all">全部记录</el-radio-button>
          </el-radio-group>
        </div>
        <el-table :data="recs" size="small">
          <el-table-column prop="rec_no" label="单号" width="150" />
          <el-table-column label="申请人" width="130"><template #default="s">{{ s.row.student_id || s.row.emp_id }}</template></el-table-column>
          <el-table-column prop="reader_title" label="题名" min-width="150" show-overflow-tooltip />
          <el-table-column prop="author" label="责任者" width="110" show-overflow-tooltip />
          <el-table-column prop="publisher" label="出版社" width="130" show-overflow-tooltip />
          <el-table-column prop="isbn" label="ISBN" width="140" />
          <el-table-column prop="rec_date" label="荐购日期" width="150" />
          <el-table-column label="状态" width="85"><template #default="s">{{ status[s.row.rec_status] }}</template></el-table-column>
          <el-table-column v-if="recScope === 'all'" prop="review_date" label="审核时间" min-width="160" />
          <el-table-column label="操作" width="160">
            <template #default="s">
              <template v-if="s.row.rec_status === 0">
                <el-button size="small" type="success" @click="review(s.row, true)">采纳</el-button>
                <el-button size="small" type="danger" @click="review(s.row, false)">不采纳</el-button>
              </template>
              <span v-else>已处理</span>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="采购管理" name="po">
        <el-alert v-if="!batchAvailable" title="当前服务尚未升级采购验收，请先完成数据库迁移和服务更新" type="warning" :closable="false" class="upgrade-warning" />
        <div class="order-heading">新建采购订单</div>
        <el-form :inline="true" size="small" class="order-form" @submit.prevent="createOrder">
          <el-form-item label="供应商编号"><el-input v-model="orderForm.supplierId" maxlength="40" placeholder="供应商编号" /></el-form-item>
          <el-form-item label="下单日期"><el-date-picker v-model="orderForm.orderDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" /></el-form-item>
          <el-form-item label="ISBN"><el-input v-model="orderForm.isbn" maxlength="20" /></el-form-item>
          <el-form-item label="书名"><el-input v-model="orderForm.title" maxlength="200" /></el-form-item>
          <el-form-item label="责任者"><el-input v-model="orderForm.author" maxlength="100" /></el-form-item>
          <el-form-item label="出版社"><el-input v-model="orderForm.publisher" maxlength="100" /></el-form-item>
          <el-form-item label="出版信息"><el-input v-model="orderForm.publishInfo" maxlength="200" placeholder="出版地/年份（可选）" /></el-form-item>
          <el-form-item><el-button @click="fillFromRec">从荐购带出</el-button></el-form-item>
          <el-form-item label="订购册数"><el-input-number v-model="orderForm.plannedCopies" :min="1" :max="999" /></el-form-item>
          <el-form-item label="订单金额"><el-input-number v-model="orderForm.amount" :min="0" :precision="2" :step="1" /></el-form-item>
          <el-form-item><el-button type="primary" :disabled="!batchAvailable" :loading="orderSaving" @click="createOrder">创建订单</el-button></el-form-item>
        </el-form>
        <el-table :data="orders" size="small" class="po">
          <el-table-column prop="order_no" label="订单号" width="170" />
          <el-table-column prop="supplier_id" label="供应商" width="90" />
          <el-table-column prop="order_date" label="下单日期" width="110" />
          <el-table-column prop="order_amount" label="金额" width="90" />
          <el-table-column prop="order_title" label="书名" min-width="130" />
          <el-table-column prop="order_author" label="责任者" width="110" />
          <el-table-column prop="order_publisher" label="出版社" width="130" />
          <el-table-column label="到货/订购" width="110"><template #default="s">{{ s.row.received_copies }} / {{ s.row.planned_copies ?? '未知' }}</template></el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="s"><el-tag size="small" :type="s.row.order_status === 2 ? 'success' : 'warning'">{{ ['在途', '部分到货', '已完成'][s.row.order_status] }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="170">
            <template #default="s"><el-button v-if="s.row.order_status !== 2" text type="primary" :disabled="!batchAvailable" @click="goReceive(s.row)">去验收</el-button><el-button text type="primary" @click="showHistory(s.row)">验收记录</el-button></template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="到货验收" name="receive">
        <el-alert v-if="!batchAvailable" title="当前服务尚未升级采购验收，请先完成数据库迁移和服务更新" type="warning" :closable="false" class="upgrade-warning" />
        <el-table :data="openOrders" size="small" class="po">
          <el-table-column prop="order_no" label="订单号" width="170" />
          <el-table-column prop="supplier_id" label="供应商" width="90" />
          <el-table-column prop="order_date" label="下单日期" width="110" />
          <el-table-column prop="order_amount" label="金额" width="90" />
          <el-table-column prop="order_title" label="书名" min-width="130" />
          <el-table-column prop="order_author" label="责任者" width="110" />
          <el-table-column prop="order_publisher" label="出版社" width="130" />
          <el-table-column label="到货/订购" width="110"><template #default="s">{{ s.row.received_copies }} / {{ s.row.planned_copies ?? '未知' }}</template></el-table-column>
          <el-table-column label="状态" width="95"><template #default="s"><el-tag size="small" type="warning">在途/部分到货</el-tag></template></el-table-column>
          <el-table-column label="操作" width="170">
            <template #default="s">
              <el-button text type="primary" :disabled="!batchAvailable" @click="selectOrder(s.row)">选择验收</el-button>
              <el-button text type="primary" :disabled="!batchAvailable" @click="showHistory(s.row)">验收记录</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-divider>到书验收登记（合格生成验收单；验收后为“加工中”，编目完成后上架；不合格生成差异单）</el-divider>
        <el-form :inline="true" size="small">
          <el-form-item><el-input v-model="form.orderNo" placeholder="订单号" style="width: 160px" /></el-form-item>
          <el-form-item><el-input v-model="form.isbn" placeholder="ISBN" style="width: 150px" /></el-form-item>
          <el-form-item><el-input v-model="form.title" placeholder="书名" style="width: 170px" /></el-form-item>
          <el-form-item><el-input v-model="form.locationId" placeholder="馆藏地" style="width: 110px" /></el-form-item>
          <el-form-item><el-input-number v-model="form.qty" :min="1" :max="10" /></el-form-item>
          <el-form-item><el-button type="primary" :disabled="!batchAvailable" :loading="checkinSaving" @click="checkin">确认验收</el-button></el-form-item>
        </el-form>

        <el-divider>差异单</el-divider>
        <el-table :data="diffs" size="small">
          <el-table-column prop="diff_no" label="差异单号" width="150" />
          <el-table-column prop="order_no" label="订单号" width="160" />
          <el-table-column prop="isbn" label="实际ISBN" width="140" />
          <el-table-column prop="order_isbn" label="订单ISBN" width="140" />
          <el-table-column prop="title" label="实际书名" min-width="150" />
          <el-table-column prop="order_title" label="订单书名" min-width="150" />
          <el-table-column prop="qty" label="数量" width="70" />
          <el-table-column label="差异类型" width="100"><template #default="s">{{ diffType[s.row.diff_type] || s.row.diff_type }}</template></el-table-column>
          <el-table-column prop="remark" label="原因" min-width="160" />
          <el-table-column label="处理状态" width="95"><template #default="s">{{ diffStatus[s.row.handle_status] || s.row.handle_status }}</template></el-table-column>
          <el-table-column prop="create_time" label="生成时间" width="160" />
        </el-table>
        <el-empty v-if="!diffs.length" description="暂无差异单" :image-size="70" />
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="history.show" :title="'验收记录 · ' + history.orderNo" width="600px">
      <el-table :data="history.rows">
        <el-table-column prop="checkin_no" label="验收单号" min-width="150" />
        <el-table-column prop="checkin_date" label="验收日期" width="120" />
        <el-table-column prop="copies" label="册数" width="80" />
        <el-table-column prop="create_by" label="操作人" min-width="90" />
      </el-table>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.po { margin-bottom: 8px; }
.order-heading { font-size: 14px; font-weight: 600; color: #24435d; margin-bottom: 14px; }
.order-form { padding-bottom: 8px; margin-bottom: 12px; border-bottom: 1px solid #e4ebf0; }
.rec-filter { margin-bottom: 14px; }
.upgrade-warning { margin-bottom: 16px; }
</style>
