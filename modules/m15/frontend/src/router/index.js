import { createRouter, createWebHistory } from 'vue-router'
import { roles, menus } from '../config/roles'
import { loadUser } from '../store/auth'

const Login = () => import('../views/Login.vue')
const MainLayout = () => import('../layouts/MainLayout.vue')

const views = import.meta.glob('../views/**/*.vue')
const viewKeys = Object.keys(views)
function view(path) {
  const key = `../views${path}.vue`.toLowerCase()
  const hit = viewKeys.find((k) => k.toLowerCase() === key)
  return hit ? views[hit] : (() => import('../views/Placeholder.vue'))
}

function collectChildren(roleKey) {
  const children = []
  const prefix = `/${roleKey}/`
  const walk = (list) => {
    for (const item of list) {
      if (item.path) {
        children.push({
          path: item.path.replace(prefix, ''),
          name: item.path,
          component: view(item.path),
          meta: { title: item.title },
        })
      }
      if (item.children) walk(item.children)
    }
  }
  walk(menus[roleKey] || [])
  return children
}

const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', name: 'login', component: Login },
  ...roles.map((r) => ({
    path: `/${r.key}`,
    component: MainLayout,
    meta: { role: r.key },
    children: [
      { path: '', redirect: `/${r.key}/home` },
      ...collectChildren(r.key),
    ],
  })),
  { path: '/:pathMatch(.*)*', redirect: '/login' },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
})

// 导航守卫：角色界面需登录，且只能进本人角色；访客公开
router.beforeEach(async (to) => {
  const role = to.meta.role
  if (role === 'visitor') return true
  let user
  try {
    user = await loadUser()
  } catch {
    return '/visitor'
  }
  if (!user) return '/visitor'
  if (!role) return to.path === '/login' ? `/${user.role}` : true
  if (user.role !== role) return `/${user.role}`
  return true
})

export default router
