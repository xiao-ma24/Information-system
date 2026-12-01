<script setup>
import { computed, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { Activity, Building2, ChevronRight, Cross, HeartPulse, Pill, Stethoscope } from 'lucide-vue-next'
import { connect, refresh, state, today } from './clinic.js'

const route = useRoute()
const modules = [
  { name: 'clinical', title: '诊疗服务', detail: '医生工作台', icon: Stethoscope },
  { name: 'pharmacy', title: '药品与收费', detail: '药房工作台', icon: Pill },
  { name: 'health', title: '健康与公卫', detail: '健康管理', icon: HeartPulse },
  { name: 'operations', title: '综合运营', detail: '运营管理', icon: Building2 },
]
const current = computed(() => modules.find((module) => module.name === route.name))
const headerDate = computed(() => {
  const day = state.overview?.day ?? today()
  return new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai', year: 'numeric', month: 'long', day: 'numeric', weekday: 'long',
  }).format(new Date(`${day}T04:00:00Z`))
})
let disconnect
onMounted(() => { disconnect = connect(); refresh() })
onUnmounted(() => disconnect?.())
</script>

<template>
  <div class="app-shell">
    <aside class="sidebar">
      <RouterLink class="brand" :to="{ name: 'clinical' }" aria-label="校医院管理系统首页">
        <span class="brand-mark"><Cross :size="21" :stroke-width="2.5" /></span>
        <span><strong>校医院管理系统</strong><small>CAMPUS CLINIC</small></span>
      </RouterLink>
      <div class="side-divider"></div>
      <div class="nav-label">业务工作区</div>
      <nav class="module-nav" aria-label="业务工作区">
        <RouterLink v-for="module in modules" :key="module.name" :to="{ name: module.name }">
          <component :is="module.icon" :size="18" />
          <span>{{ module.title }}</span>
          <ChevronRight class="nav-chevron" :size="14" />
        </RouterLink>
      </nav>
      <div class="sidebar-foot">
        <div class="demo-label"><span class="side-status"></span><span>教学演示环境</span></div>
        <div class="side-user">
          <span class="avatar side-avatar">校</span>
          <div><strong>校医院</strong><small>本地演示工作区</small></div>
        </div>
      </div>
    </aside>

    <div class="app-main">
      <header class="topbar">
        <div class="breadcrumb"><span>{{ current?.title }}</span><ChevronRight :size="13" /><strong>{{ current?.detail }}</strong></div>
        <div class="top-actions">
          <RouterLink class="button" :to="{ name: 'staff' }">返回医生工作站</RouterLink>
          <span class="today">{{ headerDate }}</span>
          <span class="top-line"></span>
          <span class="connection" :class="{ offline: !state.online || state.error }"><span></span>{{ state.online && !state.error ? '已连接' : '连接中' }}</span>
        </div>
      </header>
      <main class="main-content">
        <div v-if="state.error" class="surface error-panel" role="alert">
          <Activity :size="20" /> {{ state.error }} <button class="button" @click="refresh">重新连接</button>
        </div>
        <div v-if="!state.overview && !state.error" class="surface empty-state">正在加载校医院数据…</div>
        <RouterView v-if="state.overview" />
      </main>
    </div>
  </div>
</template>
