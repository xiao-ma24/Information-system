<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  NAlert,
  NButton,
  NDatePicker,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  NSelect,
  NTag,
  NTimePicker,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import { ArrowBackOutline, CheckmarkCircleOutline, FlaskOutline, WarningOutline } from '@vicons/ionicons5'
import { useRoute, useRouter } from 'vue-router'
import { getEquipmentList } from '@/api/modules/equipment'
import { getLabAvailability, getLabCalendar, getLabList } from '@/api/modules/lab'
import type { Equipment } from '@/api/types/equipment'
import type { Lab, LabAvailability, LabCalendarItem } from '@/api/types/lab'
import { useReservation } from '@/composables/useReservation'
import { LAB_TYPE_LABELS } from '@/constants/lab'
import { LAB_RESERVATION_TEXT, RESERVATION_SOURCE_LABELS } from '@/constants/reservation'
import { useAuthStore } from '@/stores/auth'
import { validateDescriptiveText } from '@/utils/textValidation'

const route = useRoute()
const router = useRouter()
const message = useMessage()
const authStore = useAuthStore()
const { submit, submitting } = useReservation()
const formRef = ref<FormInst | null>(null)
const labs = ref<Lab[]>([])
const loadingLabs = ref(true)
const availability = ref<LabAvailability | null>(null)
const checkingAvailability = ref(false)
const daySchedule = ref<LabCalendarItem[]>([])
const loadingDaySchedule = ref(false)

const isStudent = computed(() => authStore.user?.role === 'student')
const roleLabel = computed(() => (isStudent.value ? '学生申请' : '教师申请'))
const identityNo = computed(() =>
  authStore.user?.studentId || authStore.user?.username || LAB_RESERVATION_TEXT.notSet,
)

const gradeLabel = computed(() => {
  const grade = authStore.user?.grade
  const names: Record<number, string> = {
    1: '大一',
    2: '大二',
    3: '大三',
    4: '大四',
    5: '硕士研究生',
    6: '博士研究生',
  }
  return grade && names[grade] ? names[grade] : LAB_RESERVATION_TEXT.notSet
})

const studentEligible = computed(() => {
  if (!isStudent.value) return true
  const grade = authStore.user?.grade ?? 0
  return grade >= 3 && authStore.user?.bookingPermission !== false
})

const resourceFilter = ref('')
const allEquipments = ref<Equipment[]>([])

const model = reactive({
  labId: null as number | null,
  date: null as string | null,
  startTime: '09:00' as string | null,
  endTime: '11:00' as string | null,
  participants: 2,
  purpose: '',
  advisor: '',
  equipmentRequirement: '',
})

const rules = computed<FormRules>(() => {
  const base: FormRules = {
    labId: { required: true, type: 'number', message: LAB_RESERVATION_TEXT.labPlaceholder, trigger: ['blur', 'change'] },
    date: { required: true, message: LAB_RESERVATION_TEXT.datePlaceholder, trigger: ['blur', 'change'] },
    purpose: { required: true, message: LAB_RESERVATION_TEXT.purposePlaceholder, trigger: 'blur' },
    participants: { required: true, type: 'number', min: 1, message: LAB_RESERVATION_TEXT.participantsLabel, trigger: 'blur' },
  }
  if (isStudent.value) {
    base.advisor = { required: true, message: LAB_RESERVATION_TEXT.advisorPlaceholder, trigger: 'blur' }
  }
  return base
})

const filteredLabs = computed(() => {
  const kw = resourceFilter.value.trim().toLowerCase()
  if (!kw) return labs.value
  return labs.value.filter((lab) => {
    const labMatch =
      lab.name.toLowerCase().includes(kw) ||
      lab.location?.toLowerCase().includes(kw) ||
      lab.softwareFeatures?.toLowerCase().includes(kw)
    const eqMatch = allEquipments.value.some(
      (e) =>
        e.labId === lab.id &&
        (e.name.toLowerCase().includes(kw) ||
          e.model?.toLowerCase().includes(kw) ||
          e.serialNumber?.toLowerCase().includes(kw)),
    )
    return labMatch || eqMatch
  })
})

const labOptions = computed(() =>
  filteredLabs.value.map((lab) => ({
    label: `${lab.name}（${LAB_TYPE_LABELS[lab.labType ?? 'shared'] ?? '共享'} · ${lab.location} · 容量 ${lab.capacity}人 · ${lab.openTime}-${lab.closeTime}）`,
    value: lab.id,
  })),
)

const selectedLab = computed(() => labs.value.find((lab) => lab.id === model.labId) || null)
const selectedLabEquipments = computed(() =>
  model.labId ? allEquipments.value.filter((e) => e.labId === model.labId && e.status !== 'scrapped') : [],
)
const selectedLabEquipmentStats = computed(() => {
  const list = selectedLabEquipments.value
  return {
    total: list.length,
    available: list.filter((e) => e.status === 'available').length,
    maintenance: list.filter((e) => e.status === 'maintenance').length,
    inUse: list.filter((e) => e.status === 'in-use').length,
  }
})
const maxParticipants = computed(() => selectedLab.value?.capacity || 50)

onMounted(async () => {
  try {
    const [labRes, equipRes] = await Promise.all([
      getLabList({ page: 1, size: 200 }),
      typeof getEquipmentList === 'function' ? getEquipmentList({ page: 1, size: 100 }).catch(() => null) : Promise.resolve(null),
    ])
    allEquipments.value = equipRes?.data?.data?.records ?? []
    const userDept = authStore.user?.department?.trim()
    labs.value = labRes.data.data.records.filter((lab) => {
      if (lab.status !== 'open') return false
      if (userDept && lab.department?.trim() && lab.department.trim() !== userDept) return false
      const type = lab.labType ?? 'shared'
      return isStudent.value ? type === 'shared' : type === 'shared' || type === 'research'
    })
    const queryLabId = Number(route.query.labId)
    if (Number.isFinite(queryLabId) && labs.value.some((lab) => lab.id === queryLabId)) {
      model.labId = queryLabId
    }
  } catch {
    message.error(LAB_RESERVATION_TEXT.loadLabsFailed)
  } finally {
    loadingLabs.value = false
  }
})

watch(
  () => [model.labId, model.date] as const,
  async ([labId, date]) => {
    if (!labId || !date || typeof getLabCalendar !== 'function') {
      daySchedule.value = []
      return
    }
    loadingDaySchedule.value = true
    try {
      const res = await getLabCalendar(labId, { dateFrom: date, dateTo: date })
      daySchedule.value = res?.data?.data ?? []
    } catch {
      daySchedule.value = []
    } finally {
      loadingDaySchedule.value = false
    }
  },
)

watch(
  () => [model.labId, model.date, model.startTime, model.endTime] as const,
  async ([labId, date, startTime, endTime]) => {
    if (!labId || !date || !startTime || !endTime || endTime <= startTime) {
      availability.value = null
      return
    }
    checkingAvailability.value = true
    try {
      const res = await getLabAvailability(labId, { date, startTime, endTime })
      availability.value = res.data.data
    } catch {
      availability.value = null
    } finally {
      checkingAvailability.value = false
    }
  },
)

function handleLabChange(value: number) {
  model.labId = value
  const lab = labs.value.find((item) => item.id === value)
  if (lab && model.participants > lab.capacity) model.participants = lab.capacity
}

function isDateDisabled(timestamp: number) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const maxDate = new Date(today)
  maxDate.setDate(maxDate.getDate() + (isStudent.value ? 14 : 60))
  return timestamp < today.getTime() || timestamp > maxDate.getTime()
}

async function handleSubmit() {
  if (!studentEligible.value) {
    message.warning('仅大三、大四及硕士/博士研究生且具备预约许可的学生可申请实验室')
    return
  }
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  if (!model.labId) {
    message.warning(LAB_RESERVATION_TEXT.missingLabWarning)
    return
  }
  if (!model.date) {
    message.warning(LAB_RESERVATION_TEXT.missingDateWarning)
    return
  }
  if (!model.startTime || !model.endTime) {
    message.warning(LAB_RESERVATION_TEXT.missingTimeWarning)
    return
  }
  if (model.endTime <= model.startTime) {
    message.warning(LAB_RESERVATION_TEXT.timeOrderWarning)
    return
  }
  const purposeErr = validateDescriptiveText(model.purpose, '预约用途')
  if (purposeErr) {
    message.warning(purposeErr)
    return
  }
  const equipReqErr = validateDescriptiveText(model.equipmentRequirement, '设备需求说明', false)
  if (equipReqErr) {
    message.warning(equipReqErr)
    return
  }
  if (isStudent.value) {
    const advisorErr = validateDescriptiveText(model.advisor, '指导教师姓名')
    if (advisorErr) {
      message.warning(advisorErr)
      return
    }
  }

  const labType = selectedLab.value?.labType ?? 'shared'
  const sourceType = isStudent.value
    ? 'student'
    : labType === 'research'
      ? 'teacher'
      : 'shared'

  await submit({
    labId: model.labId,
    sourceType,
    date: model.date,
    startTime: model.startTime,
    endTime: model.endTime,
    purpose: model.purpose.trim(),
    participants: model.participants,
    advisor: isStudent.value ? model.advisor.trim() : undefined,
    equipmentRequirement: model.equipmentRequirement.trim() || undefined,
  })
}
</script>

<template>
  <div class="space-y-5 max-w-3xl mx-auto">
    <NButton secondary size="small" @click="router.back()">
      <template #icon>
        <NIcon><ArrowBackOutline /></NIcon>
      </template>
      {{ LAB_RESERVATION_TEXT.back }}
    </NButton>

    <div class="nb-card p-6 md:p-8">
      <div class="flex flex-wrap items-start justify-between gap-3 mb-2">
        <div class="flex items-center gap-3">
          <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center">
            <NIcon size="22"><FlaskOutline /></NIcon>
          </div>
          <h2 class="text-xl font-semibold text-nb">{{ LAB_RESERVATION_TEXT.title }}</h2>
        </div>
        <NTag type="primary" size="small" :bordered="false">{{ roleLabel }}</NTag>
      </div>

      <div class="my-6 rounded-xl border border-nb bg-surface-alt/70 px-4 py-3.5">
        <p class="text-xs font-semibold text-nb-secondary mb-2">{{ LAB_RESERVATION_TEXT.identityTitle }}</p>
        <div class="grid gap-2 sm:grid-cols-2 text-sm text-nb">
          <p><span class="text-nb-secondary">{{ LAB_RESERVATION_TEXT.name }}：</span><span class="font-medium">{{ authStore.user?.realName || LAB_RESERVATION_TEXT.notSet }}</span></p>
          <p>
            <span class="text-nb-secondary">{{ isStudent ? LAB_RESERVATION_TEXT.studentNo : LAB_RESERVATION_TEXT.employeeNo }}：</span>
            <span class="font-medium tabular-nums">{{ identityNo }}</span>
          </p>
          <p v-if="isStudent">
            <span class="text-nb-secondary">{{ LAB_RESERVATION_TEXT.grade }}：</span>
            <span class="font-medium">{{ gradeLabel }}</span>
            <NTag
              v-if="authStore.user?.bookingPermission !== undefined"
              :type="authStore.user.bookingPermission ? 'success' : 'warning'"
              size="tiny"
              class="ml-2"
            >
              {{ authStore.user.bookingPermission ? '已获预约许可' : '未获预约许可' }}
            </NTag>
          </p>
          <p><span class="text-nb-secondary">{{ LAB_RESERVATION_TEXT.department }}：</span><span class="font-medium">{{ authStore.user?.department || LAB_RESERVATION_TEXT.notSet }}</span></p>
        </div>
      </div>

      <NAlert v-if="isStudent && !studentEligible" type="warning" :bordered="false" class="mb-5">
        当前账号为「{{ gradeLabel }}」，根据实验室管理规定，仅大三、大四及硕士/博士研究生可申请实验室预约；大一、大二同学可浏览实验室环境并在发现设备异常时提交故障报修。
      </NAlert>

      <NForm ref="formRef" :model="model" :rules="rules" label-placement="top">
        <NFormItem label="按设备或软件快速筛选实验室（可选）">
          <NInput
            v-model:value="resourceFilter"
            clearable
            placeholder="输入所需设备或软件关键词（如 示波器、激光干涉仪、Wind、PyTorch）..."
          />
        </NFormItem>

        <NFormItem path="labId" :label="LAB_RESERVATION_TEXT.labLabel">
          <div class="w-full space-y-2">
            <NSelect
              :value="model.labId"
              :options="labOptions"
              :loading="loadingLabs"
              :placeholder="labs.length ? LAB_RESERVATION_TEXT.labPlaceholder : LAB_RESERVATION_TEXT.labEmpty"
              filterable
              @update:value="handleLabChange"
            />
            <div
              v-if="selectedLab && selectedLabEquipments.length"
              class="rounded-lg border border-nb bg-surface-alt/50 px-3 py-2.5 text-xs space-y-2"
            >
              <div class="flex items-center gap-2 flex-wrap">
                <span class="font-medium text-nb">实验室设备状态：</span>
                <span class="px-2 py-0.5 rounded-full bg-surface text-nb-secondary tabular-nums">
                  共 {{ selectedLabEquipmentStats.total }} 台
                </span>
                <span class="px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300 tabular-nums">
                  空闲可用 {{ selectedLabEquipmentStats.available }} 台
                </span>
                <span
                  v-if="selectedLabEquipmentStats.maintenance > 0"
                  class="px-2 py-0.5 rounded-full bg-rose-50 text-rose-700 dark:bg-rose-500/15 dark:text-rose-300 tabular-nums"
                >
                  故障维护 {{ selectedLabEquipmentStats.maintenance }} 台
                </span>
                <span
                  v-if="selectedLabEquipmentStats.inUse > 0"
                  class="px-2 py-0.5 rounded-full bg-sky-50 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300 tabular-nums"
                >
                  使用中 {{ selectedLabEquipmentStats.inUse }} 台
                </span>
              </div>
              <div class="flex flex-wrap gap-1.5">
                <NTag
                  v-for="eq in selectedLabEquipments"
                  :key="eq.id"
                  size="small"
                  :type="eq.status === 'available' ? 'success' : eq.status === 'maintenance' ? 'error' : 'info'"
                  :bordered="false"
                >
                  {{ eq.name }} [{{ eq.serialNumber }}]（{{ eq.status === 'available' ? '空闲可用' : eq.status === 'maintenance' ? '故障维护' : '使用中' }}）
                </NTag>
              </div>
            </div>
            <p class="text-xs text-nb-muted">
              {{ isStudent ? LAB_RESERVATION_TEXT.labHintStudent : LAB_RESERVATION_TEXT.labHintTeacher }}
            </p>
          </div>
        </NFormItem>

        <div class="grid gap-4 sm:grid-cols-2">
          <NFormItem path="date" :label="LAB_RESERVATION_TEXT.dateLabel">
            <NDatePicker
              v-model:formatted-value="model.date"
              type="date"
              value-format="yyyy-MM-dd"
              :placeholder="LAB_RESERVATION_TEXT.datePlaceholder"
              :is-date-disabled="isDateDisabled"
              class="w-full"
            />
          </NFormItem>
          <NFormItem path="participants" :label="LAB_RESERVATION_TEXT.participantsLabel">
            <NInputNumber
              v-model:value="model.participants"
              :min="1"
              :max="maxParticipants"
              class="w-full"
            >
              <template #suffix>{{ LAB_RESERVATION_TEXT.capacitySuffix }}</template>
            </NInputNumber>
          </NFormItem>
        </div>

        <div
          v-if="model.labId && model.date"
          class="mb-4 rounded-xl border border-nb bg-surface-alt/60 px-4 py-3 text-xs space-y-2"
        >
          <div class="flex items-center justify-between gap-2 flex-wrap">
            <span class="font-semibold text-nb">
              当日场地占用情况（{{ selectedLab?.name }} · {{ model.date }}）
            </span>
            <span v-if="selectedLab" class="text-nb-muted tabular-nums">
              开放时段 {{ selectedLab.openTime }} - {{ selectedLab.closeTime }}
            </span>
          </div>
          <p v-if="loadingDaySchedule" class="text-nb-muted">正在查询当日占用排期...</p>
          <div v-else-if="daySchedule.length" class="flex flex-wrap gap-2">
            <span
              v-for="(item, idx) in daySchedule"
              :key="idx"
              class="inline-flex items-center gap-1.5 rounded-md border border-nb bg-surface px-2.5 py-1 tabular-nums"
            >
              <span
                class="px-1.5 py-0.5 rounded font-medium"
                :class="item.type === 'closure'
                  ? 'bg-rose-50 text-rose-600 dark:bg-rose-500/15'
                  : item.sourceType === 'teaching'
                    ? 'bg-indigo-50 text-indigo-600 dark:bg-indigo-500/15 dark:text-indigo-300'
                    : item.sourceType === 'external'
                      ? 'bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300'
                      : 'bg-teal-50 text-primary dark:bg-teal-500/15'"
              >
                {{
                  item.type === 'closure'
                    ? '场地封闭'
                    : RESERVATION_SOURCE_LABELS[(item.sourceType ?? 'shared') as keyof typeof RESERVATION_SOURCE_LABELS] ?? '已预约'
                }}
              </span>
              <span class="text-nb font-medium">
                {{ String(item.startAt).slice(11, 16) }} ~ {{ String(item.endAt).slice(11, 16) }}
              </span>
            </span>
          </div>
          <p v-else class="text-emerald-700 dark:text-emerald-300 font-medium">
            当日全天空闲，开放时段内任意时间均可预约。
          </p>
        </div>

        <NFormItem :label="LAB_RESERVATION_TEXT.timeLabel">
          <div class="w-full space-y-2">
            <div class="grid grid-cols-2 gap-3">
              <NTimePicker
                v-model:formatted-value="model.startTime"
                value-format="HH:mm"
                format="HH:mm"
                :minutes="[0, 15, 30, 45]"
                :placeholder="LAB_RESERVATION_TEXT.startPlaceholder"
                class="w-full"
              />
              <NTimePicker
                v-model:formatted-value="model.endTime"
                value-format="HH:mm"
                format="HH:mm"
                :minutes="[0, 15, 30, 45]"
                :placeholder="LAB_RESERVATION_TEXT.endPlaceholder"
                class="w-full"
              />
            </div>
            <div
              v-if="availability && !checkingAvailability"
              class="inline-flex items-center gap-1.5 text-xs px-2.5 py-1 rounded-md"
              :class="availability.available
                ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300'
                : 'bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300'"
            >
              <NIcon :size="14">
                <CheckmarkCircleOutline v-if="availability.available" />
                <WarningOutline v-else />
              </NIcon>
              <span>场地检测：{{ availability.reason }}</span>
            </div>
          </div>
        </NFormItem>

        <NFormItem path="purpose" :label="LAB_RESERVATION_TEXT.purposeLabel">
          <NInput
            v-model:value="model.purpose"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-count
            :placeholder="LAB_RESERVATION_TEXT.purposePlaceholder"
          />
        </NFormItem>

        <NFormItem :label="LAB_RESERVATION_TEXT.equipmentRequirementLabel">
          <NInput
            v-model:value="model.equipmentRequirement"
            type="textarea"
            :rows="2"
            maxlength="500"
            :placeholder="LAB_RESERVATION_TEXT.equipmentRequirementPlaceholder"
          />
        </NFormItem>

        <NFormItem v-if="isStudent" path="advisor" :label="LAB_RESERVATION_TEXT.advisorLabel">
          <div class="w-full">
            <NInput v-model:value="model.advisor" maxlength="100" :placeholder="LAB_RESERVATION_TEXT.advisorPlaceholder" />
            <p class="mt-1.5 text-xs text-nb-muted">{{ LAB_RESERVATION_TEXT.advisorHint }}</p>
          </div>
        </NFormItem>

        <NAlert type="info" :bordered="false" class="mb-6">
          {{ LAB_RESERVATION_TEXT.approvalHint }}
        </NAlert>

        <div class="flex flex-wrap gap-3 justify-end">
          <NButton @click="router.back()">
            {{ LAB_RESERVATION_TEXT.cancelButton }}
          </NButton>
          <NButton type="primary" :loading="submitting" :disabled="!studentEligible" @click="handleSubmit">
            {{ LAB_RESERVATION_TEXT.submitButton }}
          </NButton>
        </div>
      </NForm>
    </div>
  </div>
</template>
