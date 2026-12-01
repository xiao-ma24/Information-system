<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Star } from '@element-plus/icons-vue'
import AppLogo from '../components/AppLogo.vue'
import HobbyTagPicker from '../components/HobbyTagPicker.vue'
import { MAX_HOBBY_TAGS } from '../constants'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const selected = ref(
  Array.isArray(auth.user?.hobby_tags) ? [...auth.user.hobby_tags] : [],
)
const saving = ref(false)

const canContinue = computed(
  () => selected.value.length > 0 && selected.value.length <= MAX_HOBBY_TAGS,
)

async function saveAndContinue() {
  if (!canContinue.value || saving.value) return
  saving.value = true
  try {
    await auth.updateHobbies(selected.value)
    const redirect =
      typeof route.query.redirect === 'string'
      && !route.query.redirect.startsWith('/hobbies/onboarding')
        ? route.query.redirect
        : '/dashboard'
    await router.replace(redirect)
    ElMessage.success('兴趣标签已保存，推荐内容已为你更新')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <main class="hobby-onboarding-page">
    <section class="hobby-onboarding-story">
      <div class="hobby-story-grid" />
      <div class="hobby-story-top">
        <AppLogo light />
        <span>兴趣偏好设置</span>
      </div>
      <div class="hobby-story-copy">
        <p>FIND YOUR PEOPLE</p>
        <h1>先告诉我们，<br />你最近对什么感兴趣。</h1>
        <span>
          兴趣标签用于优化社团和活动的展示顺序。选择后仍可随时在个人中心修改。
        </span>
      </div>
      <div class="hobby-story-signature">
        <el-icon><Star /></el-icon>
        <span>{{ auth.user?.student_name }} · {{ auth.user?.college_name }}</span>
      </div>
    </section>

    <section class="hobby-onboarding-panel">
      <div class="hobby-onboarding-card">
        <div class="hobby-onboarding-heading">
          <div>
            <span>STEP 1 / 1</span>
            <h2>选择你的爱好标签</h2>
            <p>至少选择 1 个，最多选择 {{ MAX_HOBBY_TAGS }} 个。</p>
          </div>
          <strong>{{ selected.length }}/{{ MAX_HOBBY_TAGS }}</strong>
        </div>

        <HobbyTagPicker v-model="selected" />

        <div class="hobby-onboarding-actions">
          <span>后续可在“个人中心 → 兴趣标签”中修改。</span>
          <el-button
            type="primary"
            size="large"
            :loading="saving"
            :disabled="!canContinue"
            @click="saveAndContinue"
          >
            保存并进入
            <el-icon class="el-icon--right"><ArrowRight /></el-icon>
          </el-button>
        </div>
      </div>
    </section>
  </main>
</template>
