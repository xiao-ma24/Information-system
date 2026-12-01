import { createRouter, createWebHistory } from 'vue-router'
import adminRoutes from './routes/admin'
import studentRoutes from './routes/student'
import commonRoutes from './routes/common'
import { setupGuards } from './guards'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [...commonRoutes, ...adminRoutes, ...studentRoutes],
  scrollBehavior: () => ({ top: 0 }),
})

setupGuards(router)

export default router
