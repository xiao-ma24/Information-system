<script setup>
import { computed, onMounted, ref } from 'vue'
import { ArrowRight, Bell, CalendarDays, ClipboardCheck, Clock3, GraduationCap, IdCard, LayoutList, UsersRound } from 'lucide-vue-next'
import { displayTime, request, role, session, types } from '../api'
import Status from '../components/Status.vue'

const stats = ref()
const recent = ref([])
const error = ref('')
const loading = ref(true)
const greeting = computed(() => role('HR','COLLEG','DEPT','LEAD') ? '人事业务概览' : '我的业务概览')
const roleLinks = computed(() => [
  { to: role('HR','COLLEG','DEPT','LEAD') ? '/people' : '/profile', name: role('HR','COLLEG','DEPT','LEAD') ? '查看人员档案' : '查看我的档案',
    description: role('HR') ? '核对机构、岗位及账号登记' : '核对机构、岗位及在职状态', icon: IdCard, tone: 'mint' },
  { to: '/leave', name: '办理请销假', description: '提交申请或查看审批与销假进度', icon: CalendarDays, tone: 'sand' },
  { to: '/assess', name: '查询年度考核', description: '查看分项得分、来源依据和处理记录', icon: ClipboardCheck, tone: 'lilac' },
])
const numbers = computed(() => [
  { label: '在职人员', value: stats.value?.active_employees, unit: '人', icon: UsersRound, tone: 'mint' },
  { label: '办理中事项', value: stats.value?.open_cases, unit: '件', icon: Clock3, tone: 'sand' },
  { label: '已认定培训学时', value: stats.value?.training.recognized_hours, unit: '学时', icon: GraduationCap, tone: 'lilac' },
  { label: '已归档考核', value: stats.value?.assessment.archived, unit: '人', icon: ClipboardCheck, tone: 'sky' },
])
const routes = { LEAVE: '/leave', TRAINING: '/training', ABROAD: '/abroad', MOVE: '/movement' }
onMounted(async () => {
  try {
    const [aggregate, cases] = await Promise.all([request('/stats'), request('/cases?size=5')])
    stats.value = aggregate
    recent.value = cases.items
  } catch (issue) { error.value = issue.message }
  finally { loading.value = false }
})
</script>
<template>
  <header class="page-heading">
    <div><p class="eyebrow">{{ session.user.org_name }}</p><h1>{{ greeting }}</h1><p>你好，{{ session.user.emp_name }}。在这里查看和办理授权范围内的事项。</p></div>
    <RouterLink to="/notices" class="button"><Bell :size="17" /> 查看提醒</RouterLink>
  </header>
  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <div class="metric-grid">
    <article v-for="item in numbers" :key="item.label" class="metric-card">
      <span class="feature-icon" :class="item.tone"><component :is="item.icon" :size="21" :stroke-width="1.65" /></span>
      <span class="metric-label">{{ item.label }}</span>
      <strong>{{ item.value ?? '—' }} <small>{{ item.unit }}</small></strong>
    </article>
  </div>
  <div class="page-grid">
    <section class="panel">
      <div class="panel-heading"><div><h2>最近办理</h2><p>按更新时间显示</p></div><RouterLink to="/leave" class="text-link">查看请销假 <ArrowRight :size="16" /></RouterLink></div>
      <div v-if="recent.length" class="table-wrap">
        <table><thead><tr><th>业务</th><th>办理人</th><th>状态</th><th>更新时间</th></tr></thead>
          <tbody><tr v-for="record in recent" :key="record.case_id">
            <td><RouterLink :to="{ path: routes[record.biz_type], query: { case: record.case_id } }" class="record-link">{{ types[record.biz_type] }}</RouterLink></td>
            <td>{{ record.emp_name }}</td><td><Status :state="record.status" /></td><td>{{ displayTime(record.updated_at) }}</td>
          </tr></tbody>
        </table>
      </div>
      <div v-else class="empty"><LayoutList :size="30" :stroke-width="1.35" /><p>{{ loading ? '正在加载办理记录…' : '暂无办理记录' }}</p></div>
    </section>
    <section class="panel">
      <div class="panel-heading"><div><h2>常用入口</h2></div></div>
      <div class="quick-list">
        <RouterLink v-for="link in roleLinks" :key="link.to" :to="link.to" class="quick-item">
          <span class="feature-icon" :class="link.tone"><component :is="link.icon" :size="19" /></span>
          <span><strong>{{ link.name }}</strong><small>{{ link.description }}</small></span><ArrowRight :size="16" />
        </RouterLink>
      </div>
    </section>
  </div>
  <p v-if="stats" class="caption">统计期间 {{ stats.year }} 年 · 人员状态截至 {{ stats.as_of }} · 范围 {{ stats.range }}</p>
</template>

