<script setup>
import { onMounted, ref } from 'vue'
import { Bell, RefreshCcw } from 'lucide-vue-next'
import { displayTime, request, role } from '../api'
import Overlay from '../components/Overlay.vue'
import Pager from '../components/Pager.vue'
import Status from '../components/Status.vue'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const error = ref('')
const modalError = ref('')
const selected = ref(null)
const opinion = ref('')
const message = ref('')
const busy = ref(false)
async function load(next = 1) {
  try {
    const result = await request('/notices?page=' + next)
    rows.value = result.items
    total.value = result.total
    page.value = next
  } catch (issue) { error.value = issue.message }
}
async function scan() {
  busy.value = true
  error.value = ''
  try {
    const output = await request('/jobs/due', { method: 'POST' })
    message.value = '检查完成：生效异动 ' + output.applied_movements + ' 件，新增提醒 ' + output.new_notices + ' 条，待复查 ' + output.failed + ' 件。'
    await load()
  } catch (issue) { error.value = issue.message }
  finally { busy.value = false }
}
async function closeNotice() {
  modalError.value = ''
  busy.value = true
  try {
    await request('/notices/' + selected.value.notice_id + '/close', { method: 'POST', body: { opinion: opinion.value } })
    selected.value = null
    await load()
  } catch (issue) { modalError.value = issue.message }
  finally { busy.value = false }
}
onMounted(() => load())
</script>
<template>
  <header class="page-heading"><div><h1>业务提醒</h1><p>核对到期事项、归国证明和考核更正。</p></div>
    <button v-if="role('HR')" class="button" :disabled="busy" @click="scan"><RefreshCcw :size="16" /> 检查到期事项</button></header>
  <p v-if="error" class="error" role="alert">{{ error }}</p><p v-if="message" class="success" role="status">{{ message }}</p>
  <section class="panel"><div class="panel-heading"><h2>提醒列表</h2></div>
    <div class="table-wrap"><table><thead><tr><th>事项</th><th>人员</th><th>状态</th><th>生成时间</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in rows" :key="row.notice_id"><td>{{ row.message }}</td><td>{{ row.emp_name }}</td>
        <td><Status :state="row.status" /></td><td>{{ displayTime(row.created_at) }}</td>
        <td><button class="button" @click="selected = row; opinion = ''; modalError = ''">查看</button></td></tr></tbody>
    </table></div>
    <div v-if="!rows.length" class="empty"><Bell :size="27" /> 暂无提醒</div>
    <Pager :page="page" :total="total" @change="load" />
  </section>
  <Overlay v-if="selected" title="业务提醒详情" :busy="busy" @close="selected = null">
    <p>{{ selected.message }}</p><p class="caption">{{ selected.biz_id }} · {{ displayTime(selected.created_at) }}</p>
    <p v-if="selected.resolution" class="success">{{ selected.resolution }}</p>
    <form v-if="selected.status === 'OPEN' && (!selected.notice_type.startsWith('ASSESS_') || role('HR'))" @submit.prevent="closeNotice">
      <label>处理结论<textarea v-model="opinion" minlength="3" maxlength="500" required /></label>
      <p v-if="modalError" class="error" role="alert">{{ modalError }}</p>
      <div class="form-actions"><button class="button primary" :disabled="busy">办结提醒</button></div>
    </form>
  </Overlay>
</template>

