<template>
  <el-container class="shell">
    <el-header class="shell-header">
      <div class="shell-brand" @click="$router.push('/dashboard')">
        <span class="brand-mark">财</span>
        <span>财务管理系统</span>
      </div>
      <div class="shell-right">
        <span class="shell-user">{{ auth.user?.name }}</span>
        <el-tag size="small" effect="plain" class="role-tag">{{ auth.user?.roleName }}</el-tag>
        <el-dropdown @command="onCommand">
          <span class="shell-more">操作</span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">我的信息（{{ auth.user?.no }}）</el-dropdown-item>
              <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </el-header>

    <el-container class="shell-body">
      <el-aside width="212px" class="shell-aside">
        <div class="aside-caption">一级导航</div>
        <el-menu :default-active="route.path" router class="aside-menu">
          <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
            <span class="menu-dot" />
            <span>{{ m.title }}</span>
          </el-menu-item>
        </el-menu>
        <div class="aside-foot">
          <div>当前权限</div>
          <div class="perm-line">
            <el-tag v-for="p in auth.perms()" :key="p" size="small" type="info" effect="plain" class="perm-tag">{{ p }}</el-tag>
          </div>
        </div>
      </el-aside>

      <el-main class="shell-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { authConfig } from '../api/http'
import { auth } from '../store/auth'

const route = useRoute()
const router = useRouter()

// 菜单与路由 meta.perm 一致：没权限的项不渲染，直接访问会被守卫拦到 403
const ALL = [
  { path: '/dashboard', title: '我的工作台' },
  { path: '/analytics', title: '预算动态', perm: 'ledger.read' },
  { path: '/bills', title: '我的缴费', perm: 'bill.pay' },
  { path: '/requests', title: '我的单据', perm: 'doc.read' },
  { path: '/payslips', title: '我的工资条', perm: 'payslip.read' },
  { path: '/payroll', title: '工资核算', perm: 'payroll.read.all' },
  { path: '/payroll/rules', title: '工资规则', perm: 'payroll.rule' },
  { path: '/payroll/confirm', title: '工资确认', perm: 'payroll.confirm' },
  { path: '/payroll/payment', title: '工资发放', perm: 'payroll.pay' },
  { path: '/approvals', title: '待我签批', perm: 'approve.dept' },
  { path: '/review', title: '报销审核', perm: 'review.finance' },
  { path: '/payments', title: '到账与缴费管理', perm: 'pay.manage' },
  { path: '/unpaid', title: '未缴费名单', perm: 'pay.manage' },
  ...(authConfig.campus ? [] : [{ path: '/demo-data', title: '测试数据', perm: 'pay.manage' }]),
  { path: '/accounts', title: '预算账号台账', perm: 'ledger.read' },
  { path: '/budget/apply', title: '预算建账申请', perm: 'ledger.apply' },
  { path: '/budget/review', title: '预算账号审核', perm: 'ledger.review' },
  { path: '/users', title: '用户与权限', perm: 'admin.user' }
]

const menus = computed(() => ALL.filter((m) => auth.can(m.perm)))

async function onCommand(cmd) {
  if (cmd === 'profile') {
    ElMessage.info(`账号 ${auth.user?.no}　角色 ${auth.user?.roleName}　权限 ${auth.perms().join('、')}`)
    return
  }
  if (cmd === 'logout') {
    await ElMessageBox.confirm('退出后需要重新登录，确认退出？', '提示', { type: 'warning' })
    try {
      await auth.logout()
      if (authConfig.campus) location.assign(authConfig.loginUrl)
      else router.replace('/login')
    } catch {
      ElMessage.error('退出失败，请重试')
    }
  }
}
</script>
