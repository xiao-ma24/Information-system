<script setup>
import { onMounted, ref } from 'vue'
import { ArrowDownToLine, ArrowUpFromLine, Upload } from 'lucide-vue-next'
import { day, displayTime, key, metrics, request, session } from '../api'
import Overlay from '../components/Overlay.vue'
import Pager from '../components/Pager.vue'
import Status from '../components/Status.vue'
const items = ref([])
const total = ref(0)
const page = ref(1)
const mode = ref('')
const form = ref({})
const error = ref('')
const issue = ref('')
const busy = ref(false)
const receipt = ref(null)
const names = { SOURCE:'考核来源', SALARY:'财务工资', EMPLOYEE:'人员信息', MOVEMENT:'人员异动', ASSESS:'考核等级', ATTENDANCE:'销假结果' }
async function load(next = 1) {
  error.value = ''
  try {
    const data = await request('/exchanges?page=' + next)
    items.value = data.items
    total.value = data.total
    page.value = next
  } catch (e) { error.value = e.message }
}
function open(name) {
  issue.value = ''
  form.value = name === 'sources' ? { empId:'E202600004', year:day().slice(0,4), metric:'TEACH', sequence:1, value:90 } :
    { empId:'E202600004', period:day().slice(0,7), salary:'' }
  form.value.messageId = 'DEMO-' + key()
  mode.value = name
}
async function submit() {
  busy.value = true
  issue.value = ''
  try {
    const body = { ...form.value }
    if (mode.value === 'salary' && body.salary === '') body.salary = null
    receipt.value = await request('/exchanges/' + mode.value, { method:'POST', body })
    mode.value = ''
    await load()
  } catch (e) { issue.value = e.message }
  finally { busy.value = false }
}
async function dispatch(row) {
  busy.value = true
  try {
    receipt.value = await request('/exchanges/' + encodeURIComponent(row.message_id) + '/dispatch', { method:'POST' })
    await load(page.value)
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
function show(row) {
  receipt.value = typeof row.receipt === 'string' ? JSON.parse(row.receipt) : row.receipt
}
onMounted(() => load())
</script>
<template>
  <header class="page-heading"><div><h1>数据交换</h1><p>录入模拟来源数据并核对接收、发送回执。</p></div>
    <div class="inline-options"><button v-if="!session.reference?.finance_payroll" class="button" @click="open('salary')"><ArrowDownToLine :size="16" /> 接收模拟工资</button>
      <button class="button primary" @click="open('sources')"><Upload :size="16" /> 接收考核来源</button></div>
  </header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <section class="panel"><div class="panel-heading"><div><h2>交换记录</h2><p>共 {{ total }} 条 · 课程模拟</p></div></div>
    <div class="table-wrap"><table>
      <thead><tr><th>消息号</th><th>方向</th><th>业务</th><th>对象</th><th>状态</th><th>时间</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in items" :key="row.message_id"><td>{{ row.message_id }}</td><td>{{ row.direction === 'IN' ? '接收' : '发送' }}</td>
        <td>{{ names[row.biz_type] || row.biz_type }}</td><td>{{ row.biz_id || '—' }}</td><td><Status :state="row.status" /></td>
        <td>{{ displayTime(row.created_at) }}</td><td>
          <button v-if="row.direction === 'OUT' && row.status === 'QUEUED'" class="button" :disabled="busy" @click="dispatch(row)"><ArrowUpFromLine :size="14" /> 模拟发送</button>
          <button v-else-if="row.receipt" class="button" @click="show(row)">查看回执</button>
        </td></tr></tbody>
    </table></div>
    <p v-if="!items.length" class="empty">暂无交换记录。</p>
    <Pager :page="page" :total="total" @change="load" />
  </section>
  <Overlay v-if="mode" :title="mode === 'salary' ? '接收模拟工资' : '接收模拟考核来源'" :busy="busy" @close="mode = ''">
    <form @submit.prevent="submit">
      <div class="fields">
        <label>工号<input v-model="form.empId" pattern="E[0-9]{9}" required></label>
        <template v-if="mode === 'sources'">
          <label>年度<input v-model="form.year" pattern="20[0-9]{2}" maxlength="4" required></label>
          <label>指标<select v-model="form.metric"><option v-for="(name, metric) in metrics" :key="metric" :value="metric">{{ name }}</option></select></label>
          <label>原始值<input type="number" v-model="form.value" min="0" max="99999999" step="0.0001" required></label>
          <label>来源记录号<input v-model="form.sourceRecord" maxlength="72" minlength="3" required :placeholder="'例 ' + form.empId + '-' + form.metric"></label>
          <label>来源版本序号<input type="number" v-model="form.sequence" min="1" max="99999" step="1" required></label>
          <label v-if="form.sequence > 1" class="span">更正原因<textarea v-model="form.correctionReason" maxlength="250" required /></label>
        </template>
        <template v-else>
          <label>工资期间<input v-model="form.period" type="month" required></label>
          <label>最近月度实发工资<input type="number" v-model="form.salary" min="0" step="0.01" max="99999999.99" placeholder="留空表示待财务提供"></label>
        </template>
        <label class="span">消息号<input v-model="form.messageId" maxlength="76" minlength="3" required></label>
      </div>
      <p v-if="issue" class="error" role="alert">{{ issue }}</p>
      <div class="form-actions"><button class="button primary" :disabled="busy">接收并核验</button></div>
    </form>
  </Overlay>
  <Overlay v-if="receipt" title="模拟交换回执" @close="receipt = null">
    <dl class="detail-grid"><div><dt>消息号</dt><dd>{{ receipt.message_id || '—' }}</dd></div>
      <div><dt>接收状态</dt><dd><Status :state="receipt.status" /></dd></div>
      <div><dt>处理时间</dt><dd>{{ displayTime(receipt.received_at) }}</dd></div>
      <div v-if="receipt.snapshot_id"><dt>来源副本编号</dt><dd>{{ receipt.snapshot_id }}</dd></div>
      <div v-if="receipt.period"><dt>工资期间</dt><dd>{{ receipt.period }}</dd></div>
    </dl>
    <p v-if="receipt.message" class="hint">{{ receipt.message }}</p>
    <p v-if="receipt.correction_review" class="hint">已登记考核更正复核提醒。</p>
    <div v-if="receipt.data" class="hint"><pre>{{ JSON.stringify(receipt.data, null, 2) }}</pre></div>
  </Overlay>
</template>

