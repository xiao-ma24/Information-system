<template>
  <div class="page" v-loading="loading">
    <!-- 顶部：身份卡 -->
    <div class="panel profile-head">
      <div class="avatar">{{ (person?.name || user?.name || '?').slice(0, 1) }}</div>
      <div class="head-main">
        <div class="name-line">
          <span class="name">{{ person?.name || user?.name }}</span>
          <el-tag size="small" effect="plain">{{ person?.person_category || user?.role }}</el-tag>
          <el-tag size="small" type="info" effect="plain">{{ user?.role }}</el-tag>
        </div>
        <div class="sub muted">
          {{ person?.person_code }} · {{ person?.department || '未归属部门' }}
          <template v-if="person?.position"> · {{ person.position }}</template>
        </div>
      </div>
    </div>

    <!-- 与我相关的数据 -->
    <el-row :gutter="16">
      <el-col v-for="s in statItems" :key="s.label" :xs="12" :sm="12" :md="6">
        <div class="stat">
          <div class="stat-label">{{ s.label }}</div>
          <div class="stat-value num-strong" :style="{ color: s.color }">{{ s.value }}</div>
        </div>
      </el-col>
    </el-row>

    <!-- 基本信息 -->
    <div class="panel">
      <h3 class="panel-title"><el-icon><User /></el-icon> 基本信息</h3>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="姓名">{{ person?.name || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="isStudent ? '学号' : '工号'">
          {{ person?.person_code || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="性别">{{ person?.gender || '—' }}</el-descriptions-item>
        <el-descriptions-item label="人员类别">{{ person?.person_category || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="isStudent ? '所属学院' : '所属部门'">
          {{ person?.department || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ person?.phone || '—' }}</el-descriptions-item>

        <!-- 岗位 / 用工类型 / 入职日期：只有后勤在职人员才有意义 -->
        <template v-if="isInternal">
          <el-descriptions-item label="岗位">{{ person?.position || '—' }}</el-descriptions-item>
          <el-descriptions-item label="用工类型">{{ person?.employment_type || '—' }}</el-descriptions-item>
          <el-descriptions-item label="入职日期">{{ formatDate(person?.hire_date) }}</el-descriptions-item>
        </template>
      </el-descriptions>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { authApi } from '../api'
import { INTERNAL_ROLES } from '../utils/dict'
import { formatDate } from '../utils/format'
import { session } from '../utils/session'

const loading = ref(false)
const person = ref(null)
const stats = ref({})
const user = computed(() => session.user)

const isStaff = computed(() => INTERNAL_ROLES.includes(user.value?.role))
/** 后勤内部人员（含系统管理员）：基本信息里多显示岗位/用工类型/入职日期 */
const isInternal = computed(() => INTERNAL_ROLES.includes(user.value?.role))
/** 学生 / 教职工：只看本人数据 */
const isSelfOnly = computed(() => ['学生', '教职工'].includes(user.value?.role))
const isStudent = computed(() => user.value?.role === '学生')

/**
 * 展示哪些数据条数，按身份区分：
 *  学生 / 教职工：我在系统里产生的数据（报修、住宿申请、账单、投诉）
 *  内部人员：我处理的工作量（处理工单、申领、排班）
 */
const statItems = computed(() => {
  const s = stats.value || {}
  if (isStaff.value) {
    return [
      { label: '我处理的工单', value: s.handledCount ?? 0, color: '#409eff' },
      { label: '其中已完成', value: s.handledDoneCount ?? 0, color: '#67c23a' },
      { label: '我提交的申领', value: s.myRequisitionCount ?? 0, color: '#e6a23c' },
      { label: '我的排班记录', value: s.myScheduleCount ?? 0, color: '#909399' }
    ]
  }
  return [
    { label: '我提交的报修', value: s.myRepairCount ?? 0, color: '#409eff' },
    { label: '我的住宿申请', value: s.myDormApplyCount ?? 0, color: '#67c23a' },
    { label: '我的待缴账单', value: s.myUnpaidBillCount ?? 0, color: '#e6a23c' },
    { label: '我的投诉', value: s.myComplaintCount ?? 0, color: '#909399' }
  ]
})

async function load() {
  loading.value = true
  try {
    const data = await authApi.profile()
    person.value = data.person
    stats.value = data.stats || {}
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.profile-head {
  display: flex;
  align-items: center;
  gap: 18px;
}

.avatar {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: linear-gradient(135deg, #409eff, #2b5876);
  color: #fff;
  font-size: 26px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.name-line {
  display: flex;
  align-items: center;
  gap: 10px;
}

.name {
  font-size: 20px;
  font-weight: 600;
}

.sub {
  margin-top: 6px;
  font-size: 13px;
}

.stat {
  background: #fff;
  border-radius: 8px;
  box-shadow: var(--lg-shadow);
  padding: 16px;
  margin-bottom: 16px;
}

.stat-label {
  color: #606266;
  font-size: 13px;
}

.stat-value {
  font-size: 28px;
  line-height: 1.3;
  margin-top: 4px;
}
</style>
