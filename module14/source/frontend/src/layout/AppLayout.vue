<template>
  <el-container class="layout">
    <el-aside width="210px" class="aside">
      <div class="brand">
        <el-icon :size="22"><School /></el-icon>
        <span>后勤管理系统</span>
      </div>
      <el-menu
        :default-active="activePath"
        :default-openeds="['/']"
        background-color="#1f2d3d"
        text-color="#c0c4cc"
        active-text-color="#ffffff"
        router
        class="menu"
      >
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <span>{{ m.title }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header height="56px" class="header">
        <div class="header-left">
          <span class="page-title">{{ route.meta?.title || '' }}</span>
          <el-tag v-if="healthy === true" type="success" size="small" effect="plain">后端在线</el-tag>
          <el-tag v-else-if="healthy === false" type="danger" size="small" effect="plain">后端离线</el-tag>
        </div>

        <div class="header-right">
          <el-dropdown @command="onCommand">
            <span class="user">
              <el-avatar :size="26">{{ (user?.name || '?').slice(0, 1) }}</el-avatar>
              <span class="user-name">{{ user?.name || '未登录' }}</span>
              <el-tag size="small" type="info" effect="plain">{{ user?.role || '' }}</el-tag>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>工号：{{ user?.businessId || '—' }}</el-dropdown-item>
                <el-dropdown-item command="profile" divided>个人中心</el-dropdown-item>
                <el-dropdown-item v-if="campusMode" command="portal">返回校园门户</el-dropdown-item>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, onMounted, onBeforeUnmount, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { menuFor } from '../router'
import { session, clearUser } from '../utils/session'
import { campusMode } from '../utils/deployment'
import { authApi, metaApi } from '../api'

const route = useRoute()
const router = useRouter()
const user = computed(() => session.user)

/** 侧边菜单按当前角色过滤 */
const menus = computed(() => menuFor(user.value))

const activePath = computed(() => {
  const found = menus.value.find((m) => m.path === route.path)
  return found ? found.path : route.path
})

// ---------------- 后端探活 ----------------
const healthy = ref(null)
let timer = null

async function ping() {
  try {
    await metaApi.ping()
    healthy.value = true
  } catch {
    healthy.value = false
  }
}

onMounted(() => {
  ping()
  timer = setInterval(ping, 30000)
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})

// ---------------- 退出 ----------------
async function onCommand(cmd) {
  if (cmd === 'portal') {
    window.location.assign('/portal.html')
    return
  }
  if (cmd === 'profile') {
    router.push('/profile')
    return
  }
  if (cmd !== 'logout') return
  try {
    await authApi.logout()
  } catch (error) {
    if (campusMode) {
      ElMessage.error(error.message)
      return
    }
  }
  clearUser()
  if (campusMode) {
    window.location.assign('/')
    return
  }
  ElMessage.success('已退出登录')
  router.replace('/login')
}
</script>

<style scoped>
.layout {
  height: 100vh;
}

.aside {
  background: var(--lg-aside-bg);
  display: flex;
  flex-direction: column;
}

.brand {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 16px;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.5px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.menu {
  border-right: none;
  flex: 1;
}

.header {
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
  z-index: 1;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.page-title {
  font-size: 16px;
  font-weight: 600;
}

.header-right {
  display: flex;
  align-items: center;
}

.user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
}

.user-name {
  font-size: 14px;
}

.main {
  background: var(--lg-bg);
  padding: 0;
  overflow-y: auto;
}
</style>
