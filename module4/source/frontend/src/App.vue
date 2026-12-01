<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, BarChart3, Bell, BookOpen, Building2, CalendarDays, ChevronRight, ClipboardCheck, ClipboardList, Database, GraduationCap,
  House, IdCard, KeyRound, LogOut, Menu, Plane, Repeat2, Upload, UsersRound } from 'lucide-vue-next'
import { changePassword, identify, login, logout, role, roleLabel, session, label } from './api'

const router = useRouter()
const route = useRoute()
const username = ref('')
const password = ref('')
const replacement = ref('')
const pending = ref(false)
const error = ref('')
const message = ref('')
const mobile = ref(false)
const dateLabel = new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric', weekday: 'long', timeZone: 'Asia/Shanghai' }).format()
const groups = [
  { label: '工作台', items: [['/', '工作台', House], ['/profile', '我的档案', IdCard]] },
  { label: '人事业务', items: [['/people', '人员档案', UsersRound, ['HR','DEPT','COLLEG','LEAD']],
    ['/leave', '请销假', CalendarDays], ['/training', '培训学时', BookOpen], ['/abroad', '出国境', Plane],
    ['/movement', '人员异动', Repeat2, ['HR','DEPT','COLLEG','LEAD']], ['/assess', '年度考核', ClipboardCheck]] },
  { label: '数据与待办', items: [['/inbox', '待我办理', ClipboardList, ['HR','DEPT','COLLEG','LEAD']],
    ['/statistics', '师资统计', BarChart3, ['HR','DEPT','COLLEG','LEAD']],
    ['/exchange', '数据交换', Upload, ['HR']], ['/notices', '业务提醒', Bell], ['/cloud', '云端资料', Database]] },
]
function visibleLink(path, roles) {
  return (path !== '/cloud' || session.reference?.cloud_sync) && (!roles || role(...roles))
}
const userRole = computed(() => {
  const staffRoles = (session.user?.roles || []).filter(code => code !== 'SELF')
  return staffRoles.map(roleLabel).join(' / ') || label('POST', session.user?.post_type)
})
const initials = computed(() => session.user?.emp_name?.slice(-2) || '')
onMounted(async () => {
  try { await identify() } catch {}
  session.ready = true
})
watch(() => route.fullPath, () => { mobile.value = false })
watch([() => session.user, () => route.path], () => {
  if (session.user && route.meta.roles && !role(...route.meta.roles)) router.replace('/')
})
async function signIn() {
  error.value = ''
  message.value = ''
  pending.value = true
  try {
    await login(username.value.trim(), password.value)
    password.value = ''
  } catch (issue) { error.value = issue.message }
  finally { pending.value = false }
}
async function resetPassword() {
  error.value = ''
  pending.value = true
  try {
    await changePassword(password.value, replacement.value)
    password.value = ''
    replacement.value = ''
    message.value = '密码已更新，请用新密码登录。'
  } catch (issue) { error.value = issue.message }
  finally { pending.value = false }
}
async function signOut() {
  try { await logout(); await router.replace('/') }
  catch (issue) { error.value = issue.message }
}
</script>

<template>
  <div v-if="!session.ready" class="loading" role="status">正在加载工作台…</div>
  <div v-else-if="!session.user || session.user.must_reset_password" class="login-layout">
    <div class="login-story">
      <div class="login-brand"><span class="brand-mark"><GraduationCap :size="27" /></span><span>高校人事管理</span></div>
      <div>
        <p class="login-kicker">教职工服务与管理</p>
        <h1>师资人事<br>管理系统</h1>
        <p class="login-summary">查阅个人档案，办理人事事务，核对年度考核依据。</p>
      </div>
      <span class="login-tag">课程演示环境 · 虚构数据</span>
    </div>
    <div class="login-panel">
      <form v-if="!session.user" class="login-form" @submit.prevent="signIn">
        <div class="login-form-icon"><Building2 :size="24" /></div>
        <h2>登录系统</h2>
        <p class="muted">使用本人的工号和密码进入工作台。</p>
        <label>工号<input v-model="username" autocomplete="username" placeholder="例如 E202600004" maxlength="10" pattern="[Ee][0-9]{9}" title="请输入 E 开头、后接九位数字的工号" required></label>
        <label>密码<input v-model="password" type="password" autocomplete="current-password" placeholder="输入密码" required></label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <p v-if="message" class="success" role="status">{{ message }}</p>
        <button class="button primary login-submit" :disabled="pending">登录 <ArrowRight :size="18" /></button>
      </form>
      <form v-else class="login-form" @submit.prevent="resetPassword">
        <div class="login-form-icon"><KeyRound :size="24" /></div>
        <h2>设置个人密码</h2>
        <p class="muted">首次登录后请修改临时密码，再重新登录。</p>
        <label>临时密码<input v-model="password" type="password" autocomplete="current-password" required></label>
        <label>新密码<input v-model="replacement" minlength="12" maxlength="72" type="password" autocomplete="new-password" required></label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button class="button primary login-submit" :disabled="pending">保存并重新登录 <ArrowRight :size="18" /></button>
        <button type="button" class="button" @click="signOut">退出登录</button>
      </form>
    </div>
  </div>
  <div v-else class="shell">
    <div v-if="mobile" class="mobile-mask" @click="mobile = false"></div>
    <aside class="sidebar" :class="{ expanded: mobile }">
      <RouterLink class="brand" to="/">
        <span class="brand-mark"><GraduationCap :size="24" /></span>
        <span>师资人事管理<span class="brand-caption">高校教职工服务</span></span>
      </RouterLink>
      <nav aria-label="系统导航">
        <div v-for="group in groups" :key="group.label" class="nav-group">
          <span class="nav-label">{{ group.label }}</span>
          <template v-for="[path, title, Icon, roles] in group.items" :key="path">
            <RouterLink v-if="visibleLink(path, roles)" :to="path" class="nav-item" exact-active-class="active">
              <component :is="Icon" :size="18" :stroke-width="1.7" />{{ title }}
            </RouterLink>
          </template>
        </div>
      </nav>
      <div class="sidebar-bottom"><span class="avatar">{{ initials }}</span><div><strong>{{ session.user.emp_name }}</strong><small>{{ userRole }}</small></div>
        <button class="icon-button logout" aria-label="退出登录" title="退出登录" @click="signOut"><LogOut :size="18" /></button></div>
    </aside>
    <section class="body">
      <header class="topbar">
        <button class="icon-button mobile-toggle" type="button" aria-label="打开导航" @click="mobile = !mobile"><Menu :size="21" /></button>
        <div class="crumb"><span>师资人事</span><ChevronRight :size="14" /><strong>{{ route.meta.title }}</strong></div>
        <div class="top-meta"><span class="environment"><i></i>课程演示</span><span class="top-date">{{ dateLabel }}</span>
          <RouterLink to="/notices" class="icon-button" aria-label="业务提醒"><Bell :size="18" /></RouterLink>
        </div>
      </header>
      <main id="content" class="content">
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <RouterView :key="route.path" />
      </main>
    </section>
  </div>
</template>

