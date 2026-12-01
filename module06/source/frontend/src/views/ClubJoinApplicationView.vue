<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, ArrowRight, InfoFilled } from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import { api } from '../api'
import {
  CATEGORY_META,
  HOBBY_TAG_META,
} from '../constants'
import { useAuthStore } from '../stores/auth'
import { formatDate, initials } from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(true)
const submitting = ref(false)
const club = ref(null)
const applicant = computed(() => auth.user || {})
const hobbyLabels = computed(() =>
  (applicant.value.hobby_tags || []).map(
    (code) => HOBBY_TAG_META[code]?.label || code,
  ),
)
const alreadyApplied = computed(
  () => [0, 1].includes(Number(club.value?.membership_status)),
)
const formRef = ref()
const form = reactive({
  application_reason: '',
  applicant_hobbies: '',
  relevant_experience: '',
})

const rules = {
  application_reason: [
    { required: true, message: '请填写加入社团的理由', trigger: 'blur' },
    { min: 10, max: 500, message: '申请理由需在 10–500 字之间', trigger: 'blur' },
  ],
  applicant_hobbies: [
    { required: true, message: '请填写你的兴趣爱好', trigger: 'blur' },
    { max: 500, message: '兴趣爱好不能超过 500 字', trigger: 'blur' },
  ],
  relevant_experience: [
    { max: 500, message: '相关经历不能超过 500 字', trigger: 'blur' },
  ],
}

async function loadClub() {
  loading.value = true
  try {
    await auth.refresh()
    club.value = await api.clubs.get(route.params.clubId)
    form.applicant_hobbies = hobbyLabels.value.join('、')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function submitApplication() {
  if (alreadyApplied.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await api.clubs.join(club.value.club_id, form)
    ElMessage.success('入社申请已提交，等待社团负责人审核')
    await router.replace('/clubs')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

onMounted(loadClub)
</script>

<template>
  <div v-loading="loading" class="join-application-page">
    <PageHeader
      eyebrow="MEMBERSHIP APPLICATION"
      title="申请加入社团"
      description="补充申请理由、兴趣爱好和相关经历。固定身份信息直接来自学生信息表。"
    >
      <template #actions>
        <el-button :icon="ArrowLeft" plain @click="router.push('/clubs')">
          返回社团广场
        </el-button>
      </template>
    </PageHeader>

    <div v-if="club" class="join-application-layout">
      <aside class="join-club-card">
        <div
          class="join-club-emblem"
          :style="{
            color: CATEGORY_META[club.category]?.color,
            background: CATEGORY_META[club.category]?.soft,
          }"
        >
          {{ CATEGORY_META[club.category]?.icon || '社' }}
        </div>
        <span class="join-club-category">{{ club.category }}</span>
        <h2>{{ club.club_name }}</h2>
        <StatusTag :value="club.status" kind="club" />
        <p>{{ club.intro }}</p>
        <div class="join-club-meta">
          <span>负责人 {{ club.leader_name }}</span>
          <span>{{ club.member_count }} 名在册成员</span>
          <span>成立于 {{ formatDate(club.founded_date) }}</span>
        </div>
      </aside>

      <section class="surface-card join-application-form">
        <div class="applicant-info-block">
          <span class="applicant-avatar">{{ initials(applicant.student_name) }}</span>
          <div class="applicant-info-copy">
            <span>APPLICANT</span>
            <h3>{{ applicant.student_name }}</h3>
            <small>{{ applicant.student_id }} · {{ applicant.college_name }} · {{ applicant.phone }}</small>
          </div>
          <div class="applicant-hobby-tags">
            <span v-for="label in hobbyLabels" :key="label">{{ label }}</span>
          </div>
        </div>

        <el-alert
          v-if="alreadyApplied"
          :title="Number(club.membership_status) === 1 ? '你已经是该社团成员' : '你的入社申请正在审核中'"
          type="info"
          :closable="false"
          show-icon
        />

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          class="join-application-fields"
        >
          <el-form-item label="申请理由" prop="application_reason">
            <el-input
              v-model="form.application_reason"
              type="textarea"
              :rows="4"
              maxlength="500"
              show-word-limit
              :disabled="alreadyApplied"
              placeholder="为什么想加入这个社团？希望参与哪些活动或承担哪些工作？"
            />
          </el-form-item>
          <el-form-item label="兴趣爱好" prop="applicant_hobbies">
            <el-input
              v-model="form.applicant_hobbies"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              :disabled="alreadyApplied"
              placeholder="填写运动、公益、摄影、阅读等兴趣爱好"
            />
          </el-form-item>
          <el-form-item label="相关经历与能力" prop="relevant_experience">
            <el-input
              v-model="form.relevant_experience"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              :disabled="alreadyApplied"
              placeholder="可填写相关社团、志愿服务、竞赛、技能或组织经历"
            />
          </el-form-item>
        </el-form>

        <div class="join-application-actions">
          <span>
            <el-icon><InfoFilled /></el-icon>
            提交后会进入社团负责人审核
          </span>
          <el-button
            type="primary"
            :loading="submitting"
            :disabled="alreadyApplied"
            @click="submitApplication"
          >
            提交入社申请
            <el-icon class="el-icon--right"><ArrowRight /></el-icon>
          </el-button>
        </div>
      </section>
    </div>
  </div>
</template>
