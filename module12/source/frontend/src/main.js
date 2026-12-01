import { createApp, h, nextTick } from 'vue'
import { createRouter, createWebHistory, RouterView } from 'vue-router'
import 'element-plus/dist/index.css'
import App from './App.vue'
import Portal from './portal/Portal.vue'
import { campusMode, setSession, token } from './portal/session'
import { load } from './portal/store'
import { api } from './clinic'
import Clinical from './modules/clinical/Clinical.vue'
import Pharmacy from './modules/pharmacy-billing/Pharmacy.vue'
import Health from './modules/health/Health.vue'
import Operations from './modules/operations/Operations.vue'
import './style.css'
import './portal/portal.css'
import './portal/student-home-v2.js'
import './portal/staff-portal-v2.js'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', name: 'login', component: Portal },
    { path: '/student/vaccines', redirect: { name: 'student', query: { panel: 'vaccine' } } },
    { path: '/student/consult', redirect: { name: 'student' } },
    { path: '/student/:page?', name: 'student', component: Portal },
    { path: '/staff/:page?', name: 'staff', component: Portal },
    { path: '/workspace', component: App, meta: { staff: true }, children: [
      { path: '', name: 'clinical', component: Clinical },
      { path: 'pharmacy', name: 'pharmacy', component: Pharmacy, alias: '/pharmacy' },
      { path: 'health', name: 'health', component: Health, alias: '/health' },
      { path: 'operations', name: 'operations', component: Operations, alias: '/operations' },
    ] },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
  scrollBehavior: (to) => {
    const section = to.hash && document.getElementById(to.hash.slice(1))
    return section ? { el: section, top: 85 } : { top: 0 }
  },
})

// The portable edition's existing dashboard scripts share Vue's route history.
window.addEventListener('clinic:navigate', ({ detail }) => {
  router[detail.replace ? 'replace' : 'push'](detail.path)
})
window.addEventListener('clinic:refresh', ({ detail }) => { load().finally(detail) })
router.afterEach(async () => {
  await nextTick()
  window.dispatchEvent(new Event('clinic:route'))
})

router.beforeEach(async (to) => {
  if (!to.meta.staff) return
  if (!campusMode && !token.value) return { name: 'login' }
  try {
    const user = await api('/portal/me')
    if (user.role !== 'staff') return { name: 'student' }
  } catch (error) {
    if (campusMode && error.status === 401) return false
    if (error.code === 'UNAUTHENTICATED') setSession()
    return { name: 'login' }
  }
})

createApp({ render: () => h(RouterView) }).use(router).mount('#app')
