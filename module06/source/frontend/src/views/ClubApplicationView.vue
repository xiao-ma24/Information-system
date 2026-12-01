<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import {
  CircleCheck,
  DocumentAdd,
  InfoFilled,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import {
  CLUB_CATEGORIES,
  HOBBY_TAG_META,
} from '../constants'
import { useAuthStore } from '../stores/auth'
import { formatDate } from '../utils/format'

const auth = useAuthStore()
const formRef = ref()
const submitting = ref(false)
const loading = ref(true)
const myApplications = ref([])
const form = reactive({
  club_name: '',
  category: '学术科技',
  intro: '',
  founded_date: '',
})

function disablePastDates(date) {
  return dayjs(date).isBefore(dayjs().startOf('day'))
}

const rules = {
  club_name: [
    { required: true, message: '请输入拟成立社团名称', trigger: 'blur' },
    { min: 2, max: 100, message: '名称为 2–100 个字符', trigger: 'blur' },
  ],
  category: [{ required: true, message: '请选择社团类别', trigger: 'change' }],
  intro: [
    { required: true, message: '请填写社团简介与成立目的', trigger: 'blur' },
    { min: 20, max: 500, message: '简介需在 20–500 字之间', trigger: 'blur' },
  ],
  founded_date: [
    { required: true, message: '请选择拟批准日期', trigger: 'change' },
    {
      validator: (_rule, value, callback) => {
        if (value && disablePastDates(value)) {
          callback(new Error('拟批准日期不能早于今天'))
        } else {
          callback()
        }
      },
      trigger: 'change',
    },
  ],
}

const hasPending = computed(() =>
  myApplications.value.some((club) => club.status === 'pending'),
)
const hobbyLabels = computed(() =>
  (auth.user?.hobby_tags || []).map(
    (code) => HOBBY_TAG_META[code]?.label || code,
  ),
)

async function loadApplications() {
  loading.value = true
  try {
    myApplications.value = await api.clubs.myApplications()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function submitApplication() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await api.clubs.register(form)
    ElMessage.success('社团成立申请已提交，团委管理员将在审核中心处理')
    Object.assign(form, {
      club_name: '',
      category: '学术科技',
      intro: '',
      founded_date: '',
    })
    formRef.value?.resetFields()
    await loadApplications()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  try {
    await auth.refresh()
  } catch {
    // Keep cached identity details if the refresh fails temporarily.
  } finally {
    await loadApplications()
  }
})
</script>

<template>
  <div>
    <PageHeader
      eyebrow="CLUB REGISTRATION"
      :title="auth.hasClubResponsibility ? '申请成立新社团' : '申请成立社团'"
      :description="
        auth.hasClubResponsibility
          ? '你当前已经负责社团，也可以继续申请成立新的社团。每个申请均独立审核，通过后可同时管理多个社团。'
          : '完整填写社团档案并提交。申请通过后，你会成为该社团负责人，可继续维护资料与发起活动。'
      "
    />

    <div class="application-layout">
      <section class="surface-card application-form-card">
        <div class="section-title">
          <span class="section-icon"><el-icon><DocumentAdd /></el-icon></span>
          <div>
            <h3>填写社团基本信息</h3>
            <p>以下字段与社团信息表保持一致，内容会进入团委审核。</p>
          </div>
        </div>

        <div class="applicant-info-block">
          <span class="applicant-avatar">{{ auth.user?.student_name?.slice(0, 1) }}</span>
          <div class="applicant-info-copy">
            <span>APPLICANT</span>
            <h3>{{ auth.user?.student_name }}</h3>
            <small>
              {{ auth.user?.student_id }} · {{ auth.user?.college_name }}
              · {{ auth.user?.phone }}
            </small>
          </div>
          <div class="applicant-hobby-tags">
            <span v-for="label in hobbyLabels" :key="label">{{ label }}</span>
            <span v-if="!hobbyLabels.length">未设置兴趣标签</span>
          </div>
        </div>

        <el-alert
          v-if="hasPending"
          title="你已有一项社团成立申请正在审核"
          description="审核完成前可以查看进度，暂不能重复提交。"
          type="warning"
          :closable="false"
          show-icon
        />

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          class="application-form"
        >
          <el-form-item label="社团名称" prop="club_name">
            <el-input
              v-model="form.club_name"
              maxlength="100"
              show-word-limit
              placeholder="例如：数智未来研习社"
              :disabled="hasPending"
            />
          </el-form-item>
          <el-form-item label="社团类别" prop="category">
            <el-radio-group v-model="form.category" :disabled="hasPending">
              <el-radio-button
                v-for="category in CLUB_CATEGORIES"
                :key="category"
                :value="category"
              >
                {{ category }}
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="拟批准成立日期" prop="founded_date">
            <el-date-picker
              v-model="form.founded_date"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择日期"
              style="width: 100%"
              :disabled="hasPending"
              :disabled-date="disablePastDates"
            />
          </el-form-item>
          <el-form-item label="社团简介与成立目的" prop="intro">
            <el-input
              v-model="form.intro"
              type="textarea"
              :rows="6"
              maxlength="500"
              show-word-limit
              placeholder="介绍社团宗旨、发展方向、计划开展的活动以及成员招募对象。"
              :disabled="hasPending"
            />
          </el-form-item>
        </el-form>

        <div class="form-submit-row">
          <span>
            <el-icon><InfoFilled /></el-icon>
            提交即代表信息真实有效
          </span>
          <el-button
            type="primary"
            size="large"
            :loading="submitting"
            :disabled="hasPending"
            @click="submitApplication"
          >
            提交成立申请
          </el-button>
        </div>
      </section>

      <aside class="application-aside">
        <section class="surface-card process-card">
          <p class="detail-section-label">审核流程</p>
          <div class="process-steps">
            <div class="process-step done">
              <span><el-icon><CircleCheck /></el-icon></span>
              <div>
                <strong>完善社团档案</strong>
                <small>填写名称、类别、简介与发展方向</small>
              </div>
            </div>
            <div class="process-step active">
              <span>2</span>
              <div>
                <strong>团委审核</strong>
                <small>管理员核对申请信息与成立条件</small>
              </div>
            </div>
            <div class="process-step">
              <span>3</span>
              <div>
                <strong>成为负责人</strong>
                <small>审核通过后开放社团资料管理</small>
              </div>
            </div>
          </div>
        </section>

        <section v-loading="loading" class="surface-card application-history">
          <div class="section-title compact">
            <div>
              <h3>我的申请</h3>
              <p>追踪已提交的社团成立记录。</p>
            </div>
          </div>
          <div v-if="myApplications.length" class="application-records">
            <div
              v-for="club in myApplications"
              :key="club.audit_id"
              class="application-record"
            >
              <span class="record-marker">{{ club.club_name.slice(0, 1) }}</span>
              <div>
                <strong>{{ club.club_name }}</strong>
                <small>
                  {{ club.category }} · 提交于 {{ formatDate(club.submit_time) }}
                </small>
                <small
                  v-if="club.review_opinion"
                  class="application-review-text"
                >
                  {{ club.review_opinion }}
                </small>
              </div>
              <StatusTag :value="club.status" kind="club" />
            </div>
          </div>
          <EmptyState
            v-else-if="!loading"
            title="还没有提交记录"
            description="完成左侧表单后，申请进度会显示在这里。"
          />
        </section>
      </aside>
    </div>
  </div>
</template>
