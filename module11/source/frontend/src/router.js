import { createRouter, createWebHashHistory } from 'vue-router'
import { store } from './store'
import Login from './views/Login.vue'
import Catalog from './views/Catalog.vue'
import MyLibrary from './views/MyLibrary.vue'
import SeatBook from './views/SeatBook.vue'
import MySeats from './views/MySeats.vue'
import Recommend from './views/Recommend.vue'
import Services from './views/Services.vue'
import Desk from './views/Desk.vue'
import Acq from './views/Acq.vue'
import Space from './views/Space.vue'
import Console from './views/Console.vue'
import Dashboard from './views/Dashboard.vue'
import Workbench from './views/Workbench.vue'
import Holdings from './views/Holdings.vue'

const routes = [
  { path: '/login', component: Login, meta: { public: true } },
  { path: '/catalog', component: Catalog, meta: { roles: ['reader', 'staff', 'admin'] } },
  { path: '/my-library', component: MyLibrary, meta: { roles: ['reader'] } },
  { path: '/seat', component: SeatBook, meta: { roles: ['reader'] } },
  { path: '/my-seats', component: MySeats, meta: { roles: ['reader'] } },
  { path: '/recommend', component: Recommend, meta: { roles: ['reader'] } },
  { path: '/services', component: Services, meta: { roles: ['reader', 'staff', 'admin'] } },
  { path: '/desk', component: Desk, meta: { roles: ['staff', 'admin'] } },
  { path: '/acq', component: Acq, meta: { roles: ['staff', 'admin'] } },
  { path: '/space', component: Space, meta: { roles: ['staff', 'admin'] } },
  { path: '/console', component: Console, meta: { roles: ['admin'] } },
  { path: '/dashboard', component: Dashboard, meta: { roles: ['staff', 'admin'] } },
  { path: '/workbench', component: Workbench, meta: { roles: ['staff', 'admin'] } },
  { path: '/holdings', component: Holdings, meta: { roles: ['staff', 'admin'] } },
  { path: '/', redirect: '/catalog' }
]

export const router = createRouter({ history: createWebHashHistory(import.meta.env.BASE_URL), routes })

router.beforeEach(async (to) => {
  if (to.meta.public) return true
  if (!store.user) await store.me()
  if (!store.user) return '/login'
  if (to.meta.roles && !to.meta.roles.includes(store.user.role)) return '/catalog'
  return true
})

// 重新部署后旧会话的分块文件已失效，加载失败时整页刷新到目标路由
router.onError((error, to) => {
  const msg = String(error && error.message || error)
  if (/dynamically imported module|Importing a module script|Loading chunk|ChunkLoadError/i.test(msg)) {
    location.href = location.pathname + '#' + (to && to.fullPath || '/catalog')
    location.reload()
  }
})
