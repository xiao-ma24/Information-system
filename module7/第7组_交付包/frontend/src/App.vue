<template>
  <!-- 登录页：不显示侧边栏和顶栏 -->
  <router-view v-if="isLoginPage" />

  <!-- 正常布局 -->
  <el-container v-else class="layout">
    <el-aside width="220px" class="aside">
      <div class="logo">固定资产管理</div>
      <el-menu
        :default-active="activeMenu"
        router
        background-color="#304156"
        text-color="#bfcbd9"
        active-text-color="#409EFF"
      >
        <!-- ===== 我的资产：所有登录用户可见 ===== -->
        <el-menu-item index="/my">
          <el-icon><HomeFilled /></el-icon>
          <span>我的资产</span>
        </el-menu-item>

        <el-menu-item index="/my-apply">
          <el-icon><Document /></el-icon>
          <span>我的申请</span>
        </el-menu-item>

        <!-- ===== 管理人员专属功能 ===== -->
        <template v-if="user.isManager">
          <div class="menu-group">管理功能</div>
          <el-menu-item index="/audit">
            <el-icon><Stamp /></el-icon>
            <span>审核中心</span>
            <span v-if="auditCount > 0" class="menu-badge">{{ auditCount }}</span>
          </el-menu-item>
          <el-menu-item index="/person">
            <el-icon><User /></el-icon>
            <span>人员信息</span>
          </el-menu-item>
          <el-menu-item index="/job">
            <el-icon><Grid /></el-icon>
            <span>办公工位</span>
          </el-menu-item>
          <el-menu-item index="/office">
            <el-icon><OfficeBuilding /></el-icon>
            <span>办公用房</span>
          </el-menu-item>
          <el-menu-item index="/lease/dashboard">
            <el-icon><House /></el-icon>
            <span>周转住房</span>
          </el-menu-item>
          <el-menu-item index="/venue">
            <el-icon><Calendar /></el-icon>
            <span>教学场地</span>
          </el-menu-item>
          <el-menu-item index="/asset">
            <el-icon><User /></el-icon>
            <span>个人资产视图</span>
          </el-menu-item>
          <el-menu-item index="/equipment">
            <el-icon><Box /></el-icon>
            <span>设备资产</span>
          </el-menu-item>
        </template>

        <!-- ===== 普通教师提示 ===== -->
        <div v-else class="teacher-tip">
          <el-icon><InfoFilled /></el-icon>
          <span>您可以查看本人资产、提交借用申请，申请将由资产管理人员审核</span>
        </div>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="title">北京科技大学 · 固定资产管理系统</span>
        <div class="header-right">
          <el-tag v-if="user.isManager" type="warning" size="small" effect="plain">
            管理人员
          </el-tag>
          <el-tag v-else type="success" size="small" effect="plain">
            教职工
          </el-tag>
          <span class="user-name">{{ user.empName || '未登录' }}</span>
          <el-dropdown @command="handleCommand">
            <span class="dropdown-trigger">
              <el-avatar :size="28" class="avatar">{{ (user.empName || '?').charAt(0) }}</el-avatar>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  工号：{{ user.empId }}
                </el-dropdown-item>
                <el-dropdown-item disabled>
                  {{ user.orgName || user.orgId }} · {{ user.roleName }}
                </el-dropdown-item>
                <el-dropdown-item divided command="my">我的资产</el-dropdown-item>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  User, Grid, OfficeBuilding, House, Calendar, Box,
  HomeFilled, ArrowDown, InfoFilled, Document, Stamp
} from '@element-plus/icons-vue'
import { logout } from '@/api/auth'
import { auditSummary } from '@/api/audit'
import { TOKEN_KEY, USER_KEY } from '@/api/request'

const route = useRoute()
const router = useRouter()

/** 是否登录页 */
const isLoginPage = computed(() => route.path === '/login')

/**
 * 当前用户
 * <p>
 * 注意：不能用 computed ！localStorage 不是 Vue 的响应式数据，
 * computed 只有在依赖变化时才会重算。App.vue 在登录页就挂载了，
 * 那时 localStorage 还是空的，computed 会缓存空对象，
 * 登录成功后也不会重算，导致顶栏一直显示「未登录」。
 * <p>
 * 正确做法：用 ref 保存，在路由变化时重新读取。
 */
const user = ref(readUser())

function readUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || '{}')
  } catch {
    return {}
  }
}

// 路由一变就重新读一次用户信息（登录、登出都会触发）
watch(
  () => route.path,
  () => {
    user.value = readUser()
    loadAuditCount()
  }
)

/** 待审核数量（管理人员） */
const auditCount = ref(0)

async function loadAuditCount() {
  if (!user.value.isManager) return
  try {
    const res = await auditSummary()
    auditCount.value = res.data?.total || 0
  } catch (e) {
    auditCount.value = 0
  }
}

/** 侧边栏高亮项 */
const activeMenu = computed(() => {
  if (route.path.startsWith('/lease/')) return '/lease/dashboard'
  return route.path
})

onMounted(loadAuditCount)

async function handleCommand(cmd) {
  if (cmd === 'my') {
    router.push('/my')
    return
  }
  if (cmd === 'logout') {
    try {
      await ElMessageBox.confirm('确认退出登录？', '提示', { type: 'warning' })
    } catch {
      return
    }
    try {
      await logout()
    } catch (e) {
      ElMessage.error('退出失败，请重试')
      return
    }
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
    ElMessage.success('已退出登录')
    window.location.replace('/')
  }
}
</script>

<style scoped>
.layout {
  height: 100vh;
}

.aside {
  background-color: #304156;
  overflow-x: hidden;
  overflow-y: auto;
}

.logo {
  height: 60px;
  line-height: 60px;
  text-align: center;
  color: #fff;
  font-size: 17px;
  font-weight: bold;
  background-color: #2b3a4d;
}

/* 菜单分组标题 */
.menu-group {
  padding: 12px 20px 6px;
  font-size: 11px;
  color: #6f7f96;
  letter-spacing: 1px;
}

/* 教师提示 */
.menu-badge {
  margin-left: auto;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: #f56c6c;
  color: #fff;
  font-size: 11px;
  line-height: 18px;
  text-align: center;
  font-weight: 600;
}

.teacher-tip {
  display: flex;
  gap: 8px;
  margin: 16px 14px;
  padding: 12px 13px;
  background: rgba(255, 255, 255, 0.06);
  border-radius: 8px;
  font-size: 12px;
  color: #93a3bb;
  line-height: 1.7;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e6e6e6;
}

.title {
  font-size: 16px;
  font-weight: bold;
  color: #303133;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-name {
  font-size: 13px;
  color: #606266;
}

.dropdown-trigger {
  display: flex;
  align-items: center;
  gap: 3px;
  cursor: pointer;
  outline: none;
}

.avatar {
  background: #409eff;
  color: #fff;
  font-size: 13px;
}
</style>
