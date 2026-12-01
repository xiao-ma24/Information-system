import { createRouter, createWebHistory } from "vue-router";
import trainingServices from "../modules/m1/services.js";
import degreeServices from "../modules/m2/services.js";
import awardsServices from "../modules/m3/services.js";
import admissionServices from "../modules/m4/services.js";
import { clearSession, restoreSession } from '../auth/session.js';
import { canVisit } from '../auth/access.js';
import { campusMode } from '../api/deployment.js';

export const navigation = [
  { name: "home", label: "首页", icon: "home" },
  {
    name: "training",
    label: "培养管理",
    icon: "book",
    module: "M1",
    services: trainingServices,
  },
  {
    name: "degree",
    label: "学位管理",
    icon: "graduation",
    module: "M2",
    services: degreeServices,
  },
  {
    name: "awards",
    label: "奖助管理",
    icon: "award",
    module: "M3",
    services: awardsServices,
  },
  {
    name: "admission",
    label: "新生入学",
    icon: "school",
    module: "M4",
    services: admissionServices,
  },
];

const loginRoutes = import.meta.env.MODE === 'campus' ? [
  { path: '/login', redirect: { name: 'home' } },
  {
    path: '/session-error', name: 'session-error', component: () => import('../views/SessionErrorView.vue'),
    meta: { title: '无法进入研究生管理', public: true },
  },
] : [
    {
      path: '/login', name: 'login', component: () => import('../views/LoginView.vue'),
      meta: { title: '登录', public: true },
    },
];

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    ...loginRoutes,
    {
      path: "/",
      name: "home",
      component: () => import("../views/HomeView.vue"),
      meta: { title: "首页" },
    },
    {
      path: "/training/:service?",
      name: "training",
      component: () => import("../modules/m1/TrainingView.vue"),
      meta: { title: "培养管理" },
    },
    {
      path: "/degree/:service?",
      name: "degree",
      component: () => import("../modules/m2/DegreeView.vue"),
      meta: { title: "学位管理" },
    },
    {
      path: "/awards/:service?",
      name: "awards",
      component: () => import("../modules/m3/AwardsView.vue"),
      meta: { title: "奖助管理" },
    },
    {
      path: "/admission/:service?",
      name: "admission",
      component: () => import("../modules/m4/AdmissionView.vue"),
      meta: { title: "新生入学" },
    },
    {
      path: "/:pathMatch(.*)*",
      name: "not-found",
      component: () => import("../views/NotFoundView.vue"),
      meta: { title: "页面未找到" },
    },
  ],
  scrollBehavior: () => ({ top: 0 }),
});

router.beforeEach(async (to) => {
  if (to.name === 'session-error') return true;
  let user;
  try { user = await restoreSession(); }
  catch (error) {
    if (campusMode) {
      clearSession();
      return { name: 'session-error', query: { from: to.fullPath, denied: error.status === 403 ? '1' : undefined } };
    }
    return to.name === 'login' ? true : { name: 'login', query: { redirect: to.fullPath, reason: 'service' } };
  }
  if (!user) {
    if (campusMode) return false;
    return to.meta.public ? true : { name: 'login', query: { redirect: to.fullPath } };
  }
  if (to.name === 'login') return { name: 'home' };
  if (!canVisit(navigation, user, to)) return { name: 'home' };
  return true;
});

router.afterEach((to) => {
  document.title = `${to.meta.title} · 研究生管理系统`;
});
export default router;
