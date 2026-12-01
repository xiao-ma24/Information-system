<script setup>
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { clearSession, login, restoreSession } from '../auth/session.js';
import { safeReturnPath } from '../auth/access.js';
import ActionButton from '../components/ActionButton.vue';
import schoolLogo from '../assets/school-logo.png';
import campus from '../assets/campus.png';

const route = useRoute();
const router = useRouter();
const username = ref('');
const password = ref('');
const busy = ref(false);
const message = ref('');
const fields = ref({});
const checking = ref(false);
const connectionNotice = ref('');
async function reconnect() {
  if (checking.value || busy.value) return;
  checking.value = true;
  connectionNotice.value = '';
  try {
    clearSession();
    const user = await restoreSession();
    if (user) await router.replace(safeReturnPath(route.query.redirect));
    else {
      const { reason, ...query } = route.query;
      await router.replace({ name: 'login', query });
      connectionNotice.value = '服务连接正常，请登录。';
    }
  } catch {
    connectionNotice.value = '暂时无法连接服务，请稍后重新连接。';
  } finally { checking.value = false; }
}
onMounted(() => { if (route.query.reason === 'service') reconnect(); });
async function submit() {
  if (busy.value || checking.value) return;
  message.value = '';
  fields.value = {};
  busy.value = true;
  try {
    await login(username.value.trim(), password.value);
    password.value = '';
    await router.replace(safeReturnPath(route.query.redirect));
  } catch (error) {
    fields.value = error.errors ?? {};
    message.value = error.code === 'INVALID_CREDENTIALS' ? '账号或密码不正确，请重新输入。'
      : error.code === 'CSRF_INVALID' ? '请求校验已失效，请再次登录。' : error.message;
    password.value = '';
  } finally { busy.value = false; }
}
</script>

<template>
  <div class="login-page">
    <header class="login-header">
      <img :src="schoolLogo" alt="北京科技大学" width="270" height="50" />
      <span>研究生管理系统</span>
    </header>
    <main class="login-main">
      <section class="login-intro" aria-labelledby="login-intro-heading">
        <p class="login-motto">求实鼎新，笃行致远</p>
        <h1 id="login-intro-heading">研究生教育综合服务</h1>
        <p class="login-subtitle" lang="en">Integrated Graduate Education Services</p>
        <img :src="campus" alt="" width="1000" height="414" />
      </section>
      <section class="login-form-panel" aria-labelledby="login-heading">
        <h2 id="login-heading">登录系统</h2>
        <p v-if="route.query.reason === 'expired'" class="auth-note" role="status">登录状态已失效，请重新登录。</p>
        <div v-else-if="route.query.reason === 'service'" class="auth-note">
          <p role="status">{{ checking ? '正在重新连接服务…' : connectionNotice || '暂时无法确认登录状态，请重新连接。' }}</p>
          <ActionButton type="button" :disabled="checking || busy" @click="reconnect">{{ checking ? '正在连接…' : '重新连接' }}</ActionButton>
        </div>
        <p v-else-if="connectionNotice" class="auth-note" role="status">{{ connectionNotice }}</p>
        <form @submit.prevent="submit">
          <div class="form-field">
            <label for="username">账号</label>
            <input id="username" v-model="username" name="username" autocomplete="username" required maxlength="80"
              :readonly="busy" :aria-invalid="Boolean(fields.username)" :aria-describedby="fields.username ? 'username-error' : undefined" />
            <p v-if="fields.username" id="username-error" class="field-error">{{ fields.username }}</p>
          </div>
          <div class="form-field">
            <label for="password">密码</label>
            <input id="password" v-model="password" name="password" type="password" autocomplete="current-password" required maxlength="72"
              :readonly="busy" :aria-invalid="Boolean(fields.password)" :aria-describedby="fields.password ? 'password-error' : undefined" />
            <p v-if="fields.password" id="password-error" class="field-error">{{ fields.password }}</p>
          </div>
          <p v-if="message" class="auth-error" role="alert">{{ message }}</p>
          <ActionButton type="submit" variant="primary" :loading="busy" :disabled="checking">{{ busy ? '正在登录…' : '登录' }}</ActionButton>
        </form>
      </section>
    </main>
    <footer class="login-footer">北京科技大学 · 研究生管理系统</footer>
  </div>
</template>
