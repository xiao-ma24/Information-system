<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Collection, Reading, Grid, Calendar, EditPen, Document, Menu, List, Setting, DataAnalysis, SwitchButton, User, Fold, Expand, Box } from '@element-plus/icons-vue'
import { store } from './store'

const router = useRouter()
const route = useRoute()
const role = computed(() => store.user?.role)
const expanded = ref(false)
const menuInfo = {
  '/workbench': ['审核工作台', List, '馆员工作台'],
  '/holdings': ['馆藏维护', Box, '书籍业务'],
  '/catalog': ['馆藏检索', Collection, '书籍业务'],
  '/my-library': ['我的图书馆', Reading, '书籍业务'],
  '/seat': ['座位预约', Grid, '座位业务'],
  '/my-seats': ['我的预约', Calendar, '座位业务'],
  '/recommend': ['读者荐购', EditPen, '读者服务'],
  '/services': ['服务工单', Document, '读者服务'],
  '/desk': ['借还工作台', List, '书籍业务'],
  '/acq': ['荐购与验收', Collection, '读者服务'],
  '/space': ['座位管理', Grid, '座位业务'],
  '/console': ['系统管理', Setting, '统计与系统管理'],
  '/dashboard': ['统计报表', DataAnalysis, '统计与系统管理']
}
const paths = computed(() => {
  if (role.value === 'reader') return ['/catalog', '/my-library', '/seat', '/my-seats', '/recommend', '/services']
  if (role.value === 'staff') return ['/workbench', '/catalog', '/desk', '/holdings', '/acq', '/space', '/services', '/dashboard']
  if (role.value === 'admin') return ['/workbench', '/dashboard', '/desk', '/holdings', '/acq', '/space', '/services', '/console', '/catalog']
  return []
})
const identityLabel = computed(() => {
  if (role.value === 'admin') return '馆员 · 管理权限'
  if (role.value === 'staff') return '馆员'
  return { student: '学生', employee: '教工' }[store.profile?.identity_type] || '读者'
})
const current = computed(() => menuInfo[route.path] || ['图书馆', Collection, '业务中心'])
watch(() => route.path, () => { expanded.value = false })

async function logout() {
  await store.logout()
  ElMessage.success('已退出')
  router.push('/login')
}
</script>

<template>
  <router-view v-if="$route.meta.public" />
  <div v-else-if="role" class="app-shell">
    <header class="topbar">
      <div class="brand"><img src="/library-wordmark.png" alt="北京科技大学图书馆" /><span class="brand-system">图书馆管理信息系统</span></div>
      <div class="topbar-right"><div class="user-info"><span class="avatar"><el-icon><User /></el-icon></span><div><strong>{{ store.profile?.user_name }}</strong><small>{{ identityLabel }}</small></div></div><el-button text @click="logout"><el-icon><SwitchButton /></el-icon><span class="logout-label">退出登录</span></el-button></div>
    </header>
    <nav class="site-nav" aria-label="业务导航">
        <el-menu :default-active="$route.path" router mode="horizontal" :ellipsis="false" class="menu">
          <el-menu-item v-for="path in paths" :key="path" :index="path" :aria-label="menuInfo[path][0]"><el-icon><component :is="menuInfo[path][1]" /></el-icon><span>{{ menuInfo[path][0] }}</span></el-menu-item>
        </el-menu>
    </nav>
    <div class="app-body">
      <main class="main">
        <div class="content-wrap">
          <div class="breadcrumb">首页 <span>/</span> {{ current[2] }} <span>/</span> <b>{{ current[0] }}</b></div>
          <div class="page-heading"><div><div class="section-name">{{ current[2] }}</div><h1>{{ current[0] }}</h1></div></div>
          <router-view />
        </div>
      </main>
    </div>
  </div>
</template>

<style>
:root { font-family: Inter, "Microsoft YaHei", "PingFang SC", sans-serif; color: #1e2930; background: #f3f6f5; --el-color-primary: #176c64; --el-border-radius-base: 4px; }
* { box-sizing: border-box; }
body { margin: 0; }
.app-shell { min-height: 100vh; }
.topbar { height: 72px; padding: 0 28px; background: #fff; border-bottom: 1px solid #dfe7e4; display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.brand, .topbar-right, .user-info { display: flex; align-items: center; gap: 12px; }
.brand-mark { width: 42px; height: 42px; display: grid; place-items: center; background: #154b78; color: #fff; border-radius: 50%; border: 2px solid #d6e7f1; font-size: 10px; font-weight: 800; }
.brand-divider { height: 32px; width: 1px; background: #dce4e8; margin: 0 5px; }
.brand-system { font-size: 14px; color: #536660; }
.brand strong, .user-info strong { display: block; font-size: 16px; font-weight: 650; }
.brand small { color: #8a9995; font-size: 9px; }
.topbar-right { gap: 24px; }
.avatar { display: grid; place-items: center; width: 35px; height: 35px; border-radius: 50%; color: #176c64; background: #e4f0ed; font-size: 18px; }
.user-info strong { font-size: 13px; }
.user-info small { color: #81908c; font-size: 11px; }
.topbar .el-button { color: #586b66; gap: 7px; }
.app-body { display: flex; min-height: calc(100vh - 72px); }
.sidebar { width: 208px; flex-shrink: 0; background: #fff; border-right: 1px solid #e0e8e5; }
.nav-heading { padding: 27px 24px 10px; color: #95a29e; font-size: 11px; font-weight: 600; }
.nav-toggle { display: none !important; }
.menu.el-menu { border-right: 0; padding: 0 10px; }
.menu .el-menu-item { height: 44px; line-height: 44px; margin: 3px 0; color: #586a65; border-radius: 4px; }
.menu .el-menu-item .el-icon { font-size: 17px; }
.menu .el-menu-item.is-active { color: #176c64; background: #e6f1ee; font-weight: 650; }
.menu .el-menu-item:hover { background: #f1f6f4; }
.main { min-width: 0; flex: 1; padding: 23px 32px 50px; }
.content-wrap { max-width: 1500px; margin: auto; }
.breadcrumb { font-size: 12px; color: #8a9995; margin-bottom: 22px; }
.breadcrumb span { padding: 0 7px; color: #bbc7c3; }
.breadcrumb b { color: #536660; font-weight: 500; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 12px; margin-bottom: 22px; }
.section-name { font-size: 12px; color: #7d8f89; margin-bottom: 7px; }
.page-heading h1 { font-size: 24px; line-height: 1.3; margin: 0; font-weight: 700; }
.main .el-card { border-color: #e1e9e6; border-radius: 4px; box-shadow: 0 2px 9px rgba(30, 57, 48, .035); }
.main .el-card__body { padding: 22px; }
.main .el-card__header { font-weight: 650; border-color: #e8eeeb; }
.main .el-tabs__item { font-size: 14px; }
.main .el-table { --el-table-header-bg-color: #f3f7f5; --el-table-row-hover-bg-color: #f4faf7; --el-table-border-color: #e6edeb; color: #3f514b; }
.main .el-table th.el-table__cell { color: #63766e; font-size: 12px; font-weight: 600; }
.main .el-table td.el-table__cell, .main .el-table th.el-table__cell { padding: 13px 0; }
@media (max-width: 760px) {
  .topbar { height: 62px; padding: 0 15px; }
  .brand strong { font-size: 14px; } .brand small, .brand-divider, .brand-system, .user-info div, .logout-label { display: none; }
  .topbar-right { gap: 8px; } .app-body { min-height: calc(100vh - 62px); }
  .sidebar { width: 56px; } .sidebar.expanded { width: 190px; }
  .nav-heading { padding: 12px 6px 4px; text-align: center; } .nav-heading > span { display: none; }
  .nav-toggle { display: inline-flex !important; } .menu.el-menu { padding: 0 5px; }
  .menu .el-menu-item { padding: 0 12px !important; } .menu .el-menu-item .el-icon { margin: 0; }
  .sidebar:not(.expanded) .menu .el-menu-item span { display: none; } .sidebar.expanded .menu .el-menu-item .el-icon { margin-right: 10px; }
  .main { padding: 18px 14px 35px; } .breadcrumb { margin-bottom: 16px; } .page-heading h1 { font-size: 21px; }
  .main .el-card__body { padding: 15px; }
  .main .el-dialog { width: min(92vw, 640px) !important; }
}
</style>

<style>
:root { --el-color-primary: #075da3; color: #28343e; background: #f4f6f8; }
.topbar { height: 90px; max-width: 1280px; margin: 0 auto; padding: 0 24px; border: 0; }
.app-shell { background: #fff; }
.brand img { display: block; width: 345px; max-width: 38vw; height: auto; }
.brand-system { border-left: 1px solid #ccd9e4; padding-left: 18px; color: #486072; }
.topbar-right { gap: 16px; }
.avatar { color: #075da3; background: #eaf2f8; }
.site-nav { background: #07569a; }
.site-nav .menu.el-menu { display: flex; max-width: 1280px; height: 48px; margin: auto; padding: 0 16px; background: transparent; border: 0; overflow-x: auto; overflow-y: hidden; }
.site-nav .menu .el-menu-item { flex: none; height: 48px; margin: 0; padding: 0 22px !important; border: 0 !important; border-radius: 0; color: #fff; background: transparent; }
.site-nav .menu .el-menu-item .el-icon { display: none; }
.site-nav .menu .el-menu-item:hover, .site-nav .menu .el-menu-item.is-active { color: #fff; background: #034579; }
.site-nav .menu .el-menu-item.is-active span, .site-nav .menu .el-menu-item:hover span { color: #fff; }
.app-body { min-height: calc(100vh - 138px); background: #f4f6f8; }
.main { padding: 24px 24px 60px; }
.content-wrap { max-width: 1232px; }
.breadcrumb { margin-bottom: 20px; color: #7a8790; }
.breadcrumb b { color: #07569a; }
.section-name { display: none; }
.page-heading { padding-bottom: 13px; border-bottom: 1px solid #d3dce4; margin-bottom: 20px; }
.page-heading h1 { color: #174f7c; font-size: 21px; font-weight: 600; }
.main .el-card { box-shadow: none; border-color: #dce4eb; border-radius: 0; }
.main .el-table { --el-table-header-bg-color: #eef4f9; --el-table-row-hover-bg-color: #f4f8fb; --el-table-border-color: #e1e8ee; }
@media (max-width: 760px) {
  .topbar { height: 66px; padding: 0 12px; }
  .brand img { width: 245px; max-width: 62vw; }
  .brand-system { display: none; }
  .site-nav .menu.el-menu { padding: 0; }
  .site-nav .menu .el-menu-item { padding: 0 15px !important; }
  .app-body { min-height: calc(100vh - 114px); }
  .main { padding: 18px 14px 40px; }
}
</style>
