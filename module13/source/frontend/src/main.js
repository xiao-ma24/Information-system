import { createApp } from "vue";
import App from "./App.vue";
import router from "./router/index.js";
import "./styles.css";
import { clearSession, session } from './auth/session.js';
import { campusMode } from './api/deployment.js';

window.addEventListener('api:unauthenticated', () => {
  clearSession();
  if (campusMode) {
    window.location.replace('/');
    return;
  }
  const route = router.currentRoute.value;
  if (route.name && route.name !== 'login')
    router.replace({ name: 'login', query: { redirect: route.fullPath, reason: 'expired' } });
});
window.addEventListener('api:forbidden', () => {
  session.notice = '无权办理此操作或访问该记录，请核对当前身份。';
});

createApp(App).use(router).mount("#app");
