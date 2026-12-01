<script setup>
import { onMounted, ref } from 'vue'
import { Plus } from 'lucide-vue-next'
import { day, displayTime, metrics, request } from '../api'
import Overlay from '../components/Overlay.vue'
import Pager from '../components/Pager.vue'

const profileNames = {
  TEACHING: '教学为主', TEACH_RESEARCH: '教学科研', RESEARCH: '科研为主',
  ADMIN: '行政', SUPPORT: '教辅', DUAL: '双肩挑',
}
const items = ref([])
const total = ref(0)
const page = ref(1)
const selected = ref(null)
const form = ref(null)
const error = ref('')
const issue = ref('')
const saving = ref(false)
const percentage = value => Number((value * 100).toFixed(2))

async function load(next = 1) {
  error.value = ''
  try {
    const result = await request('/assessment-rules?' + new URLSearchParams({ page: next }))
    items.value = result.items
    total.value = result.total
    page.value = next
  } catch (e) { error.value = e.message }
}
onMounted(() => load())

function begin(rule) {
  const policy = rule.payload
  selected.value = null
  issue.value = ''
  form.value = {
    effectiveFrom: day(), reason: '', a: policy.a, b: policy.b, c: policy.c, quota: percentage(policy.quotaRate),
    target: { ...policy.target },
    profiles: Object.fromEntries(Object.entries(policy.profiles).map(([name, weights]) =>
      [name, Object.fromEntries(Object.entries(weights).map(([metric, weight]) => [metric, percentage(weight)]))])),
  }
}

async function save() {
  saving.value = true
  issue.value = ''
  try {
    const { effectiveFrom, reason, quota, profiles, ...rest } = form.value
    const ratio = percent => Math.round(percent * 100) / 10000
    const configuration = {
      ...rest, quotaRate: ratio(quota),
      profiles: Object.fromEntries(Object.entries(profiles).map(([name, weights]) =>
        [name, Object.fromEntries(Object.entries(weights).map(([metric, weight]) => [metric, ratio(weight)]))])),
    }
    await request('/assessment-rules', { method: 'POST', body: { effectiveFrom, reason, configuration } })
    form.value = null
    await load()
  } catch (e) { issue.value = e.message }
  finally { saving.value = false }
}
</script>

<template>
  <header class="page-heading">
    <div><h1>考核规则</h1><p>发布考核方案，查看各版本的生效日期和指标口径。</p></div>
    <div class="inline-options">
      <RouterLink to="/assess" class="button">返回年度考核</RouterLink>
      <button v-if="items.length" class="button primary" @click="begin(items[0])"><Plus :size="17" /> 发布新版本</button>
    </div>
  </header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <section class="panel">
    <div class="table-wrap"><table>
      <thead><tr><th>版本</th><th>生效日期</th><th>发布时间</th><th>发布人</th><th>操作</th></tr></thead>
      <tbody><tr v-for="rule in items" :key="rule.rule_id">
        <td>{{ rule.version_no }}</td><td>{{ rule.effective_from }}</td><td>{{ displayTime(rule.published_at) }}</td>
        <td>{{ rule.publisher || '系统初始配置' }}</td>
        <td><button class="button" @click="selected = rule">查看规则</button></td>
      </tr></tbody>
    </table></div>
    <p v-if="!items.length" class="empty">暂无考核规则。</p>
    <Pager :page="page" :total="total" @change="load" />
  </section>
  <Overlay v-if="selected" :title="selected.version_no" wide @close="selected = null">
    <p>等级门槛 A ≥ {{ selected.payload.a }}，B ≥ {{ selected.payload.b }}，C ≥ {{ selected.payload.c }}。
      A 级名额上限为 {{ percentage(selected.payload.quotaRate) }}%。</p>
    <h3 class="subheading">指标目标值</h3>
    <div class="inline-options"><span v-for="(target, metric) in selected.payload.target" :key="metric">{{ metrics[metric] }} {{ target }}</span></div>
    <h3 class="subheading">岗位指标权重</h3>
    <ul class="item-list"><li v-for="(weights, name) in selected.payload.profiles" :key="name">
      {{ profileNames[name] }}<small>{{ Object.entries(weights).map(([metric, weight]) =>
        metrics[metric] + ' ' + percentage(weight) + '%').join(' · ') }}</small>
    </li></ul>
    <div class="form-actions"><button class="button primary" @click="begin(selected)">以此版本新建</button></div>
  </Overlay>
  <Overlay v-if="form" title="发布考核规则" :busy="saving" wide @close="form = null">
    <form @submit.prevent="save">
      <p class="hint">发布会生成独立版本。已冻结的考核批次继续使用原版本。</p>
      <div class="fields">
        <label>生效日期<input v-model="form.effectiveFrom" type="date" :min="day()" required></label>
        <label>A 级名额上限（%）<input v-model.number="form.quota" type="number" min="0" max="100" step="0.01" required></label>
        <label v-for="grade in ['a','b','c']" :key="grade">{{ grade.toUpperCase() }} 级门槛<input v-model.number="form[grade]" type="number" min="0.01" max="100" step="0.01" required></label>
      </div>
      <h3 class="subheading">指标目标值</h3>
      <div class="fields"><label v-for="(_, metric) in form.target" :key="metric">{{ metrics[metric] }}
        <input v-model.number="form.target[metric]" type="number" min="0.0001" max="99999999" step="0.0001" required></label></div>
      <h3 class="subheading">岗位指标权重（%）</h3>
      <fieldset v-for="(weights, name) in form.profiles" :key="name">
        <legend>{{ profileNames[name] }}</legend>
        <div class="fields"><label v-for="(_, metric) in weights" :key="metric">{{ metrics[metric] }}
          <input v-model.number="weights[metric]" type="number" min="0" max="100" step="0.01" required></label></div>
      </fieldset>
      <label>发布依据<textarea v-model="form.reason" minlength="3" maxlength="200" required /></label>
      <p v-if="issue" class="error" role="alert">{{ issue }}</p>
      <div class="form-actions"><button class="button primary" :disabled="saving">确认发布</button></div>
    </form>
  </Overlay>
</template>

<style scoped>
fieldset { border: 1px solid var(--line); border-radius: 8px; margin: 0 0 12px; padding: 12px; }
legend { padding: 0 5px; font-weight: 600; }
</style>
