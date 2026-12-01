<script setup>
import { onMounted, ref } from 'vue'
import { ClipboardList, RefreshCcw } from 'lucide-vue-next'
import { displayTime, request, types } from '../api'
import Pager from '../components/Pager.vue'
import Status from '../components/Status.vue'

const records = ref([])
const page = ref(1)
const total = ref(0)
const loading = ref(false)
const error = ref('')
const paths = { LEAVE: '/leave', TRAINING: '/training', ABROAD: '/abroad', MOVE: '/movement' }
function destination(item) {
  return item.biz_type === 'ASSESS' ? { path: '/assess', query: { result: item.biz_id } } :
    { path: paths[item.biz_type], query: { case: item.case_id } }
}

async function load(next = 1) {
  loading.value = true
  error.value = ''
  try {
    const result = await request('/cases/inbox?page=' + next)
    records.value = result.items
    total.value = result.total
    page.value = next
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}
onMounted(() => load())
</script>

<template>
  <header class="page-heading">
    <div><h1>待我办理</h1><p>查看当前由你审核、认定或核验的业务。</p></div>
    <button class="button" :disabled="loading" @click="load(page)"><RefreshCcw :size="16" /> 刷新待办</button>
  </header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <section class="panel">
    <div class="panel-heading"><h2>待办记录</h2><p>共 {{ total }} 条</p></div>
    <div class="table-wrap"><table>
      <thead><tr><th>业务</th><th>单号</th><th>申请人</th><th>机构</th><th>状态</th><th>更新时间</th><th>操作</th></tr></thead>
      <tbody><tr v-for="item in records" :key="item.case_id">
        <td>{{ types[item.biz_type] || '年度考核' }}</td><td>{{ item.biz_id }}</td><td>{{ item.emp_name }}</td><td>{{ item.org_name }}</td>
        <td><Status :state="item.status" /></td><td>{{ displayTime(item.updated_at) }}</td>
        <td><RouterLink class="button" :to="destination(item)">前往办理</RouterLink></td>
      </tr></tbody>
    </table></div>
    <div v-if="!records.length" class="empty"><ClipboardList :size="28" /> {{ loading ? '正在查询待办…' : '当前没有待办' }}</div>
    <Pager :page="page" :total="total" @change="load" />
  </section>
</template>
