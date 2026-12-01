<script setup>
import { computed, nextTick, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { navigation as allNavigation } from "./router/index.js";
import { canVisit, visibleNavigation } from './auth/access.js';
import { awardMenuServices, isServiceActive } from './modules/m3/navigation.js';
import { session, login, logout } from './auth/session.js';
import { campusMode } from './api/deployment.js';
import { useRouter } from 'vue-router';
import ActionButton from './components/ActionButton.vue';
import AppIcon from "./components/AppIcon.vue";
import schoolLogo from "./assets/school-logo.png";

const route = useRoute();
const router = useRouter();
const navigation = computed(() => visibleNavigation(allNavigation, session.user));
const sidebarNavigation = computed(() => navigation.value.map(item =>
  item.name === 'awards' ? { ...item, services: awardMenuServices(item.services) } : item));
const signingOut = ref(false);
const switching = ref(false);
const accountGroups = [
  { label: '学生', accounts: [
    { username: 'student-a', businessId: 'M202441093', label: '学生 · 小明' },
    { username: 'student-b', businessId: 'M202441094', label: '学生 · 小红' },
    { username: 'student-c', businessId: 'M202441095', label: '学生 · 张宇' },
  ] },
  { label: '老师', accounts: [
    { username: 'teacher-a', businessId: 'E202600001', label: '老师 · 李华' },
    { username: 'teacher-b', businessId: 'E202600003', label: '老师 · 王芳' },
    { username: 'teacher-c', businessId: 'E202600004', label: '老师 · 陈晨' },
  ] },
  { label: '管理', accounts: [
    { username: 'admin', businessId: 'E202600002', label: '管理 · 贾怡' },
  ] },
];
const switchAccounts = accountGroups.flatMap(group => group.accounts);
const currentAccount = computed(() => switchAccounts.find(account => account.businessId === session.user?.businessId)?.username || '');
async function switchPortal(event) {
  if (import.meta.env.MODE === 'campus') return;
  const username = event.target.value;
  event.target.value = currentAccount.value;
  if (switching.value || signingOut.value || username === currentAccount.value) return;
  if (!session.user.demoSwitchEnabled || !switchAccounts.some(account => account.username === username)) return;
  switching.value = true;
  try {
    const user = await login(username, 'admin123');
    await router.replace(canVisit(allNavigation, user, route) ? route.fullPath : { name: 'home' });
    mobileOpen.value = false;
  } catch (error) {
    session.notice = `切换失败：${error.message}。请检查账号状态。`;
  } finally { switching.value = false; }
}
async function signOut() {
  if (signingOut.value || switching.value) return;
  signingOut.value = true;
  try {
    await logout();
    if (campusMode) window.location.assign('/');
    else await router.replace({ name: 'login' });
  }
  catch (error) { session.notice = error.message; }
  finally { signingOut.value = false; }
}
const mobileOpen = ref(false);
const expandedModule = ref(route.name);
const activeService = computed(() =>
  navigation.value
    .find((item) => item.name === route.name)
    ?.services?.find((service) => service.id === route.params.service),
);
const main = ref(null);
watch(
  () => route.fullPath,
  async () => {
    mobileOpen.value = false;
    expandedModule.value = route.name;
    await nextTick();
    main.value?.focus({ preventScroll: true });
  },
);
</script>

<template>
  <RouterView v-if="route.meta.public" />
  <div v-else-if="session.user" class="authenticated-app">
  <a class="skip-link" href="#main-content">跳到主要内容</a>
  <header class="app-header">
    <RouterLink
      :to="{ name: 'home' }"
      class="school-brand"
      aria-label="北京科技大学研究生管理系统首页"
    >
      <img :src="schoolLogo" alt="北京科技大学" width="216" height="40" />
    </RouterLink>
    <div class="system-name">
      <strong>研究生管理系统</strong><span>研究生教育 · 综合服务</span>
    </div>
    <div class="header-meta">
      <AppIcon name="user" :size="18" />
      <span>{{ session.user.profile?.name || session.user.businessId }} · {{ session.user.profile?.roleName || session.user.role }}</span>
      <a v-if="campusMode" href="/portal.html">返回门户</a>
      <ActionButton :loading="signingOut" :disabled="switching" @click="signOut">{{ signingOut ? '正在退出…' : '退出登录' }}</ActionButton>
    </div>
    <button
      class="mobile-toggle"
      type="button"
      :aria-expanded="mobileOpen"
      aria-controls="main-navigation"
      :aria-label="mobileOpen ? '关闭菜单' : '展开菜单'"
      @click="mobileOpen = !mobileOpen"
    >
      <AppIcon :name="mobileOpen ? 'close' : 'menu'" />
    </button>
  </header>

  <div class="app-layout">
    <aside class="sidebar" :class="{ 'sidebar--open': mobileOpen }">
      <div v-if="!campusMode && session.user.demoSwitchEnabled" class="portal-switcher" :aria-busy="switching">
        <label for="portal-select">切换角色与用户</label>
        <select id="portal-select" :value="currentAccount" :disabled="switching || signingOut" @change="switchPortal">
          <option v-if="!currentAccount" value="" disabled>{{ session.user.profile?.name || '当前账号' }}</option>
          <optgroup v-for="group in accountGroups" :key="group.label" :label="group.label">
            <option v-for="account in group.accounts" :key="account.username" :value="account.username">{{ account.label }}</option>
          </optgroup>
        </select>
        <span v-if="switching" role="status">正在切换…</span>
      </div>
      <p class="nav-caption">服务导航</p>
      <nav id="main-navigation" aria-label="主菜单">
        <div v-for="item in sidebarNavigation" :key="item.name" class="nav-group">
          <div
            class="nav-group-row"
            :class="{ 'nav-group-row--active': route.name === item.name }"
          >
            <RouterLink
              :to="{ name: item.name }"
              class="nav-item"
              :class="{ 'nav-item--active': route.name === item.name }"
              :aria-current="
                route.name === item.name && !route.params.service
                  ? 'page'
                  : undefined
              "
              @click="
                expandedModule = item.name;
                mobileOpen = false;
              "
            >
              <AppIcon :name="item.icon" /><span>{{ item.label }}</span>
            </RouterLink>
            <button
              v-if="item.services"
              type="button"
              class="nav-expand"
              :aria-expanded="expandedModule === item.name"
              :aria-controls="`navigation-${item.name}`"
              :aria-label="`${expandedModule === item.name ? '收起' : '展开'}${item.label}`"
              @click="
                expandedModule = expandedModule === item.name ? null : item.name
              "
            >
              <AppIcon
                name="chevron"
                :size="15"
                :class="{
                  'nav-expand-icon--open': expandedModule === item.name,
                }"
              />
            </button>
          </div>
          <ul
            v-if="item.services"
            v-show="expandedModule === item.name"
            :id="`navigation-${item.name}`"
            class="subnavigation"
            :aria-label="`${item.label}业务`"
          >
            <li v-for="service in item.services" :key="service.id">
              <RouterLink
                :to="{ name: item.name, params: { service: service.id }, query: service.navigationQuery }"
                class="subnav-item"
                :class="{
                  'subnav-item--active':
                    route.name === item.name &&
                    isServiceActive(service, route.params.service),
                }"
                :aria-current="
                  route.name === item.name &&
                  isServiceActive(service, route.params.service)
                    ? 'page'
                    : undefined
                "
                @click="mobileOpen = false"
                >{{ service.label }}</RouterLink
              >
            </li>
          </ul>
        </div>
      </nav>
      <div class="sidebar-note">
        <span class="note-mark" />
        <p>求实 · 鼎新</p>
        <span>研究生教育 · 综合服务</span>
      </div>
    </aside>
    <main id="main-content" ref="main" class="main-content" tabindex="-1">
      <div v-if="session.notice" class="auth-error auth-notice" role="alert">
        <span>{{ session.notice }}</span>
        <button type="button" @click="session.notice = ''" aria-label="关闭提示">关闭</button>
      </div>
      <div class="breadcrumb">
        <span>研究生服务</span><AppIcon name="chevron" :size="13" /><span>{{
          route.meta.title
        }}</span>
        <template v-if="activeService">
          <AppIcon name="chevron" :size="13" /><span>{{
            activeService.label
          }}</span>
        </template>
      </div>
      <RouterView :key="session.user.userId" />
      <footer class="app-footer">
        <span>北京科技大学 · 研究生管理系统</span>
      </footer>
    </main>
  </div>
  </div>
  <p v-else class="session-loading" role="status">正在确认登录状态…</p>
</template>
