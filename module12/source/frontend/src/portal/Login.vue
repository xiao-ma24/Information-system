<script setup>
import { computed, reactive, ref } from 'vue'
import { Eye, EyeOff } from 'lucide-vue-next'
import { api } from '../clinic'
import PortalModal from './PortalModal.vue'
import seal from './assets/seal.webp'
import campus from './assets/campus-outline.webp'

const emit = defineEmits(['login'])
const form = reactive({ account: '', password: '' })
const alternate = reactive({ account: '', password: '', name: '', code: '' })
const visible = ref(false)
const mode = ref('')
const working = ref(false)
const error = ref('')
const alternateError = ref('')
const demoCode = ref('')
const modeTitle = computed(() => mode.value === 'signup' ? '注册' : '找回密码')

function open(next) {
  mode.value = next
  Object.assign(alternate, { account: '', password: '', name: '', code: '' })
  alternateError.value = ''
  demoCode.value = ''
}

async function request(action, fields, target, handler) {
  if (working.value) return
  working.value = true
  target.value = ''
  try {
    handler(await api('/portal/' + action, fields))
  } catch (failure) {
    target.value = failure.message || '暂时无法连接数据服务'
  } finally {
    working.value = false
  }
}

const signIn = () => request('login', form, error, (session) => emit('login', session))
const sendCode = () => request('recovery', { account: alternate.account }, alternateError, ({ code }) => { demoCode.value = code })
function submitAlternate() {
  if (mode.value === 'signup') return request('signup', { name: alternate.name, account: alternate.account, password: alternate.password }, alternateError, (session) => emit('login', session))
  return request('reset', alternate, alternateError, () => {
    Object.assign(form, { account: alternate.account, password: '' })
    open('')
    error.value = '密码已重置，请登录'
  })
}
</script>

<template>
  <div class="portal-login">
    <section class="login-identity" aria-label="北京科技大学校医院">
      <img :src="seal" class="login-seal" alt="北京科技大学校徽">
      <h1>北京科技大学校医院</h1>
      <p>信息管理系统</p>
      <img :src="campus" class="login-outline" alt="">
    </section>
    <main class="login-main">
      <form class="login-card" @submit.prevent="signIn">
        <h2>用户登录</h2>
        <label>账号
          <input v-model.trim="form.account" autocomplete="username" maxlength="64" placeholder="请输入学号、工号或身份证号" required>
        </label>
        <label for="login-password">密码</label>
        <div class="login-password">
          <input id="login-password" v-model="form.password" :type="visible ? 'text' : 'password'" maxlength="72"
            autocomplete="current-password" placeholder="请输入密码" required>
          <button type="button" :aria-label="visible ? '隐藏密码' : '显示密码'" :aria-pressed="visible" @click="visible = !visible">
            <EyeOff v-if="visible" :size="22" /><Eye v-else :size="22" />
          </button>
        </div>
        <p v-if="error" class="portal-form-error" role="status">{{ error }}</p>
        <div class="login-bottom">
          <button class="portal-btn primary login-submit" :disabled="working">登录</button>
          <div class="login-links">
            <button type="button" class="portal-text-btn" @click="open('recover')">忘记密码？</button>
            <button type="button" class="portal-text-btn" @click="open('signup')">注册</button>
          </div>
        </div>
      </form>
    </main>
    <PortalModal v-if="mode" :title="modeTitle" @close="open('')">
      <form class="portal-form" @submit.prevent="submitAlternate">
        <label v-if="mode === 'signup'">姓名<input v-model.trim="alternate.name" required maxlength="40"></label>
        <label>身份证号码<input v-model.trim="alternate.account" required maxlength="18" pattern="[0-9]{17}[0-9Xx]" autocomplete="off" placeholder="请输入 18 位身份证号码" @input="demoCode = ''"></label>
        <div v-if="mode === 'recover'" class="portal-form-pair">
          <label>验证码<input v-model.trim="alternate.code" required maxlength="6" inputmode="numeric"></label>
          <button class="portal-btn" type="button" :disabled="working || !alternate.account" @click="sendCode">获取演示验证码</button>
        </div>
        <p v-if="demoCode" class="portal-note">演示验证码　<strong>{{ demoCode }}</strong>（5 分钟内有效）</p>
        <label>{{ mode === 'signup' ? '密码' : '新密码' }}<input v-model="alternate.password" required minlength="6" maxlength="72" type="password" autocomplete="new-password"></label>
        <p v-if="alternateError" class="portal-form-error" role="alert">{{ alternateError }}</p>
        <div class="portal-dialog-actions">
          <button class="portal-btn" type="button" @click="open('')">取消</button>
          <button class="portal-btn primary" :disabled="working">{{ mode === 'signup' ? '注册并登录' : '重置密码' }}</button>
        </div>
      </form>
    </PortalModal>
  </div>
</template>
