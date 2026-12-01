<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { roles, menus } from '../config/roles'
import { currentUser, logout } from '../store/auth'

const route = useRoute()
const router = useRouter()
const roleKey = computed(() => route.meta.role || 'visitor')
const role = computed(() => roles.find((r) => r.key === roleKey.value))
const user = currentUser()

// 学生角色按身份过滤菜单：留学生(I)只保留 HSK；本校学生(U)隐藏 HSK
const menuItems = computed(() => {
  const items = menus[roleKey.value] || []
  if (roleKey.value !== 'student') return items
  const intl = user?.type === 'intl'
  return items.filter((it) => {
    const isHome = (it.path || '').endsWith('/home')
    if (isHome) return true
    if (it.intlOnly) return intl
    return !intl
  })
})

const activeMenu = computed(() => route.path)

const roleLabel = computed(() => {
  if (user?.type === 'intl') return '留学生'
  if (user?.type === 'local') return '学生'
  return role.value?.name || ''
})

async function doLogout() {
  await logout()
  location.assign('/')
}
</script>

<template>
  <el-container class="layout">
    <el-aside width="240px" class="aside">
      <div class="brand">
        <div class="brand-title">对外交流系统</div>
        <div class="brand-sub">北京科技大学 · {{ roleLabel }}</div>
      </div>
      <el-menu
        :default-active="activeMenu"
        router
        background-color="#001529"
        text-color="#c0c4cc"
        active-text-color="#ffffff"
        class="menu"
      >
        <template v-for="item in menuItems" :key="item.title">
          <el-sub-menu v-if="item.children" :index="item.title">
            <template #title>
              <el-icon><component :is="item.icon" /></el-icon>
              <span>{{ item.title }}</span>
            </template>
            <el-menu-item v-for="child in item.children" :key="child.path" :index="child.path">
              <el-icon><component :is="child.icon" /></el-icon>
              <span>{{ child.title }}</span>
            </el-menu-item>
          </el-sub-menu>
          <el-menu-item v-else :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </template>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="header-title">{{ roleLabel }}工作台</div>
        <div style="display: flex; align-items: center; gap: 12px">
          <span v-if="user" class="account">{{ user.account }}</span>
          <el-button v-if="user" size="small" @click="doLogout">退出登录</el-button>
          <el-button v-else size="small" @click="location.assign('/')">退出</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout { height: 100vh; }
.aside { background: #001529; overflow-x: hidden; }
.brand { height: 64px; display: flex; flex-direction: column; justify-content: center; padding: 0 20px; color: #fff; }
.brand-title { font-size: 16px; font-weight: 600; }
.brand-sub { font-size: 12px; color: #909399; margin-top: 4px; }
.menu { border-right: none; }
.header { display: flex; align-items: center; justify-content: space-between; background: #fff; border-bottom: 1px solid #e4e7ed; }
.header-title { font-size: 18px; font-weight: 600; }
.account { font-size: 13px; color: #606266; }
.main { background: #f5f7fa; }
</style>
