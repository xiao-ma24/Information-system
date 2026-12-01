<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Lock } from '@element-plus/icons-vue'
import AppLogo from '../components/AppLogo.vue'
import { DEMO_ACCOUNTS, ROLE_META } from '../constants'
import { useAuthStore } from '../stores/auth'
import { initials } from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const selectedId = ref(DEMO_ACCOUNTS[0].student_id)

const accounts = DEMO_ACCOUNTS.map((account) => ({
  ...account,
  role: ROLE_META[account.role_code],
}))

async function selectIdentity(account) {
  selectedId.value = account.student_id
  try {
    const nextUser = await auth.selectIdentity({
      student_id: account.student_id,
    })
    const redirect =
      typeof route.query.redirect === 'string' ? route.query.redirect : '/dashboard'
    await router.replace(redirect)
    ElMessage.success(
      nextUser.role_code === 1 && !nextUser.hobby_profile_complete
        ? '请先选择你的爱好标签'
        : `欢迎回来，${account.student_name}`,
    )
  } catch (error) {
    ElMessage.error(error.message)
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-story">
      <div class="story-grid" />
      <div class="story-orb story-orb-one" />
      <div class="story-orb story-orb-two" />

      <div class="story-top">
        <AppLogo light />
        <span class="story-edition">校园社团管理</span>
      </div>

      <div class="story-content">
        <p class="story-kicker">CLUBS, CONNECTED.</p>
        <h1>让每一份热爱，<br />在校园里被看见。</h1>
        <p class="story-description">
          从社团注册、成员申请，到活动审核、签到与志愿工时核定，
          一个清晰、可信、可追踪的协作空间。
        </p>

        <div class="story-metrics">
          <div>
            <strong>24</strong>
            <span>在册社团</span>
          </div>
          <div>
            <strong>1,286</strong>
            <span>活跃成员</span>
          </div>
          <div>
            <strong>104</strong>
            <span>本学期活动</span>
          </div>
        </div>
      </div>

      <div class="story-feature">
        <div class="feature-avatars">
          <span>知</span>
          <span>舟</span>
          <span>清</span>
          <i>+</i>
        </div>
        <div>
          <strong>今天，有 12 个社团正在筹备活动</strong>
          <span>报名、签到与总结全程留痕</span>
        </div>
      </div>

      <span class="story-caption">CAMPUS CLUB MANAGEMENT · 2026</span>
    </section>

    <section class="login-panel">
      <div class="login-box">
        <div class="login-heading">
          <span class="mobile-brand"><AppLogo /></span>
          <p>IDENTITY ACCESS</p>
          <h2>选择你的演示身份</h2>
          <span>无需注册，点击身份即可进入对应工作空间。</span>
        </div>

        <div class="login-accounts">
          <button
            v-for="account in accounts"
            :key="account.student_id"
            class="login-account"
            :class="{ selected: selectedId === account.student_id }"
            :disabled="auth.loading"
            @click="selectIdentity(account)"
          >
            <span class="account-avatar" :class="`tone-${account.role.tone}`">
              {{ initials(account.student_name) }}
            </span>
            <span class="login-account-copy">
              <span class="account-name-line">
                <strong>{{ account.student_name }}</strong>
                <em>{{ account.role.label }}</em>
              </span>
              <small>{{ account.college_name }} · {{ account.student_id }}</small>
              <p>{{ account.description }}</p>
            </span>
            <span class="account-enter">
              <el-icon><ArrowRight /></el-icon>
            </span>
          </button>
        </div>

        <div class="login-note">
          <el-icon><Lock /></el-icon>
          <span>选择身份即可进入系统；学生首次进入需选择爱好标签。</span>
        </div>

        <div class="login-legal">
          <span>社团管理</span>
          <span>Vue 3 · Spring Boot · MySQL</span>
        </div>
      </div>
    </section>
  </main>
</template>
