<script setup>
import { onMounted, ref } from 'vue'
import { Download } from 'lucide-vue-next'
import { day, options, request, session } from '../api'

const year = ref(day().slice(0, 4))
const org = ref('')
const post = ref('')
const report = ref(null)
const applied = ref('')
const loading = ref(false)
const error = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ year: year.value, org: org.value, post: post.value }).toString()
    report.value = await request('/stats?' + params)
    applied.value = params
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}
async function download() {
  error.value = ''
  try {
    const response = await request('/stats/export?' + applied.value, { raw: true })
    const url = URL.createObjectURL(await response.blob())
    const link = document.createElement('a')
    link.href = url
    link.download = '师资统计.xlsx'
    link.click()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch (e) { error.value = e.message }
}
onMounted(load)
</script>

<template>
  <header class="page-heading">
    <div><h1>师资统计</h1><p>按年度、机构和岗位查询，并导出当前结果。</p></div>
    <button class="button" :disabled="!report || loading" @click="download"><Download :size="16" /> 导出 XLSX</button>
  </header>
  <section class="panel">
    <div class="panel-heading"><h2>统计条件</h2></div>
    <form class="filters" @submit.prevent="load">
      <label>培训和考核年度<input v-model="year" pattern="20[0-9]{2}" maxlength="4" required></label>
      <label>机构（含下级）<select v-model="org">
        <option value="">当前授权范围</option>
        <option v-for="item in session.reference.organizations" :key="item.org_id" :value="item.org_id">{{ item.org_name }}</option>
      </select></label>
      <label>岗位类别<select v-model="post">
        <option value="">全部岗位</option>
        <option v-for="item in options('POST')" :key="item.code" :value="item.code">{{ item.name }}</option>
      </select></label>
      <button class="button primary" :disabled="loading">查询</button>
    </form>
  </section>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <template v-if="report">
    <section class="panel">
      <div class="panel-heading"><h2>汇总结果</h2></div>
      <div class="panel-body">
        <p class="caption">{{ report.range }} · {{ report.post }} · 年度 {{ report.year }} · 截至 {{ report.as_of }}</p>
        <dl class="detail-grid">
          <div><dt>在职人员</dt><dd>{{ report.active_employees }}</dd></div>
          <div><dt>在办事项</dt><dd>{{ report.open_cases }}</dd></div>
          <div><dt>认定培训学时</dt><dd>{{ report.training.recognized_hours }}</dd></div>
          <div><dt>培训认定记录</dt><dd>{{ report.training.recognized_count }}</dd></div>
          <div><dt>考核参评人数</dt><dd>{{ report.assessment.roster }}</dd></div>
          <div><dt>已归档考核</dt><dd>{{ report.assessment.archived }}</dd></div>
          <div><dt>优秀考核</dt><dd>{{ report.assessment.excellent }}</dd></div>
        </dl>
        <p class="caption">在职人数和在办事项统计当前状态。培训按结业年度，考核按考核年度。历史业务的机构按办理归属，岗位按当前档案。</p>
      </div>
    </section>
    <section class="panel">
      <div class="panel-heading"><h2>当前在职岗位分布</h2></div>
      <div class="table-wrap"><table>
        <thead><tr><th>岗位类别</th><th>人数</th></tr></thead>
        <tbody><tr v-for="item in report.posts" :key="item.post_type"><td>{{ item.post_name }}</td><td>{{ item.total }}</td></tr></tbody>
      </table></div>
      <p v-if="!report.posts.length" class="empty">所选范围暂无在职人员。</p>
    </section>
  </template>
</template>
