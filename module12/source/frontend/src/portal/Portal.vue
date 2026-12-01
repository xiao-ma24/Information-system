<script setup>
import { computed, defineAsyncComponent, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Bell, CalendarDays, ChevronRight, ClipboardList, Cross, FileClock, FilePenLine, HeartPulse, House,
  LogOut, Menu, MessageCircle, Package, Receipt, Stethoscope, Syringe, Users, Wallet,
} from 'lucide-vue-next'
import { signOut } from '../clinic'
import { data, load, loadError, refreshOnChange, act, number, pending } from './store'
import { campusMode, setSession, token } from './session'
import PortalModal from './PortalModal.vue'
import Student from './Student.vue'
import Staff from './Staff.vue'
import avatar from './assets/avatar.webp'
import seal from './assets/seal.webp'

const Login = import.meta.env.MODE === 'campus' ? null : defineAsyncComponent(() => import('./Login.vue'))

const studentNav = [
  ['home', '首页', House], ['booking', '预约挂号', CalendarDays], ['visits', '我的就诊', FileClock],
  ['billing', '门诊缴费', Wallet], ['reports', '检查报告', ClipboardList], ['vaccines', '疫苗接种', Syringe],
  ['profile', '健康档案', HeartPulse],
  ['account', '个人中心', Users], ['receipts', '我的缴费记录', Receipt],
]
const staffNav = [
  ['home', '工作台', House], ['visits', '今日接诊', Stethoscope], ['patients', '患者列表', Users],
  ['records', '病历书写', FilePenLine], ['orders', '医嘱管理', ClipboardList], ['checks', '检查申请', Cross],
  ['profiles', '健康档案', HeartPulse], ['statistics', '科室统计', FileClock], ['dispense', '药品出库', Package],
  ['exams', '体检录入', ClipboardList], ['billing', '收费结算', Wallet], ['schedule', '排班发号源', CalendarDays],
  ['vaccinations', '接种登记', Syringe],
]
const route = useRoute()
const router = useRouter()
const modal = ref('')
const menuOpen = ref(false)
const signingOut = ref(false)
const kind = computed(() => data.value?.user.role)
const navigation = computed(() => kind.value === 'staff' ? staffNav : studentNav)
const page = computed(() => navigation.value.find(([id]) => id === route.params.page)?.[0] || 'home')
const messages = computed(() => {
  if (!data.value) return []
  if (kind.value === 'staff') return data.value.consults.filter((row) => !row.answer)
    .map((row) => ({ id: row.id, title: row.name + ' · 在线问诊', text: row.question, to: 'checks', query: { tab: 'consult' } }))
  return [
    ...data.value.notices,
    ...data.value.consults.filter((row) => row.answer).map((row) => ({ id: row.id, title: '医生已回复问诊', text: row.answer })),
    ...data.value.reports.filter((row) => row.result && !row.viewed).map((row) => ({ id: row.id, title: row.name + '报告已发布', to: 'reports' })),
  ]
})
const unread = computed(() => messages.value.filter((item) => !data.value.seen.includes(item.id)))
const target = (name) => name === 'vaccines' && kind.value === 'student'
  ? { name: 'student', params: { page: '' }, query: { panel: 'vaccine' } }
  : { name: kind.value === 'staff' ? 'staff' : 'student', params: { page: name === 'home' ? '' : name } }

watch([kind, () => route.name, () => route.params.page], () => {
  if (kind.value && route.name !== kind.value) router.replace(target('home'))
  else if (kind.value && route.params.page && page.value !== route.params.page) router.replace(target('home'))
  if (!campusMode && !kind.value && !token.value && route.name !== 'login') router.replace({ name: 'login' })
}, { immediate: true })
watch(token, (value) => {
  if (!value) router.replace({ name: 'login' })
})
watch(() => route.fullPath, () => { menuOpen.value = false; modal.value = '' })

let disconnect
onMounted(() => {
  if (campusMode || token.value) load()
  disconnect = refreshOnChange()
})
onUnmounted(() => disconnect?.())

async function login(session) {
  setSession(session.token)
  await load()
  router.replace({ name: session.user.role })
}

async function logout() {
  signingOut.value = true
  try {
    await signOut()
    modal.value = ''
  } catch (error) {
    modal.value = 'logout-error'
  } finally {
    signingOut.value = false
  }
}

async function openMessage(message) {
  if (!data.value.seen.includes(message.id)) await act('seen', { ids: [message.id] })
  if (message.to) {
    const destination = target(message.to)
    router.push({ ...destination, query: message.query || destination.query })
  }
  modal.value = ''
}
</script>

<template>
  <Login v-if="!campusMode && !token" @login="login" />
  <main v-else-if="!data" class="portal-load">
    <p role="status">{{ loadError || '正在加载校医院数据…' }}</p>
    <button v-if="loadError" class="portal-btn primary" @click="load">重新加载</button>
    <a v-if="campusMode && loadError" class="portal-text-btn" href="/portal.html">返回校园门户</a>
  </main>
  <div v-else class="portal-shell" :class="kind">
    <header class="portal-top">
      <button class="portal-icon-button nav-toggle" aria-label="打开导航" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen"><Menu :size="23" /></button>
      <RouterLink v-if="kind === 'student'" class="portal-brand shm-brand shm-ustb-brand" :to="target('home')">
        <span class="shm-brand-icon"><img :src="seal" alt="北京科技大学校徽"></span>
        <span class="shm-ustb-brand-text">北京科技大学校医院</span>
      </RouterLink>
      <RouterLink v-else class="portal-brand" :to="target('home')">校医院管理系统</RouterLink>
      <div class="portal-top-actions">
        <template v-if="kind === 'student'">
          <RouterLink class="portal-user" :to="target('account')" aria-label="个人中心">
            <img :src="avatar" alt="">
            <span><strong>{{ data.user.name }}</strong><small>{{ data.patient.campus_id }}</small></span>
          </RouterLink>
          <button class="portal-icon-button notification" type="button" aria-label="消息通知" @click="modal = 'messages'">
            <Bell :size="22" /><span v-if="unread.length" class="unread-dot"></span>
          </button>
        </template>
        <template v-else>
          <span class="portal-clinic-label">内科诊室</span>
          <span class="staff-name">{{ data.user.name }}</span><time>{{ data.day }}</time>
          <button class="portal-text-btn notification" type="button" @click="modal = 'messages'">
            <MessageCircle :size="20" />消息<span v-if="unread.length" class="unread-dot"></span>
          </button>
          <span class="call-number">当前叫号 {{ data.current ? number(data.current.sequence) : '—' }}</span>
        </template>
        <button class="portal-text-btn logout-button" type="button" @click="modal = 'logout'"><LogOut :size="19" /><span>退出登录</span></button>
      </div>
    </header>
    <aside class="portal-side" :class="{ open: menuOpen }">
      <nav aria-label="主导航">
        <template v-for="([id, title, icon], index) in navigation" :key="id">
          <p v-if="kind === 'student' && index === 1" class="portal-nav-caption">健康服务</p>
          <p v-if="kind === 'staff' && id === 'dispense'" class="portal-nav-caption">窗口与运营</p>
          <RouterLink :to="target(id)" :class="{ active: page === id }" :aria-current="page === id ? 'page' : undefined">
            <component :is="icon" :size="20" /><span>{{ title }}</span>
            <ChevronRight v-if="kind === 'staff'" class="portal-chevron" :size="14" />
          </RouterLink>
        </template>
      </nav>
    </aside>
    <button v-if="menuOpen" class="portal-overlay" aria-label="收起导航" @click="menuOpen = false"></button>
    <main class="portal-main">
      <p v-if="loadError" class="portal-form-error" role="alert">{{ loadError }} <button class="portal-text-btn" @click="load">重试</button></p>
      <Student v-if="kind === 'student'" :page="page" />
      <Staff v-else :page="page" />
    </main>
    <PortalModal v-if="modal === 'messages'" title="消息通知" @close="modal = ''">
      <div class="portal-message-list">
        <button v-for="message in messages" :key="message.id" class="portal-message" :class="{ unread: !data.seen.includes(message.id) }" @click="openMessage(message)">
          <strong>{{ message.title }}</strong><span v-if="message.text">{{ message.text }}</span>
        </button>
        <p v-if="!messages.length" class="portal-empty">暂无消息</p>
      </div>
      <div class="portal-dialog-actions" v-if="unread.length">
        <button class="portal-btn" :disabled="pending" @click="act('seen', { ids: unread.map((item) => item.id) })">全部标为已读</button>
      </div>
    </PortalModal>
    <PortalModal v-if="modal === 'logout' || modal === 'logout-error'" title="退出登录" @close="modal = ''">
      <p>{{ modal === 'logout-error' ? '退出失败，请重试。' : '确定退出当前账号？' }}</p>
      <div class="portal-dialog-actions">
        <button class="portal-btn" @click="modal = ''">取消</button>
        <button class="portal-btn primary" :disabled="signingOut" @click="logout">确认退出</button>
      </div>
    </PortalModal>
  </div>
</template>
