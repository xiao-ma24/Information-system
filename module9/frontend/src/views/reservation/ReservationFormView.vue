<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  NButton,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import { ArrowBackOutline } from '@vicons/ionicons5'
import { useRoute, useRouter } from 'vue-router'
import { useReservation } from '@/composables/useReservation'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import { RESERVATION_FORM_TEXT } from '@/constants/reservation'
import { useAuthStore } from '@/stores/auth'

useScrollAnimation()

const route = useRoute()
const router = useRouter()
const message = useMessage()
const authStore = useAuthStore()
const { submit, submitting } = useReservation()
const formRef = ref<FormInst | null>(null)

const isStudent = computed(() => authStore.user?.role === 'student')

const model = reactive({
  equipmentId: null as number | null,
  date: '',
  startTime: '',
  endTime: '',
  purpose: '',
  participants: 1,
  advisor: '',
  remark: '',
})

const rules = computed<FormRules>(() => {
  const base: FormRules = {
    purpose: { required: true, message: RESERVATION_FORM_TEXT.purposeRequired, trigger: 'blur' },
    participants: { required: true, type: 'number', min: 1, message: RESERVATION_FORM_TEXT.participantsRequired, trigger: 'blur' },
  }
  if (isStudent.value) {
    base.advisor = { required: true, message: RESERVATION_FORM_TEXT.advisorRequired, trigger: 'blur' }
  }
  return base
})

const selectedPeriod = computed(() =>
  model.date && model.startTime && model.endTime
    ? `${model.date} ${model.startTime} - ${model.endTime}`
    : RESERVATION_FORM_TEXT.noSelectedPeriod,
)

const canSubmit = computed(() => !!model.equipmentId && !!model.date && !!model.startTime && !!model.endTime)

onMounted(() => {
  const eqId = Number(route.query.equipmentId)
  model.equipmentId = Number.isFinite(eqId) && eqId > 0 ? eqId : null
  model.date = typeof route.query.date === 'string' ? route.query.date : ''
  model.startTime = typeof route.query.startTime === 'string' ? route.query.startTime : ''
  model.endTime = typeof route.query.endTime === 'string' ? route.query.endTime : ''
})

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  if (!model.equipmentId || !model.date || !model.startTime || !model.endTime) {
    message.warning(RESERVATION_FORM_TEXT.missingParamsWarning)
    return
  }
  const payload = {
    equipmentId: model.equipmentId,
    date: model.date,
    startTime: model.startTime,
    endTime: model.endTime,
    purpose: model.purpose,
    participants: model.participants,
    remark: model.remark || undefined,
    ...(isStudent.value && model.advisor.trim() ? { advisor: model.advisor.trim() } : {}),
  }
  await submit(payload)
}
</script>

<template>
  <div class="space-y-4 max-w-2xl mx-auto">
    <button
      class="inline-flex items-center gap-1.5 text-sm font-medium text-nb-secondary hover:text-primary bg-surface border border-nb px-3.5 py-1.5 rounded-lg transition-colors cursor-pointer"
      @click="router.back()"
    >
      <NIcon size="16"><ArrowBackOutline /></NIcon>
      {{ RESERVATION_FORM_TEXT.back }}
    </button>

    <div class="nb-card p-6 md:p-8">
      <h2 class="text-xl font-semibold text-nb mb-5">{{ RESERVATION_FORM_TEXT.cardTitle }}</h2>

      <div class="mb-6 rounded-xl border border-teal-200 dark:border-teal-500/30 bg-teal-50/70 dark:bg-teal-500/10 px-4 py-3 text-center">
        <p class="text-xs font-medium text-nb-secondary">{{ RESERVATION_FORM_TEXT.selectedSlotLabel }}</p>
        <p class="text-base font-semibold text-primary tabular-nums mt-0.5">{{ selectedPeriod }}</p>
      </div>

      <NForm ref="formRef" :model="model" :rules="rules" label-placement="top">
        <NFormItem path="purpose" :label="RESERVATION_FORM_TEXT.purposeLabel">
          <NInput v-model:value="model.purpose" type="textarea" :rows="3" :placeholder="RESERVATION_FORM_TEXT.purposePlaceholder" />
        </NFormItem>
        <NFormItem path="participants" :label="RESERVATION_FORM_TEXT.participantsLabel">
          <NInputNumber v-model:value="model.participants" :min="1" :max="50" class="w-full" />
        </NFormItem>
        <NFormItem v-if="isStudent" path="advisor" :label="RESERVATION_FORM_TEXT.advisorLabel">
          <NInput v-model:value="model.advisor" :placeholder="RESERVATION_FORM_TEXT.advisorPlaceholder" />
        </NFormItem>
        <NFormItem path="remark" :label="RESERVATION_FORM_TEXT.remarkLabel">
          <NInput v-model:value="model.remark" type="textarea" :rows="2" :placeholder="RESERVATION_FORM_TEXT.remarkPlaceholder" />
        </NFormItem>
        <div class="flex gap-3 justify-end pt-2">
          <NButton @click="router.back()">
            {{ RESERVATION_FORM_TEXT.cancelButton }}
          </NButton>
          <NButton
            type="primary"
            :disabled="!canSubmit || submitting"
            :loading="submitting"
            @click="handleSubmit"
          >
            {{ RESERVATION_FORM_TEXT.submitButton }}
          </NButton>
        </div>
      </NForm>
    </div>
  </div>
</template>
