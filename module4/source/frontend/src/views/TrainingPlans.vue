<script setup>
import { onMounted, ref } from 'vue'
import { Plus } from 'lucide-vue-next'
import { day, displayTime, label, options, request } from '../api'
import Overlay from '../components/Overlay.vue'
import Pager from '../components/Pager.vue'

const items = ref([])
const page = ref(1)
const total = ref(0)
const form = ref(null)
const selected = ref(null)
const saving = ref(false)
const error = ref('')
const issue = ref('')

async function load(next = 1) {
  error.value = ''
  try {
    const result = await request('/training-plans/manage?page=' + next)
    items.value = result.items
    total.value = result.total
    page.value = next
  } catch (e) { error.value = e.message }
}

onMounted(() => load())

function begin() {
  issue.value = ''
  form.value = { name: '', trainType: '01', startDate: day(), employees: '' }
}

async function open(plan) {
  error.value = ''
  try {
    selected.value = { ...plan, roster: await request('/training-plans/' + plan.plan_id + '/roster') }
    issue.value = ''
  } catch (e) { error.value = e.message }
}

function edit() {
  const plan = selected.value
  form.value = { id: plan.plan_id, name: plan.name, trainType: plan.train_type, startDate: plan.start_date,
    employees: plan.roster.map(person => person.emp_id).join('\n') }
  selected.value = null
}

async function save() {
  saving.value = true
  issue.value = ''
  try {
    const { id, employees, ...plan } = form.value
    const body = { ...plan, employees: employees.trim().toUpperCase().split(/[\s,，]+/).filter(Boolean) }
    await request('/training-plans' + (id ? '/' + id : ''), { method: id ? 'PUT' : 'POST', body })
    form.value = null
    await load()
  } catch (e) { issue.value = e.message }
  finally { saving.value = false }
}

async function publish() {
  saving.value = true
  issue.value = ''
  try {
    const result = await request('/training-plans/' + selected.value.plan_id + '/publish', { method: 'POST' })
    Object.assign(selected.value, { published_at: result.published_at, publisher: result.publisher })
    await load(page.value)
  } catch (e) { issue.value = e.message }
  finally { saving.value = false }
}
</script>

<template>
  <header class="page-heading">
    <div><h1>培训名单</h1><p>名单发布后，名单内教师可在「培训学时」提交申请。</p></div>
    <div class="inline-options">
      <RouterLink to="/training" class="button">查看培训申请</RouterLink>
      <button class="button primary" @click="begin"><Plus :size="17" /> 新建名单</button>
    </div>
  </header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <section class="panel">
    <div class="table-wrap"><table>
      <thead><tr><th>培训名称</th><th>培训类别</th><th>开始日期</th><th>人数</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="plan in items" :key="plan.plan_id">
        <td>{{ plan.name }}</td><td>{{ label('TRAIN_TYPE', plan.train_type) }}</td><td>{{ plan.start_date }}</td>
        <td>{{ plan.roster_count }}</td><td>{{ plan.published_at ? '已发布' : '草稿' }}</td>
        <td><button class="button" @click="open(plan)">查看名单</button></td>
      </tr></tbody>
    </table></div>
    <p v-if="!items.length" class="empty">暂无培训名单</p>
    <Pager :page="page" :total="total" @change="load" />
  </section>
  <Overlay v-if="form" :title="form.id ? '修改名单草稿' : '新建培训名单'" :busy="saving" @close="form = null">
    <form @submit.prevent="save">
      <div class="fields">
        <label class="span">培训名称<input v-model="form.name" required maxlength="60"></label>
        <label>培训类型<select v-model="form.trainType"><option v-for="type in options('TRAIN_TYPE')" :key="type.code" :value="type.code">{{ type.name }}</option></select></label>
        <label>开始日期<input v-model="form.startDate" type="date" required></label>
        <label class="span">参训工号<textarea v-model="form.employees" placeholder="一行一个工号，也可用逗号分隔" required /></label>
      </div>
      <p v-if="issue" class="error" role="alert">{{ issue }}</p>
      <div class="form-actions"><button class="button primary" :disabled="saving">保存名单草稿</button></div>
    </form>
  </Overlay>
  <Overlay v-if="selected" :title="selected.name" :busy="saving" @close="selected = null">
    <p v-if="selected.published_at" class="caption">发布于 {{ displayTime(selected.published_at) }} · {{ selected.publisher }}</p>
    <ol class="item-list"><li v-for="person in selected.roster" :key="person.emp_id">
      {{ person.emp_name }} · {{ person.emp_id }}<small>{{ person.org_name }}</small>
    </li></ol>
    <p v-if="issue" class="error" role="alert">{{ issue }}</p>
    <template v-if="!selected.published_at">
      <p class="caption">发布后名单锁定。</p>
      <div class="form-actions">
        <button class="button primary" :disabled="saving" @click="publish">发布名单</button>
        <button class="button" :disabled="saving" @click="edit">修改草稿</button>
      </div>
    </template>
  </Overlay>
</template>
