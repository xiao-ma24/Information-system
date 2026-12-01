import '@fontsource-variable/inter/wght.css'
import { createApp } from 'vue'
import { createRouter, createWebHashHistory } from 'vue-router'
import App from './App.vue'
import './style.css'
import Dashboard from './views/Dashboard.vue'
import People from './views/People.vue'
import Cases from './views/Cases.vue'
import Assessment from './views/Assessment.vue'
import Exchange from './views/Exchange.vue'
import Notices from './views/Notices.vue'
import TrainingPlans from './views/TrainingPlans.vue'
import AssessmentRules from './views/AssessmentRules.vue'
import Inbox from './views/Inbox.vue'
import Statistics from './views/Statistics.vue'
import CloudRecords from './views/CloudRecords.vue'

const routes = [
  { path: '/', component: Dashboard, meta: { title: '工作台' } },
  { path: '/profile', component: People, props: { own: true }, meta: { title: '我的档案' } },
  { path: '/people', component: People, meta: { title: '人员档案', roles: ['HR', 'DEPT', 'COLLEG', 'LEAD'] } },
  { path: '/leave', component: Cases, props: { type: 'LEAVE' }, meta: { title: '请销假' } },
  { path: '/training', component: Cases, props: { type: 'TRAINING' }, meta: { title: '培训学时' } },
  { path: '/training-plans', component: TrainingPlans, meta: { title: '培训名单', roles: ['HR'] } },
  { path: '/abroad', component: Cases, props: { type: 'ABROAD' }, meta: { title: '出国境' } },
  { path: '/movement', component: Cases, props: { type: 'MOVE' }, meta: { title: '人员异动', roles: ['HR', 'DEPT', 'COLLEG', 'LEAD'] } },
  { path: '/assess', component: Assessment, meta: { title: '年度考核' } },
  { path: '/assessment-rules', component: AssessmentRules, meta: { title: '考核规则', roles: ['HR'] } },
  { path: '/inbox', component: Inbox, meta: { title: '待我办理', roles: ['HR', 'DEPT', 'COLLEG', 'LEAD'] } },
  { path: '/statistics', component: Statistics, meta: { title: '师资统计', roles: ['HR', 'DEPT', 'COLLEG', 'LEAD'] } },
  { path: '/exchange', component: Exchange, meta: { title: '数据交换', roles: ['HR'] } },
  { path: '/notices', component: Notices, meta: { title: '业务提醒' } },
  { path: '/cloud', component: CloudRecords, meta: { title: '云端资料' } },
  { path: '/:catchAll(.*)', redirect: '/' },
]
const router = createRouter({ history: createWebHashHistory(), routes, scrollBehavior: () => ({ top: 0 }) })
createApp(App).use(router).mount('#app')

