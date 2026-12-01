<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import {
  Calendar,
  Location,
  Refresh,
  Search,
  Tickets,
  User,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import {
  ACTIVITY_TYPE_LABEL,
  ROLE,
} from '../constants'
import { useAuthStore } from '../stores/auth'
import { formatTimeRange } from '../utils/format'

const props = defineProps({
  activityType: {
    type: String,
    required: true,
    validator: (value) => ['sports', 'volunteer'].includes(value),
  },
})

const router = useRouter()
const auth = useAuthStore()
const loading = ref(true)
const submitting = ref(false)
const activities = ref([])
const myClubs = ref([])
const formRef = ref()
const filters = reactive({
  keyword: '',
  status: '',
})
const form = reactive({
  activity_type: props.activityType,
  club_id: null,
  title: '',
  content: '',
  start_time: '',
  end_time: '',
  location: '',
  capacity: 30,
  volunteer_num: 20,
  volunteer_hours: 4,
})

function disablePastDates(date) {
  return dayjs(date).isBefore(dayjs().startOf('day'))
}

const typeLabel = computed(() => ACTIVITY_TYPE_LABEL[props.activityType])
const isApplicant = computed(() => auth.roleCode !== ROLE.ADMIN)
const canApply = computed(
  () =>
    auth.roleCode === ROLE.STUDENT
    && (props.activityType === 'volunteer' || auth.hasClubResponsibility),
)
const pageTitle = computed(() =>
  isApplicant.value ? `${typeLabel.value}申请` : `${typeLabel.value}查看`,
)
const pageDescription = computed(() => {
  if (!isApplicant.value) {
    return `只读查看全校${typeLabel.value}申请与发布状态，不在此页面执行报名或修改。`
  }
  return `直接填写并提交${typeLabel.value}申请，本页只展示你本人提交的记录。报名和完整活动详情请前往活动广场。`
})
const approvedCount = computed(
  () => activities.value.filter((activity) => activity.status === 1).length,
)
const filteredActivities = computed(() => {
  const keyword = filters.keyword.trim().toLowerCase()
  return activities.value.filter((activity) => {
    if (filters.status && activity.status !== Number(filters.status)) return false
    if (
      keyword
      && !`${activity.title}${activity.location}${activity.organizer_name}`
        .toLowerCase()
        .includes(keyword)
    ) {
      return false
    }
    return true
  })
})

const rules = {
  title: [
    { required: true, message: '请输入活动名称', trigger: 'blur' },
    { min: 2, max: 150, message: '活动名称为 2–150 个字符', trigger: 'blur' },
  ],
  content: [
    { required: true, message: '请填写活动内容与流程', trigger: 'blur' },
    { min: 10, message: '活动内容至少 10 个字符', trigger: 'blur' },
  ],
  start_time: [
    { required: true, message: '请选择开始时间', trigger: 'change' },
    {
      validator: (_rule, value, callback) => {
        if (value && disablePastDates(value)) {
          callback(new Error('开始日期不能早于今天'))
        } else {
          callback()
        }
      },
      trigger: 'change',
    },
  ],
  end_time: [
    { required: true, message: '请选择结束时间', trigger: 'change' },
    {
      validator: (_rule, value, callback) => {
        if (value && disablePastDates(value)) {
          callback(new Error('结束日期不能早于今天'))
        } else {
          callback()
        }
      },
      trigger: 'change',
    },
  ],
  location: [{ required: true, message: '请填写活动地点', trigger: 'blur' }],
  club_id: [
    {
      validator: (_rule, value, callback) => {
        if (props.activityType === 'sports' && !value) {
          callback(new Error('请选择主办社团'))
        } else {
          callback()
        }
      },
      trigger: 'change',
    },
  ],
}

function resetForm() {
  Object.assign(form, {
    activity_type: props.activityType,
    club_id: myClubs.value[0]?.club_id || null,
    title: '',
    content: '',
    start_time: '',
    end_time: '',
    location: '',
    capacity: 30,
    volunteer_num: 20,
    volunteer_hours: 4,
  })
  formRef.value?.clearValidate()
}

async function loadActivities() {
  loading.value = true
  try {
    const params = { activity_type: props.activityType }
    if (isApplicant.value) params.mine = 1
    const [rows, clubs] = await Promise.all([
      api.activities.list(params),
      auth.hasClubResponsibility ? api.clubs.list() : Promise.resolve([]),
    ])
    activities.value = rows
    myClubs.value = clubs.filter(
      (club) =>
        club.leader_id === auth.user.student_id && club.status === 'active',
    )
    if (isApplicant.value) resetForm()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function submitApplication() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  if (
    disablePastDates(form.start_time)
    || disablePastDates(form.end_time)
  ) {
    ElMessage.warning('活动日期不能早于今天')
    return
  }
  if (new Date(form.end_time) <= new Date(form.start_time)) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return
  }
  submitting.value = true
  try {
    form.activity_type = props.activityType
    await api.activities.create(form)
    ElMessage.success('活动申请已提交团委审核')
    await loadActivities()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

watch(
  () => props.activityType,
  () => loadActivities(),
)

onMounted(loadActivities)
</script>

<template>
  <div>
    <PageHeader
      :eyebrow="isApplicant ? 'ACTIVITY APPLICATION' : 'ACTIVITY READ ONLY'"
      :title="pageTitle"
      :description="pageDescription"
    >
      <template #actions>
        <el-button
          v-if="auth.roleCode !== ROLE.ADMIN"
          plain
          :icon="Tickets"
          @click="router.push('/activities/plaza')"
        >
          前往活动广场
        </el-button>
      </template>
    </PageHeader>

    <section class="activity-type-hero" :class="activityType">
      <div class="activity-hero-orbit one" />
      <div class="activity-hero-orbit two" />
      <div>
        <span>{{ isApplicant ? 'SUBMIT APPLICATION' : 'READ ONLY VIEW' }}</span>
        <h2>
          {{
            isApplicant
              ? `提交${typeLabel}申请，审核通过后可进入负责人流程。`
              : `查看全校${typeLabel}申请及审核结果。`
          }}
        </h2>
        <p v-if="isApplicant">
          本页共 {{ activities.length }} 条本人申请，{{ approvedCount }} 条已通过审核。
        </p>
        <p v-else>
          当前共 {{ activities.length }} 场{{ typeLabel }}，{{ approvedCount }} 场已通过审核。
        </p>
      </div>
      <div class="activity-hero-number">
        <strong>{{ approvedCount }}</strong>
        <span>场已通过审核</span>
      </div>
    </section>

    <section
      v-if="isApplicant && canApply"
      class="surface-card activity-application-panel"
    >
      <div class="card-heading">
        <div>
          <span>NEW APPLICATION</span>
          <h3>填写{{ typeLabel }}申请</h3>
        </div>
        <el-tag effect="plain" type="info">{{ typeLabel }}</el-tag>
      </div>

      <el-alert
        v-if="activityType === 'sports' && !myClubs.length"
        title="当前身份没有可用的主办社团"
        description="文体活动必须由负责人选择自己管理且正常运营的社团。"
        type="warning"
        :closable="false"
        show-icon
      />

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
      >
        <div v-if="activityType === 'sports'" class="form-row">
          <el-form-item label="主办社团" prop="club_id">
            <el-select v-model="form.club_id" style="width: 100%" placeholder="请选择社团">
              <el-option
                v-for="club in myClubs"
                :key="club.club_id"
                :label="club.club_name"
                :value="club.club_id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="申请类型">
            <el-input model-value="文体活动" disabled />
          </el-form-item>
        </div>

        <el-form-item label="活动名称" prop="title">
          <el-input
            v-model="form.title"
            maxlength="150"
            show-word-limit
            placeholder="清晰描述活动主题"
          />
        </el-form-item>
        <el-form-item label="活动内容与流程" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            placeholder="说明活动内容、参与流程、注意事项与安全安排"
          />
        </el-form-item>
        <div class="form-row">
          <el-form-item label="开始时间" prop="start_time">
            <el-date-picker
              v-model="form.start_time"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              style="width: 100%"
              placeholder="选择开始时间"
              :disabled-date="disablePastDates"
            />
          </el-form-item>
          <el-form-item label="结束时间" prop="end_time">
            <el-date-picker
              v-model="form.end_time"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              style="width: 100%"
              placeholder="选择结束时间"
              :disabled-date="disablePastDates"
            />
          </el-form-item>
        </div>
        <el-form-item label="活动地点" prop="location">
          <el-input
            v-model="form.location"
            maxlength="100"
            placeholder="填写楼宇、教室或集合点"
          />
        </el-form-item>
        <el-form-item v-if="activityType === 'sports'" label="人数上限">
          <el-input-number v-model="form.capacity" :min="1" :max="500" style="width: 100%" />
        </el-form-item>
        <div v-else class="form-row">
          <el-form-item label="志愿者名额">
            <el-input-number
              v-model="form.volunteer_num"
              :min="1"
              :max="500"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="人均志愿工时">
            <el-input-number
              v-model="form.volunteer_hours"
              :min="0.5"
              :max="24"
              :step="0.5"
              :precision="1"
              style="width: 100%"
            />
          </el-form-item>
        </div>
      </el-form>
      <div class="application-submit-bar">
        <span>申请提交后由团委管理员审核，通过后自动发布。</span>
        <div>
          <el-button :icon="Refresh" @click="resetForm">重置</el-button>
          <el-button
            type="primary"
            :loading="submitting"
            :disabled="activityType === 'sports' && !myClubs.length"
            @click="submitApplication"
          >
            提交审核
          </el-button>
        </div>
      </div>
    </section>

    <section v-if="!isApplicant" class="filter-bar activity-filter-bar">
      <el-input
        v-model="filters.keyword"
        class="filter-search"
        :prefix-icon="Search"
        placeholder="搜索活动、地点或负责人"
        clearable
      />
      <el-select v-model="filters.status" clearable placeholder="全部状态">
        <el-option label="已发布" value="1" />
        <el-option label="待审核" value="0" />
        <el-option label="已驳回" value="2" />
      </el-select>
    </section>

    <section v-loading="loading" class="activity-market-grid">
      <article
        v-for="activity in filteredActivities"
        :key="`${activity.activity_type}-${activity.activity_id}`"
        class="activity-market-card"
      >
        <div class="activity-card-pattern" :class="activity.activity_type">
          <span class="activity-card-monogram">{{ activity.title.slice(0, 1) }}</span>
          <StatusTag :value="activity.status" kind="activity" />
        </div>
        <div class="activity-card-content">
          <div class="activity-card-title">
            <div>
              <span>{{ activity.activity_type_label }} · {{ activity.club_name }}</span>
              <h3>{{ activity.title }}</h3>
            </div>
            <span v-if="activity.is_manager" class="manager-badge">我提交的</span>
          </div>
          <p>{{ activity.content }}</p>
          <div class="activity-info-list">
            <span><el-icon><Calendar /></el-icon>{{ formatTimeRange(activity.start_time, activity.end_time) }}</span>
            <span><el-icon><Location /></el-icon>{{ activity.location }}</span>
            <span><el-icon><User /></el-icon>{{ activity.organizer_name }} · {{ activity.organizer_college }}</span>
          </div>
          <div class="activity-card-data">
            <div>
              <small>报名进度</small>
              <strong>{{ activity.registered_count }}/{{ activity.capacity }}</strong>
              <i><b :style="{ width: `${Math.min(100, (activity.registered_count / activity.capacity) * 100)}%` }" /></i>
            </div>
            <div>
              <small>{{ activity.activity_type === 'volunteer' ? '人均工时' : '剩余名额' }}</small>
              <strong>
                {{
                  activity.activity_type === 'volunteer'
                    ? `${activity.volunteer_hours} h`
                    : `${activity.remaining_count} 位`
                }}
              </strong>
            </div>
          </div>
        </div>
        <div class="activity-card-actions">
          <span class="application-only-note">
            {{ isApplicant ? '仅展示本人申请记录' : '管理员只读查看' }}
          </span>
        </div>
      </article>
    </section>

    <EmptyState
      v-if="!loading && !filteredActivities.length"
      :title="isApplicant ? '还没有提交该类型活动申请' : '没有匹配的活动'"
      :description="
        isApplicant
          ? '填写上方表单后，申请记录会显示在这里。'
          : '试试清空搜索或状态筛选。'
      "
    />
  </div>
</template>
