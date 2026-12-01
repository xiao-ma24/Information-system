<script setup>
import { onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { get } from '../api'

const loading = ref(false)
const sections = ref([
  { name: '读者荐购', path: '/api/recommend?scope=pending', to: '/acq?tab=rec', rows: [], fields: ['rec_no', 'reader_title'], error: '' },
  { name: '研修间申请', path: '/api/seat/room-applications', to: '/space?tab=room', rows: [], fields: ['room_apply_no', 'purpose'], error: '' },
  { name: '违约申诉', path: '/api/seat/violations?scope=appeal', to: '/space?tab=vio', rows: [], fields: ['violation_no', 'appeal_reason'], error: '' },
  { name: '文献查询', path: '/api/desk/lit?scope=open', to: '/services?tab=lit', rows: [], fields: ['query_no', 'demand'], error: '' },
  { name: '论文核验', path: '/api/desk/thesis?scope=open', to: '/services?tab=thesis', rows: [], fields: ['verify_no', 'ACH_TITLE'], error: '' }
])

async function load() {
  loading.value = true
  try {
    await Promise.all(sections.value.map(async section => {
      try { section.rows = await get(section.path); section.error = '' }
      catch (error) { section.error = error.message; section.rows = [] }
    }))
  } finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <div class="workbench">
    <div class="toolbar"><span>待处理事项</span><el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button></div>
    <div class="work-grid">
      <section v-for="section in sections" :key="section.name" class="work-section">
        <header><h2>{{ section.name }}</h2><router-link :to="section.to">进入处理</router-link></header>
        <p v-if="section.error" class="error">加载失败：{{ section.error }}</p>
        <template v-else>
          <p class="count">待处理 <strong>{{ section.rows.length === 200 ? '200+' : section.rows.length }}</strong> 条</p>
          <ul v-if="section.rows.length">
            <li v-for="(row, index) in section.rows.slice(0, 3)" :key="index"><span>{{ row[section.fields[0]] }}</span><span>{{ row[section.fields[1]] || '—' }}</span></li>
          </ul>
          <p v-else class="empty">暂无待处理事项</p>
        </template>
      </section>
    </div>
  </div>
</template>

<style scoped>
.toolbar { display: flex; align-items: center; justify-content: space-between; padding: 0 0 16px; font-weight: 600; color: #164f7c; }
.work-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
.work-section { background: #fff; border: 1px solid #dce4eb; padding: 18px 20px; min-width: 0; }
.work-section header { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding-bottom: 12px; border-bottom: 1px solid #e4ebf0; }
.work-section h2 { margin: 0; font-size: 16px; color: #24435d; }
.work-section a { font-size: 13px; color: #075da3; text-decoration: none; white-space: nowrap; }
.count, .empty, .error { font-size: 13px; color: #6a7781; }
.count strong { font-size: 22px; color: #075da3; margin: 0 4px; }
.error { color: #b42318; }
ul { list-style: none; padding: 0; margin: 0; }
li { display: flex; gap: 14px; padding: 8px 0; border-top: 1px solid #edf1f4; font-size: 13px; color: #53616a; }
li span:first-child { flex: none; }
li span:last-child { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
@media (max-width: 760px) { .work-grid { grid-template-columns: 1fr; } }
</style>
