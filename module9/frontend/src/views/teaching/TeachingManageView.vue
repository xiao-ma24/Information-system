<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
  NButton,
  NDatePicker,
  NIcon,
  NInput,
  NInputNumber,
  NModal,
  NPagination,
  NResult,
  NSelect,
  NSpin,
  NTabPane,
  NTabs,
  NTag,
  NTimePicker,
  useMessage,
} from 'naive-ui'
import {
  BookOutline,
  RepeatOutline,
  SearchOutline,
} from '@vicons/ionicons5'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { getLabCalendar } from '@/api/modules/lab'
import {
  getAvailableTeachingLabs,
  getTeachingCourseList,
  getTeachingSessionList,
  rescheduleTeachingSession,
} from '@/api/modules/teaching'
import { teachingKeys } from '@/api/query-keys'
import type { LabCalendarItem } from '@/api/types/lab'
import type {
  TeachingCourseStatus,
  TeachingSession,
} from '@/api/types/teaching'
import { RESERVATION_SOURCE_LABELS, RESERVATION_STATUS_LABELS } from '@/constants/reservation'
import { useAuthStore } from '@/stores/auth'
import { validateDescriptiveText } from '@/utils/textValidation'

const message = useMessage()
const queryClient = useQueryClient()
const authStore = useAuthStore()

const isAdmin = computed(() => authStore.isAdmin)
const activeTab = ref<'courses' | 'sessions'>(isAdmin.value ? 'courses' : 'sessions')

// ===== Course Filters & Query =====
const courseFilter = reactive({
  semester: '',
  status: null as TeachingCourseStatus | null,
  keyword: '',
  page: 1,
  size: 10,
})

const courseQueryParams = computed(() => ({
  semester: courseFilter.semester.trim() || undefined,
  status: courseFilter.status ?? undefined,
  keyword: courseFilter.keyword.trim() || undefined,
  page: courseFilter.page,
  size: courseFilter.size,
}))

const {
  data: coursePage,
  isLoading: loadingCourses,
  isError: courseError,
} = useQuery({
  queryKey: [...teachingKeys.courses, courseQueryParams],
  queryFn: () => getTeachingCourseList(courseQueryParams.value).then((r) => r.data.data),
  placeholderData: (prev: unknown) => prev,
})

const courses = computed(() => coursePage.value?.records ?? [])
const courseTotal = computed(() => coursePage.value?.total ?? 0)
const coursePageCount = computed(() => Math.ceil(courseTotal.value / courseFilter.size))

// All courses for session dropdown filter
const { data: allCoursesData } = useQuery({
  queryKey: [...teachingKeys.courses, 'options'],
  queryFn: () => getTeachingCourseList({ page: 1, size: 100 }).then((r) => r.data.data),
})

const allCourseOptions = computed(() =>
  (allCoursesData.value?.records ?? []).map((c) => ({
    label: `${c.courseName}（${c.courseCode} · ${c.semester}）`,
    value: c.id,
  })),
)

// ===== Session Filters & Query =====
const sessionFilter = reactive({
  courseId: null as number | null,
  semester: '',
  weekNo: null as number | null,
  status: 'approved' as string | null,
  page: 1,
  size: 10,
})

const sessionQueryParams = computed(() => ({
  courseId: sessionFilter.courseId ?? undefined,
  semester: sessionFilter.semester.trim() || undefined,
  weekNo: sessionFilter.weekNo ?? undefined,
  status: sessionFilter.status ?? undefined,
  page: sessionFilter.page,
  size: sessionFilter.size,
}))

const {
  data: sessionPage,
  isLoading: loadingSessions,
  isError: sessionError,
} = useQuery({
  queryKey: [...teachingKeys.sessions, sessionQueryParams],
  queryFn: () => getTeachingSessionList(sessionQueryParams.value).then((r) => r.data.data),
  placeholderData: (prev: unknown) => prev,
})

const sessions = computed(() => sessionPage.value?.records ?? [])
const sessionTotal = computed(() => sessionPage.value?.total ?? 0)
const sessionPageCount = computed(() => Math.ceil(sessionTotal.value / sessionFilter.size))

function invalidateTeaching() {
  queryClient.invalidateQueries({ queryKey: teachingKeys.courses })
  queryClient.invalidateQueries({ queryKey: teachingKeys.sessions })
  queryClient.invalidateQueries({ queryKey: ['reservations'] })
}

// ===== Teacher Temporary Reschedule =====
const rescheduleModalOpen = ref(false)
const rescheduleTarget = ref<TeachingSession | null>(null)
const rescheduleForm = reactive({
  labId: null as number | null,
  date: null as string | null,
  startTime: null as string | null,
  endTime: null as string | null,
  reason: '',
})

const canSearch = computed(() => !!(rescheduleModalOpen.value && rescheduleTarget.value &&
  rescheduleForm.date && rescheduleForm.startTime && rescheduleForm.endTime &&
  rescheduleForm.startTime < rescheduleForm.endTime))

const availableLabs = useQuery({
  queryKey: computed(() => [
    'teaching',
    'available-labs',
    rescheduleTarget.value?.id,
    rescheduleForm.date,
    rescheduleForm.startTime,
    rescheduleForm.endTime,
  ]),
  enabled: canSearch,
  staleTime: 0,
  queryFn: async () => (await getAvailableTeachingLabs(rescheduleTarget.value!.id, {
    date: rescheduleForm.date!,
    startTime: rescheduleForm.startTime!,
    endTime: rescheduleForm.endTime!,
  })).data.data,
})

const availableOptions = computed(() => (availableLabs.data.value ?? []).map((lab) => ({
  value: lab.id,
  label: `${lab.name}（${lab.capacity}人） · ${lab.configuration || '暂无配置说明'}`,
})))

watch(() => [rescheduleForm.date, rescheduleForm.startTime, rescheduleForm.endTime], () => {
  rescheduleForm.labId = null
})

const unchanged = computed(() => {
  const s = rescheduleTarget.value
  return s && s.labId === rescheduleForm.labId && s.date === rescheduleForm.date &&
    s.startTime === rescheduleForm.startTime && s.endTime === rescheduleForm.endTime
})

const targetReady = computed(() => canSearch.value && !unchanged.value && !availableLabs.isFetching.value &&
  availableOptions.value.some((option) => option.value === rescheduleForm.labId))

const reschedulePreviewLabId = computed(() => rescheduleForm.labId ?? rescheduleTarget.value?.labId ?? null)
const reschedulePreviewLabName = computed(() => {
  if (rescheduleForm.labId) {
    const found = (availableLabs.data.value ?? []).find((l) => l.id === rescheduleForm.labId)
    if (found) return found.name
  }
  return rescheduleTarget.value?.labName ?? ''
})
const rescheduleDaySchedule = ref<LabCalendarItem[]>([])
const loadingRescheduleSchedule = ref(false)

watch(
  () => [rescheduleModalOpen.value, reschedulePreviewLabId.value, rescheduleForm.date] as const,
  async ([open, labId, date]) => {
    if (!open || !labId || !date || typeof getLabCalendar !== 'function') {
      rescheduleDaySchedule.value = []
      return
    }
    loadingRescheduleSchedule.value = true
    try {
      const res = await getLabCalendar(labId, { dateFrom: date, dateTo: date })
      rescheduleDaySchedule.value = res?.data?.data ?? []
    } catch {
      rescheduleDaySchedule.value = []
    } finally {
      loadingRescheduleSchedule.value = false
    }
  },
)

function openRescheduleSession(session: TeachingSession) {
  rescheduleTarget.value = session
  rescheduleForm.labId = null
  rescheduleForm.date = session.date
  rescheduleForm.startTime = session.startTime
  rescheduleForm.endTime = session.endTime
  rescheduleForm.reason = ''
  rescheduleModalOpen.value = true
}

const rescheduleMutation = useMutation({
  mutationFn: () =>
    rescheduleTeachingSession(rescheduleTarget.value!.id, {
      labId: rescheduleForm.labId!,
      equipmentId: rescheduleForm.labId === rescheduleTarget.value?.labId ? rescheduleTarget.value?.equipmentId : undefined,
      date: rescheduleForm.date!,
      startTime: rescheduleForm.startTime!,
      endTime: rescheduleForm.endTime!,
      reason: rescheduleForm.reason.trim(),
    }),
  onSuccess: () => {
    message.success('调课申请已提交至统一改期审批流')
    rescheduleModalOpen.value = false
    invalidateTeaching()
  },
  onError: (err) => message.error(err instanceof Error ? err.message : '调课申请失败'),
})

function submitSessionReschedule() {
  if (!rescheduleForm.labId || !rescheduleForm.date || !rescheduleForm.startTime || !rescheduleForm.endTime) {
    message.warning('请填写完整的目标实验室、日期与时段')
    return
  }
  if (rescheduleForm.startTime >= rescheduleForm.endTime) {
    message.warning('开始时间必须早于结束时间')
    return
  }
  const reasonErr = validateDescriptiveText(rescheduleForm.reason, '调课原因')
  if (reasonErr) {
    message.warning(reasonErr)
    return
  }
  if (targetReady.value) rescheduleMutation.mutate()
}

function filterSessionsByCourse(courseId: number) {
  sessionFilter.courseId = courseId
  sessionFilter.page = 1
  activeTab.value = 'sessions'
}

function teachingStatusLabel(status: string): string {
  const map: Record<string, string> = {
    approved: '未开始（已排课）',
    'in-use': '上课中',
    completed: '已完成',
    cancelled: '已取消',
    pending: '待确认',
  }
  return map[status] ?? RESERVATION_STATUS_LABELS[status as keyof typeof RESERVATION_STATUS_LABELS] ?? status
}

function reservationTagType(status: string): 'default' | 'success' | 'warning' | 'error' | 'info' {
  const map: Record<string, 'default' | 'success' | 'warning' | 'error' | 'info'> = {
    pending: 'warning',
    approved: 'success',
    'in-use': 'info',
    completed: 'default',
    cancelled: 'default',
    rejected: 'error',
  }
  return map[status] ?? 'default'
}
</script>

<template>
  <div class="space-y-5">
    <div class="nb-card p-6 flex items-center justify-between gap-4 flex-wrap">
      <div class="flex items-center gap-3.5">
        <div class="hidden sm:flex w-11 h-11 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary items-center justify-center">
          <NIcon :size="22"><BookOutline /></NIcon>
        </div>
        <div>
          <h1 class="text-xl lg:text-2xl font-semibold text-nb tracking-tight">
            {{ isAdmin ? '教学排课' : '我的实验课表' }}
          </h1>
          <p class="text-xs text-nb-secondary mt-0.5">
            {{
              isAdmin
                ? '实验课程与初始排课数据由教务排课系统同步，此处仅作查看；教师临时调课申请请在审批中心处理。'
                : '以下实验课表由教务排课系统自动同步，如需临时调整时间或实验室可发起调课申请。'
            }}
          </p>
        </div>
      </div>
      <NTag size="small" type="info" :bordered="false">
        数据来源：教务排课系统同步
      </NTag>
    </div>

    <div class="nb-card p-5">
      <NTabs v-model:value="activeTab" type="line" animated>
        <!-- Tab 1: Courses (Admin read-only synchronized list) -->
        <NTabPane v-if="isAdmin" name="courses" tab="实验课程管理">
          <div class="space-y-4 pt-2">
            <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 items-end">
              <div>
                <span class="block text-xs font-medium text-nb-secondary mb-1">关键词</span>
                <NInput
                  v-model:value="courseFilter.keyword"
                  clearable
                  placeholder="课程名称 / 课程代码"
                  @keyup.enter="courseFilter.page = 1"
                >
                  <template #prefix><NIcon :size="15"><SearchOutline /></NIcon></template>
                </NInput>
              </div>
              <div>
                <span class="block text-xs font-medium text-nb-secondary mb-1">学期</span>
                <NInput
                  v-model:value="courseFilter.semester"
                  clearable
                  placeholder="例如 2026-2027-1"
                  @keyup.enter="courseFilter.page = 1"
                />
              </div>
              <div>
                <span class="block text-xs font-medium text-nb-secondary mb-1">课程状态</span>
                <NSelect
                  v-model:value="courseFilter.status"
                  clearable
                  placeholder="全部状态"
                  :options="[
                    { label: '启用中', value: 'active' },
                    { label: '已停用', value: 'inactive' },
                  ]"
                  @update:value="courseFilter.page = 1"
                />
              </div>
              <div class="flex gap-2">
                <NButton
                  secondary
                  @click="
                    courseFilter.keyword = '';
                    courseFilter.semester = '';
                    courseFilter.status = null;
                    courseFilter.page = 1;
                  "
                >
                  重置筛选
                </NButton>
              </div>
            </div>

            <NSpin :show="loadingCourses">
              <NResult v-if="courseError" status="error" title="课程列表加载失败" description="请稍后重试" />
              <div v-else-if="courses.length" class="space-y-3">
                <div
                  v-for="course in courses"
                  :key="course.id"
                  class="rounded-xl border border-nb bg-surface px-5 py-4 hover:border-teal-500/40 transition-colors"
                >
                  <div class="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
                    <div class="space-y-1 min-w-0">
                      <div class="flex items-center gap-2 flex-wrap">
                        <span class="text-base font-semibold text-nb">{{ course.courseName }}</span>
                        <NTag size="small" :bordered="false" class="tabular-nums">{{ course.courseCode }}</NTag>
                        <NTag :type="course.status === 'active' ? 'success' : 'default'" size="small">
                          {{ course.status === 'active' ? '启用中' : '已停用' }}
                        </NTag>
                        <NTag size="small" type="info" :bordered="false" class="tabular-nums">{{ course.semester }}</NTag>
                      </div>
                      <p class="text-sm text-nb-secondary">
                        授课教师：<span class="font-medium text-nb">{{ course.teacherName }}</span>
                        · 已同步课次：<span class="font-medium text-primary tabular-nums">{{ course.activeSessionCount }}</span>
                        / <span class="tabular-nums">{{ course.sessionCount }}</span>
                      </p>
                      <p v-if="course.remark" class="text-xs text-nb-muted truncate">{{ course.remark }}</p>
                    </div>

                    <div class="flex flex-wrap items-center gap-2 shrink-0">
                      <NButton size="small" secondary type="primary" @click="filterSessionsByCourse(course.id)">
                        查看课次
                      </NButton>
                    </div>
                  </div>
                </div>
              </div>
              <div v-else class="py-12 text-center text-sm text-nb-muted">
                暂无教务排课系统同步的实验课程
              </div>
            </NSpin>

            <div v-if="coursePageCount > 1" class="flex justify-center pt-2">
              <NPagination
                :page="courseFilter.page"
                :page-count="coursePageCount"
                @update:page="(p: number) => { courseFilter.page = p }"
              />
            </div>
          </div>
        </NTabPane>

        <!-- Tab 2: Sessions -->
        <NTabPane name="sessions" tab="排课日程明细">
          <div class="space-y-4 pt-2">
            <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3 items-end">
              <div class="lg:col-span-2">
                <span class="block text-xs font-medium text-nb-secondary mb-1">所属课程</span>
                <NSelect
                  v-model:value="sessionFilter.courseId"
                  :options="allCourseOptions"
                  clearable
                  filterable
                  placeholder="全部课程"
                  @update:value="sessionFilter.page = 1"
                />
              </div>
              <div>
                <span class="block text-xs font-medium text-nb-secondary mb-1">教学周次</span>
                <NInputNumber
                  v-model:value="sessionFilter.weekNo"
                  :min="1"
                  :max="60"
                  clearable
                  placeholder="全部周次"
                  class="w-full"
                  @update:value="sessionFilter.page = 1"
                />
              </div>
              <div>
                <span class="block text-xs font-medium text-nb-secondary mb-1">课次状态</span>
                <NSelect
                  v-model:value="sessionFilter.status"
                  clearable
                  placeholder="全部状态"
                  :options="[
                    { label: '未开始（已排课）', value: 'approved' },
                    { label: '上课中', value: 'in-use' },
                    { label: '已完成', value: 'completed' },
                    { label: '已取消', value: 'cancelled' },
                  ]"
                  @update:value="sessionFilter.page = 1"
                />
              </div>
              <div>
                <NButton
                  secondary
                  @click="
                    sessionFilter.courseId = null;
                    sessionFilter.semester = '';
                    sessionFilter.weekNo = null;
                    sessionFilter.status = null;
                    sessionFilter.page = 1;
                  "
                >
                  重置筛选
                </NButton>
              </div>
            </div>

            <NSpin :show="loadingSessions">
              <NResult v-if="sessionError" status="error" title="排课日程加载失败" description="请稍后重试" />
              <div v-else-if="sessions.length" class="space-y-3">
                <div
                  v-for="s in sessions"
                  :key="s.id"
                  class="rounded-xl border border-nb bg-surface px-5 py-4 hover:border-teal-500/40 transition-colors"
                >
                  <div class="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
                    <div class="space-y-1 min-w-0">
                      <div class="flex items-center gap-2 flex-wrap">
                        <NTag type="primary" size="small" class="tabular-nums">第 {{ s.weekNo }} 周</NTag>
                        <span class="text-base font-semibold text-nb">{{ s.courseName }}</span>
                        <span class="text-xs text-nb-muted tabular-nums">({{ s.courseCode }})</span>
                        <NTag :type="reservationTagType(s.reservationStatus)" size="small">
                          {{ teachingStatusLabel(s.reservationStatus) }}
                        </NTag>
                        <NTag v-if="s.rescheduleStatus === 'pending'" type="warning" size="small">
                          调课待审批
                        </NTag>
                        <NTag v-else-if="s.rescheduleStatus === 'approved'" type="info" size="small">
                          已调课
                        </NTag>
                      </div>
                      <p class="text-sm text-nb-secondary tabular-nums">
                        {{ s.labName }}
                        <template v-if="s.equipmentName"> · {{ s.equipmentName }}</template>
                        · {{ s.date }} {{ s.startTime }}-{{ s.endTime }}
                        · {{ s.teacherName }}
                        <template v-if="s.participants"> · {{ s.participants }}人</template>
                      </p>
                      <p v-if="s.purpose || s.remark" class="text-xs text-nb-muted truncate">
                        {{ s.purpose }}<template v-if="s.remark">（{{ s.remark }}）</template>
                      </p>
                    </div>

                    <div v-if="!isAdmin" class="flex items-center gap-2 shrink-0">
                      <NButton
                        v-if="s.reservationStatus === 'approved' && s.rescheduleStatus !== 'pending'"
                        size="small"
                        secondary
                        @click="openRescheduleSession(s)"
                      >
                        <template #icon><NIcon><RepeatOutline /></NIcon></template>
                        申请调课
                      </NButton>
                    </div>
                  </div>
                </div>
              </div>
              <div v-else class="py-12 text-center text-sm text-nb-muted">
                暂无符合条件的排课记录
              </div>
            </NSpin>

            <div v-if="sessionPageCount > 1" class="flex justify-center pt-2">
              <NPagination
                :page="sessionFilter.page"
                :page-count="sessionPageCount"
                @update:page="(p: number) => { sessionFilter.page = p }"
              />
            </div>
          </div>
        </NTabPane>
      </NTabs>
    </div>

    <!-- Teacher Temporary Reschedule Modal -->
    <NModal v-model:show="rescheduleModalOpen" preset="card" title="申请教学调课" class="max-w-lg">
      <div class="space-y-3">
        <p v-if="rescheduleTarget" class="text-sm text-nb-secondary">
          原课次：<span class="font-medium text-nb">{{ rescheduleTarget.courseName }}（第{{ rescheduleTarget.weekNo }}周）</span>
          · {{ rescheduleTarget.date }} {{ rescheduleTarget.startTime }}-{{ rescheduleTarget.endTime }} · {{ rescheduleTarget.labName }} · {{ rescheduleTarget.participants ?? 0 }}人
        </p>
        <NDatePicker v-model:formatted-value="rescheduleForm.date" type="date" value-format="yyyy-MM-dd" class="w-full" />
        <div
          v-if="reschedulePreviewLabId && rescheduleForm.date"
          class="rounded-lg border border-nb bg-surface-alt/60 px-3.5 py-2.5 text-xs space-y-1.5"
        >
          <p class="font-semibold text-nb">
            当日场地占用参考（{{ reschedulePreviewLabName }} · {{ rescheduleForm.date }}）
          </p>
          <p v-if="loadingRescheduleSchedule" class="text-nb-muted">正在查询当日占用排期...</p>
          <div v-else-if="rescheduleDaySchedule.length" class="flex flex-wrap gap-1.5">
            <span
              v-for="(item, idx) in rescheduleDaySchedule"
              :key="idx"
              class="inline-flex items-center gap-1 rounded border border-nb bg-surface px-2 py-0.5 tabular-nums"
            >
              <span
                class="px-1 py-0.5 rounded font-medium"
                :class="item.type === 'closure'
                  ? 'bg-rose-50 text-rose-600 dark:bg-rose-500/15'
                  : item.sourceType === 'teaching'
                    ? 'bg-indigo-50 text-indigo-600 dark:bg-indigo-500/15 dark:text-indigo-300'
                    : 'bg-teal-50 text-primary dark:bg-teal-500/15'"
              >
                {{
                  item.type === 'closure'
                    ? '封闭'
                    : RESERVATION_SOURCE_LABELS[(item.sourceType ?? 'shared') as keyof typeof RESERVATION_SOURCE_LABELS] ?? '已占'
                }}
              </span>
              <span class="text-nb">
                {{ String(item.startAt).slice(11, 16) }}~{{ String(item.endAt).slice(11, 16) }}
              </span>
            </span>
          </div>
          <p v-else class="text-emerald-700 dark:text-emerald-300 font-medium">
            该实验室当日全天空闲，无排课或预约占用。
          </p>
        </div>
        <div class="grid grid-cols-2 gap-3">
          <NTimePicker v-model:formatted-value="rescheduleForm.startTime" value-format="HH:mm" format="HH:mm" placeholder="开始时间" />
          <NTimePicker v-model:formatted-value="rescheduleForm.endTime" value-format="HH:mm" format="HH:mm" placeholder="结束时间" />
        </div>
        <NSelect
          v-model:value="rescheduleForm.labId"
          :options="canSearch ? availableOptions : []"
          :disabled="!canSearch"
          :loading="availableLabs.isFetching.value"
          filterable
          placeholder="选择可用实验室，可搜索软件或设备配置"
        />
        <p v-if="availableLabs.isError.value">查询失败，请重新查询。<NButton text @click="availableLabs.refetch()">重试</NButton></p>
        <p v-else-if="canSearch && !availableLabs.isFetching.value && !availableOptions.length">该时段没有满足人数要求的可用实验室。</p>
        <p v-if="unchanged">请选择新的时段或实验室。</p>
        <NInput v-model:value="rescheduleForm.reason" type="textarea" :rows="3" maxlength="500" placeholder="请填写调课原因（必填）" />
        <div class="flex justify-end gap-2">
          <NButton @click="rescheduleModalOpen = false">取消</NButton>
          <NButton
            type="primary"
            :disabled="!targetReady || !rescheduleForm.reason.trim()"
            :loading="rescheduleMutation.isPending.value"
            @click="submitSessionReschedule"
          >
            提交调课申请
          </NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
