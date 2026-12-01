<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Calendar,
  CircleCheck,
  EditPen,
  InfoFilled,
  TrendCharts,
  UserFilled,
} from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api'
import {
  CATEGORY_META,
  CLUB_CATEGORIES,
} from '../constants'
import { useAuthStore } from '../stores/auth'
import {
  formatDate,
  formatTimeRange,
  initials,
  percentage,
} from '../utils/format'

const auth = useAuthStore()
const loading = ref(true)
const saving = ref(false)
const clubLoading = ref(false)
const activeTab = ref('profile')
const myClubs = ref([])
const selectedClubId = ref(null)
const club = ref(null)
const members = ref([])
const pendingMembers = ref([])
const assessmentRecords = ref([])
const completedActivities = ref([])
const reviewLoading = ref(null)
const cancelOpen = ref(false)
const cancelReason = ref('')
const cancelSubmitting = ref(false)
const formRef = ref()
const form = reactive({
  club_name: '',
  category: '',
  intro: '',
  founded_date: '',
})

const rules = {
  club_name: [{ required: true, message: '请输入社团名称', trigger: 'blur' }],
  category: [{ required: true, message: '请选择社团类别', trigger: 'change' }],
  intro: [{ required: true, message: '请输入社团简介', trigger: 'blur' }],
}

const isReadOnly = computed(
  () =>
    !club.value ||
    club.value.status !== 'active' ||
    Boolean(club.value.pending_change) ||
    club.value.status === 'cancelling',
)

const pendingMessage = computed(() => {
  if (!club.value) return ''
  if (club.value.status === 'cancelling') return '该社团已有注销申请正在团委审核。'
  if (club.value.pending_change) return '社团资料变更正在审核，审核完成前暂时不能再次修改。'
  return ''
})

function fillForm(value) {
  if (!value) return
  Object.assign(form, {
    club_name: value.club_name,
    category: value.category,
    intro: value.intro,
    founded_date: value.founded_date,
  })
}

async function selectClub(id) {
  selectedClubId.value = id
  clubLoading.value = true
  try {
    const [clubDetail, approved, pending, assessments, activities] = await Promise.all([
      api.clubs.get(id),
      api.clubs.members(id, { join_status: 1 }),
      api.clubs.members(id, { join_status: 0 }),
      api.clubs.assessments(id),
      api.clubs.completedActivities(id),
    ])
    club.value = clubDetail
    members.value = approved
    pendingMembers.value = pending
    assessmentRecords.value = assessments
    completedActivities.value = activities
    fillForm(clubDetail)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    clubLoading.value = false
  }
}

async function loadClubs() {
  loading.value = true
  try {
    const clubs = await api.clubs.list()
    myClubs.value = clubs.filter(
      (item) =>
        item.leader_id === auth.user.student_id &&
        !['cancelled', 'rejected'].includes(item.status),
    )
    if (myClubs.value.length) {
      await selectClub(myClubs.value[0].club_id)
    }
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid || !club.value) return
  const unchanged =
    form.club_name === club.value.club_name &&
    form.category === club.value.category &&
    form.intro === club.value.intro &&
    form.founded_date === club.value.founded_date
  if (unchanged) {
    ElMessage.info('社团资料没有发生变化')
    return
  }
  try {
    await ElMessageBox.confirm(
      '资料修改将保存到数据库，并生成一条团委审核记录。是否继续？',
      '提交资料变更',
      {
        confirmButtonText: '提交审核',
        cancelButtonText: '取消',
        type: 'info',
      },
    )
    saving.value = true
    await api.clubs.update(club.value.club_id, form)
    ElMessage.success('资料变更已提交团委审核')
    await selectClub(club.value.club_id)
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function reviewMember(member, joinStatus) {
  reviewLoading.value = member.member_id
  try {
    await api.clubs.reviewMember(club.value.club_id, member.member_id, {
      join_status: joinStatus,
    })
    ElMessage.success(joinStatus === 1 ? '已通过入社申请' : '已拒绝入社申请')
    await selectClub(club.value.club_id)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    reviewLoading.value = null
  }
}

async function submitCancel() {
  if (!cancelReason.value.trim()) {
    ElMessage.warning('请填写注销原因')
    return
  }
  cancelSubmitting.value = true
  try {
    await api.clubs.cancel(club.value.club_id, {
      reason: cancelReason.value,
    })
    ElMessage.success('注销申请已提交团委审核')
    cancelOpen.value = false
    cancelReason.value = ''
    await selectClub(club.value.club_id)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    cancelSubmitting.value = false
  }
}

watch(cancelOpen, (open) => {
  if (!open) cancelReason.value = ''
})

onMounted(loadClubs)
</script>

<template>
  <div v-loading="loading">
    <PageHeader
      eyebrow="CLUB PROFILE"
      title="我的社团"
      description="维护社团基础档案、处理成员申请、查看学期考核记录并提交注销申请。"
    >
      <template #actions>
        <el-select
          v-if="myClubs.length > 1"
          v-model="selectedClubId"
          style="width: 220px"
          @change="selectClub"
        >
          <el-option
            v-for="item in myClubs"
            :key="item.club_id"
            :label="item.club_name"
            :value="item.club_id"
          />
        </el-select>
      </template>
    </PageHeader>

    <template v-if="club">
      <section v-loading="clubLoading" class="club-manage-hero">
        <div class="manage-emblem">
          {{ CATEGORY_META[club.category]?.icon || '社' }}
        </div>
        <div class="manage-title">
          <span>{{ club.category }} · 社团编号 {{ String(club.club_id).padStart(4, '0') }}</span>
          <h2>{{ club.club_name }}</h2>
          <p>成立于 {{ formatDate(club.founded_date) }} · 负责人 {{ auth.user.student_name }}</p>
        </div>
        <StatusTag :value="club.status" kind="club" />
        <div class="manage-stats">
          <div>
            <strong>{{ members.length }}</strong>
            <span>在册成员</span>
          </div>
          <div>
            <strong>{{ pendingMembers.length }}</strong>
            <span>待处理申请</span>
          </div>
          <div>
            <strong>{{ completedActivities.length }}</strong>
            <span>已完成活动</span>
          </div>
          <div>
            <strong>{{ club.pending_change ? 1 : 0 }}</strong>
            <span>资料审核中</span>
          </div>
        </div>
      </section>

      <el-alert
        v-if="pendingMessage"
        class="manage-alert"
        :title="pendingMessage"
        type="warning"
        :closable="false"
        show-icon
      />

      <div class="manage-layout">
        <section class="surface-card manage-main">
          <div class="manage-tabs">
            <button
              :class="{ active: activeTab === 'profile' }"
              @click="activeTab = 'profile'"
            >
              社团资料
            </button>
            <button
              :class="{ active: activeTab === 'members' }"
              @click="activeTab = 'members'"
            >
              成员管理
              <span v-if="pendingMembers.length">{{ pendingMembers.length }}</span>
            </button>
            <button
              :class="{ active: activeTab === 'activities' }"
              @click="activeTab = 'activities'"
            >
              活动记录
              <span v-if="completedActivities.length">{{ completedActivities.length }}</span>
            </button>
            <button
              :class="{ active: activeTab === 'assessments' }"
              @click="activeTab = 'assessments'"
            >
              考核记录
              <span v-if="assessmentRecords.length">{{ assessmentRecords.length }}</span>
            </button>
          </div>

          <div v-if="activeTab === 'profile'" class="manage-profile">
            <div class="section-title">
              <span class="section-icon"><el-icon><EditPen /></el-icon></span>
              <div>
                <h3>基础信息</h3>
                <p>修改会立即保存，并生成团委审核记录。</p>
              </div>
            </div>
            <div
              v-if="club.pending_change"
              class="pending-change-note"
            >
              <el-icon><InfoFilled /></el-icon>
              <div>
                <strong>正在审核的变更</strong>
                <p>
                  {{ club.pending_change.requested.club_name }}
                  · {{ formatDate(club.pending_change.submit_time, 'YYYY-MM-DD HH:mm') }}
                </p>
              </div>
            </div>
            <el-form
              ref="formRef"
              :model="form"
              :rules="rules"
              label-position="top"
            >
              <div class="form-row">
                <el-form-item label="社团名称" prop="club_name">
                  <el-input v-model="form.club_name" :disabled="isReadOnly" />
                </el-form-item>
                <el-form-item label="社团类别" prop="category">
                  <el-select
                    v-model="form.category"
                    :disabled="isReadOnly"
                    style="width: 100%"
                  >
                    <el-option
                      v-for="category in CLUB_CATEGORIES"
                      :key="category"
                      :label="category"
                      :value="category"
                    />
                  </el-select>
                </el-form-item>
              </div>
              <el-form-item label="成立日期">
                <el-date-picker
                  v-model="form.founded_date"
                  type="date"
                  value-format="YYYY-MM-DD"
                  style="width: 100%"
                  :disabled="isReadOnly"
                />
              </el-form-item>
              <el-form-item label="社团简介" prop="intro">
                <el-input
                  v-model="form.intro"
                  type="textarea"
                  :rows="7"
                  maxlength="500"
                  show-word-limit
                  :disabled="isReadOnly"
                />
              </el-form-item>
            </el-form>
            <div class="manage-form-actions">
              <el-button
                plain
                :disabled="isReadOnly"
                @click="fillForm(club)"
              >
                撤销修改
              </el-button>
              <el-button
                type="primary"
                :loading="saving"
                :disabled="isReadOnly"
                @click="saveProfile"
              >
                提交资料审核
              </el-button>
            </div>
          </div>

          <div v-else-if="activeTab === 'members'" class="members-panel">
            <div class="member-section">
              <div class="card-heading">
                <div>
                  <span>PENDING</span>
                  <h3>待处理申请</h3>
                </div>
                <span class="count-badge">{{ pendingMembers.length }} 项</span>
              </div>
              <div v-if="pendingMembers.length" class="member-request-list">
                <div
                  v-for="member in pendingMembers"
                  :key="member.member_id"
                  class="member-row"
                >
                  <span class="member-avatar">{{ initials(member.student_name) }}</span>
                  <div class="member-copy">
                    <strong>{{ member.student_name }}</strong>
                    <small>{{ member.college_name }} · {{ member.student_id }}</small>
                    <div class="member-application-summary">
                      <p><b>申请理由</b>{{ member.application_reason || '未填写' }}</p>
                      <p><b>兴趣爱好</b>{{ member.applicant_hobbies || '未填写' }}</p>
                      <p><b>相关经历</b>{{ member.relevant_experience || '未填写' }}</p>
                    </div>
                  </div>
                  <span class="member-phone">{{ member.phone }}</span>
                  <div class="member-actions">
                    <el-button
                      size="small"
                      plain
                      :loading="reviewLoading === member.member_id"
                      @click="reviewMember(member, 2)"
                    >
                      拒绝
                    </el-button>
                    <el-button
                      size="small"
                      type="primary"
                      :loading="reviewLoading === member.member_id"
                      @click="reviewMember(member, 1)"
                    >
                      通过
                    </el-button>
                  </div>
                </div>
              </div>
              <EmptyState
                v-else
                title="没有待处理申请"
                description="新的入社申请会及时显示在这里。"
              />
            </div>

            <div class="member-section">
              <div class="card-heading">
                <div>
                  <span>MEMBERS</span>
                  <h3>在册成员</h3>
                </div>
                <span class="count-badge">{{ members.length }} 人</span>
              </div>
              <el-table :data="members" style="width: 100%">
                <el-table-column type="expand">
                  <template #default="{ row }">
                    <div class="member-application-record">
                      <div>
                        <span>申请理由</span>
                        <p>{{ row.application_reason || '未填写' }}</p>
                      </div>
                      <div>
                        <span>兴趣爱好</span>
                        <p>{{ row.applicant_hobbies || '未填写' }}</p>
                      </div>
                      <div>
                        <span>相关经历</span>
                        <p>{{ row.relevant_experience || '未填写' }}</p>
                      </div>
                      <div>
                        <span>联系方式</span>
                        <p>{{ row.phone || '未填写' }}</p>
                      </div>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column label="成员" min-width="190">
                  <template #default="{ row }">
                    <div class="table-person">
                      <span class="member-avatar small">{{ initials(row.student_name) }}</span>
                      <div>
                        <strong>{{ row.student_name }}</strong>
                        <small>{{ row.student_id }}</small>
                      </div>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column prop="college_name" label="学院" min-width="150" />
                <el-table-column label="社团角色" width="110">
                  <template #default="{ row }">
                    {{ row.club_role === 2 ? '负责人' : '成员' }}
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="100">
                  <template #default="{ row }">
                    <StatusTag :value="row.join_status" kind="join" />
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </div>

          <div
            v-else-if="activeTab === 'activities'"
            class="club-completed-activities"
          >
            <div class="card-heading">
              <div>
                <span>COMPLETED ACTIVITIES</span>
                <h3>已完成活动记录</h3>
                <p class="club-assessment-description">
                  只展示该社团已结束的文体活动，包含报名签到与活动口碑汇总。
                </p>
              </div>
              <span class="count-badge">{{ completedActivities.length }} 场</span>
            </div>

            <el-table
              v-if="completedActivities.length"
              :data="completedActivities"
              style="width: 100%"
            >
              <el-table-column type="expand">
                <template #default="{ row }">
                  <div class="completed-activity-detail">
                    <div>
                      <span>活动内容</span>
                      <p>{{ row.content || '暂无活动内容' }}</p>
                    </div>
                    <div>
                      <span>活动总结</span>
                      <p>{{ row.summary || '暂无活动总结' }}</p>
                    </div>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="活动" min-width="210">
                <template #default="{ row }">
                  <div class="completed-activity-title">
                    <span><el-icon><Calendar /></el-icon></span>
                    <div>
                      <strong>{{ row.title }}</strong>
                      <small>{{ row.location }}</small>
                    </div>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="活动时间" min-width="200">
                <template #default="{ row }">
                  {{ formatTimeRange(row.start_time, row.end_time) }}
                </template>
              </el-table-column>
              <el-table-column label="报名 / 签到" width="120" align="center">
                <template #default="{ row }">
                  {{ row.registered_count }} / {{ row.signed_count }}
                </template>
              </el-table-column>
              <el-table-column label="签到率" width="105" align="center">
                <template #default="{ row }">
                  {{ percentage(row.attendance_rate) }}
                </template>
              </el-table-column>
              <el-table-column label="活动口碑" width="115" align="center">
                <template #default="{ row }">
                  {{
                    Number(row.rating_count) > 0
                      ? `${row.rating_average}/5 · ${row.rating_count} 人`
                      : '暂无评分'
                  }}
                </template>
              </el-table-column>
            </el-table>

            <EmptyState
              v-else
              title="暂无已完成活动"
              description="社团活动结束并完成总结后，会显示在这里。"
            />
          </div>

          <div v-else class="club-assessment-panel">
            <div class="card-heading">
              <div>
                <span>ASSESSMENT RECORDS</span>
                <h3>学期考核记录</h3>
                <p class="club-assessment-description">
                  每学期形成一条考核记录；综合得分由活动量、成员规模、签到率、活动口碑、成员参与和团委评分计算。
                </p>
              </div>
              <span class="count-badge">{{ assessmentRecords.length }} 个学期</span>
            </div>

            <el-table
              v-if="assessmentRecords.length"
              :data="assessmentRecords"
              style="width: 100%"
            >
              <el-table-column type="expand">
                <template #default="{ row }">
                  <div class="assessment-record-detail">
                    <div>
                      <span>审定人</span>
                      <strong>{{ row.reviewer_name || '待团委审定' }}</strong>
                    </div>
                    <div>
                      <span>审定意见</span>
                      <strong>{{ row.review_opinion || '暂无审定意见' }}</strong>
                    </div>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="academic_year" label="学期" min-width="205" />
              <el-table-column label="活动 / 成员" width="120" align="center">
                <template #default="{ row }">
                  {{ row.activity_num }} 次 / {{ row.member_num }} 人
                </template>
              </el-table-column>
              <el-table-column label="签到率" width="100" align="center">
                <template #default="{ row }">
                  {{ percentage(row.attend_rate) }}
                </template>
              </el-table-column>
              <el-table-column label="活动口碑" width="105" align="center">
                <template #default="{ row }">
                  {{ Number(row.rating_count) > 0 ? `${row.activity_rating}/5` : '暂无' }}
                </template>
              </el-table-column>
              <el-table-column label="团委评分" width="100" align="center">
                <template #default="{ row }">
                  {{
                    row.formula_version === 'LEGACY'
                      ? '历史记录'
                      : row.admin_score
                        ? `${row.admin_score}/5`
                        : '待评分'
                  }}
                </template>
              </el-table-column>
              <el-table-column label="综合得分" width="100" align="center">
                <template #default="{ row }">
                  <strong>{{ row.final_score ?? '—' }}</strong>
                </template>
              </el-table-column>
              <el-table-column label="等级" width="105" align="center">
                <template #default="{ row }">
                  <span v-if="row.assess_grade" class="grade-pill" :class="row.assess_grade">
                    {{ row.assess_grade }}
                  </span>
                  <span v-else class="muted-cell">待评定</span>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="115">
                <template #default="{ row }">
                  <StatusTag :value="row.assess_status" kind="assessment" />
                </template>
              </el-table-column>
            </el-table>

            <EmptyState
              v-else
              title="暂无考核记录"
              description="团委管理员形成本学期考核记录后会显示在这里。"
            />
          </div>
        </section>

        <aside class="manage-side">
          <section class="surface-card safety-card">
            <span class="section-icon"><el-icon><CircleCheck /></el-icon></span>
            <h3>资料展示规则</h3>
            <ul>
              <li>社团名称在全校范围内不可重复。</li>
              <li>资料修改会立即保存，并同步生成审核记录。</li>
              <li>注销审核期间暂停资料变更与活动申请。</li>
            </ul>
          </section>
          <section class="surface-card danger-card">
            <span class="detail-section-label">DANGER ZONE</span>
            <h3>申请注销社团</h3>
            <p>注销后社团档案将停用，历史活动与成员记录仍保留用于审计。</p>
            <el-button
              plain
              type="danger"
              :disabled="club.status !== 'active'"
              @click="cancelOpen = true"
            >
              提交注销申请
            </el-button>
          </section>
        </aside>
      </div>
    </template>

    <EmptyState
      v-else-if="!loading"
      title="当前账号还没有负责的社团"
      description="社团成立申请通过后，社团资料管理入口会自动开放。"
    >
      <el-button type="primary" @click="$router.push('/clubs')">浏览社团广场</el-button>
    </EmptyState>

    <el-dialog
      v-model="cancelOpen"
      title="提交社团注销申请"
      width="480px"
      align-center
    >
      <p class="dialog-intro">
        注销不会立即生效，需由团委管理员审核。请说明注销原因。
      </p>
      <el-input
        v-model="cancelReason"
        type="textarea"
        :rows="5"
        maxlength="255"
        show-word-limit
        placeholder="例如：成员规模持续下降，经全体成员会议决定申请注销。"
      />
      <template #footer>
        <el-button @click="cancelOpen = false">取消</el-button>
        <el-button
          type="danger"
          :loading="cancelSubmitting"
          @click="submitCancel"
        >
          提交注销申请
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
