<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  NModal,
  NResult,
  NSelect,
  NSwitch,
  useDialog,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import {
  AddOutline,
  CheckmarkCircleOutline,
  CloseCircleOutline,
  CreateOutline,
  PeopleOutline,
  PersonOutline,
  SchoolOutline,
  SearchOutline,
  SettingsOutline,
  ShieldCheckmarkOutline,
  TrashOutline,
} from '@vicons/ionicons5'
import { refDebounced } from '@vueuse/core'
import { createRule, deleteRule, getRuleList, toggleRule, updateRule } from '@/api/modules/rules'
import type { ReservationRule, RuleCreateParams } from '@/api/types/rules'
import { useOverlayScrollLock } from '@/composables/useOverlayScrollLock'
import { useScrollAnimation } from '@/composables/useScrollAnimation'
import type { RuleTargetRole } from '@/constants/rules'
import {
  createDefaultRuleCreateParams,
  RULE_TARGET_ROLE_LABELS,
  RULE_TARGET_ROLE_OPTIONS,
} from '@/constants/rules'
import { RULES_MANAGE_TEXT } from '@/constants/rules-manage'

const message = useMessage()
const dialog = useDialog()
const queryClient = useQueryClient()
useScrollAnimation()

const { data: rulesData, isLoading: loading, isError } = useQuery({
  queryKey: ['rules', 'list'],
  queryFn: () => getRuleList({ page: 1, size: 100 }).then((r) => r.data.data),
})
const allRules = computed(() => rulesData.value?.records ?? [])

const searchKeyword = ref('')
const debouncedKeyword = refDebounced(searchKeyword, 300)

const roleFilter = ref<RuleTargetRole | null>(null)
const statusFilter = ref<boolean | null>(null)

const filteredRules = computed(() => {
  let result = allRules.value
  if (debouncedKeyword.value) {
    const kw = debouncedKeyword.value.toLowerCase()
    result = result.filter((r) => r.name.toLowerCase().includes(kw))
  }
  if (roleFilter.value !== null) {
    result = result.filter((r) => r.targetRole === roleFilter.value)
  }
  if (statusFilter.value !== null) {
    result = result.filter((r) => r.enabled === statusFilter.value)
  }
  return result
})

const hasActiveFilters = computed(
  () => roleFilter.value !== null || statusFilter.value !== null || debouncedKeyword.value,
)

const totalCount = computed(() => allRules.value.length)
const enabledCount = computed(() => allRules.value.filter((r) => r.enabled).length)
const disabledCount = computed(() => allRules.value.filter((r) => !r.enabled).length)
const avgCreditScore = computed(() => {
  if (!allRules.value.length) return 0
  const sum = allRules.value.reduce((acc, r) => acc + r.minCreditScore, 0)
  return Math.round(sum / allRules.value.length)
})

const roleFilters: { value: RuleTargetRole | null; label: string; icon: typeof PeopleOutline }[] = [
  { value: null, label: RULES_MANAGE_TEXT.filter.allRoles, icon: PeopleOutline },
  { value: 'all', label: RULE_TARGET_ROLE_LABELS.all, icon: PeopleOutline },
  { value: 'teacher', label: RULE_TARGET_ROLE_LABELS.teacher, icon: SchoolOutline },
  { value: 'student', label: RULE_TARGET_ROLE_LABELS.student, icon: PersonOutline },
]

function getRoleFilterCount(value: RuleTargetRole | null): number {
  if (value === null) return allRules.value.length
  return allRules.value.filter((r) => r.targetRole === value).length
}

const roleBadgeConfig: Record<RuleTargetRole, string> = {
  all: 'bg-teal-50 text-primary dark:bg-teal-500/15',
  teacher: 'bg-sky-50 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300',
  student: 'bg-indigo-50 text-indigo-700 dark:bg-indigo-500/15 dark:text-indigo-300',
}

function getCreditColor(score: number): string {
  if (score >= 80) return 'bg-emerald-500'
  if (score >= 60) return 'bg-amber-500'
  return 'bg-rose-500'
}

const showModal = ref(false)
const editingRule = ref<ReservationRule | null>(null)
const formRef = ref<FormInst | null>(null)
const saving = ref(false)
const model = ref<RuleCreateParams>(createDefaultRuleCreateParams())
const { lock: lockOverlayScroll, unlock: unlockOverlayScroll } = useOverlayScrollLock('rules-manage-modal')

watch(showModal, (visible) => {
  if (visible) {
    lockOverlayScroll()
    return
  }
  unlockOverlayScroll()
})

const formRules: FormRules = {
  name: { required: true, message: RULES_MANAGE_TEXT.form.validation.nameRequired, trigger: 'blur' },
}

const roleOptions = RULE_TARGET_ROLE_OPTIONS

function openCreate() {
  editingRule.value = null
  model.value = createDefaultRuleCreateParams()
  showModal.value = true
}

function openEdit(rule: ReservationRule) {
  editingRule.value = rule
  model.value = {
    name: rule.name,
    equipmentId: rule.equipmentId,
    labId: rule.labId,
    targetRole: rule.targetRole,
    maxDuration: rule.maxDuration,
    maxAdvanceDays: rule.maxAdvanceDays,
    minCancelHours: rule.minCancelHours,
    maxActiveReservations: rule.maxActiveReservations,
    priority: rule.priority,
    minCreditScore: rule.minCreditScore,
  }
  showModal.value = true
}

const saveMutation = useMutation({
  mutationFn: (params: { id?: number; data: RuleCreateParams }) =>
    params.id ? updateRule(params.id, params.data) : createRule(params.data),
  onSuccess: () => {
    message.success(editingRule.value ? RULES_MANAGE_TEXT.message.updated : RULES_MANAGE_TEXT.message.created)
    showModal.value = false
    queryClient.invalidateQueries({ queryKey: ['rules'] })
  },
  onError: () => {
    message.error(RULES_MANAGE_TEXT.message.operationFailed)
  },
  onSettled: () => {
    saving.value = false
  },
})

async function handleSave() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  saving.value = true
  saveMutation.mutate({
    id: editingRule.value?.id,
    data: model.value,
  })
}

const toggleMutation = useMutation({
  mutationFn: ({ id, enabled }: { id: number; enabled: boolean }) => toggleRule(id, enabled),
  onSuccess: () => {
    queryClient.invalidateQueries({ queryKey: ['rules'] })
  },
  onError: () => {
    message.error(RULES_MANAGE_TEXT.message.operationFailed)
  },
})

function handleToggle(id: number, enabled: boolean) {
  toggleMutation.mutate({ id, enabled })
}

const deleteMutation = useMutation({
  mutationFn: deleteRule,
  onSuccess: () => {
    message.success(RULES_MANAGE_TEXT.message.deleted)
    queryClient.invalidateQueries({ queryKey: ['rules'] })
  },
  onError: () => {
    message.error(RULES_MANAGE_TEXT.message.deleteFailed)
  },
})

function handleDelete(id: number) {
  dialog.warning({
    title: RULES_MANAGE_TEXT.deleteConfirm.title,
    content: RULES_MANAGE_TEXT.deleteConfirm.content,
    positiveText: RULES_MANAGE_TEXT.deleteConfirm.positiveText,
    negativeText: RULES_MANAGE_TEXT.deleteConfirm.negativeText,
    onPositiveClick: () => {
      deleteMutation.mutate(id)
    },
  })
}
</script>

<template>
  <div class="space-y-6">
    <!-- Header -->
    <div class="nb-card p-6 md:p-7 space-y-4">
      <div class="flex items-center justify-between gap-4 flex-wrap">
        <h1 class="text-xl lg:text-2xl font-semibold tracking-tight text-nb">
          {{ RULES_MANAGE_TEXT.title }}
        </h1>
        <button
          class="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg text-sm font-medium text-white bg-[#0D9488] hover:bg-[#0F766E] transition-colors cursor-pointer"
          @click="openCreate"
        >
          <NIcon :size="18"><AddOutline /></NIcon>
          {{ RULES_MANAGE_TEXT.createButton }}
        </button>
      </div>

      <div class="max-w-md">
        <NInput
          v-model:value="searchKeyword"
          :placeholder="RULES_MANAGE_TEXT.searchPlaceholder"
          clearable
        >
          <template #prefix>
            <NIcon class="text-nb-muted"><SearchOutline /></NIcon>
          </template>
        </NInput>
      </div>
    </div>

    <!-- Stat Cards -->
    <div class="grid grid-cols-2 lg:grid-cols-4 gap-4">
      <div class="nb-card p-5 flex items-start justify-between">
        <div>
          <p class="text-xs font-medium text-nb-secondary">{{ RULES_MANAGE_TEXT.stats.total }}</p>
          <p class="text-2xl font-semibold text-nb mt-1.5 tabular-nums">{{ totalCount }}</p>
        </div>
        <div class="w-10 h-10 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center">
          <NIcon :component="SettingsOutline" :size="20" />
        </div>
      </div>

      <div class="nb-card p-5 flex items-start justify-between">
        <div>
          <p class="text-xs font-medium text-nb-secondary">{{ RULES_MANAGE_TEXT.stats.enabled }}</p>
          <p class="text-2xl font-semibold text-emerald-600 dark:text-emerald-300 mt-1.5 tabular-nums">{{ enabledCount }}</p>
        </div>
        <div class="w-10 h-10 rounded-xl bg-emerald-50 dark:bg-emerald-500/15 text-emerald-600 flex items-center justify-center">
          <NIcon :component="CheckmarkCircleOutline" :size="20" />
        </div>
      </div>

      <div class="nb-card p-5 flex items-start justify-between">
        <div>
          <p class="text-xs font-medium text-nb-secondary">{{ RULES_MANAGE_TEXT.stats.disabled }}</p>
          <p class="text-2xl font-semibold text-nb mt-1.5 tabular-nums">{{ disabledCount }}</p>
        </div>
        <div class="w-10 h-10 rounded-xl bg-amber-50 dark:bg-amber-500/15 text-amber-600 flex items-center justify-center">
          <NIcon :component="CloseCircleOutline" :size="20" />
        </div>
      </div>

      <div class="nb-card p-5 flex items-start justify-between">
        <div>
          <p class="text-xs font-medium text-nb-secondary">{{ RULES_MANAGE_TEXT.stats.avgCredit }}</p>
          <p class="text-2xl font-semibold text-nb mt-1.5 tabular-nums">{{ avgCreditScore }}</p>
        </div>
        <div class="w-10 h-10 rounded-xl bg-indigo-50 dark:bg-indigo-500/15 text-indigo-600 flex items-center justify-center">
          <NIcon :component="ShieldCheckmarkOutline" :size="20" />
        </div>
      </div>
    </div>

    <!-- Filter Chips -->
    <div class="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3">
      <div class="flex items-center gap-2 flex-wrap">
        <button
          v-for="filter in roleFilters"
          :key="String(filter.value)"
          class="px-3.5 py-1.5 rounded-lg text-sm font-medium transition-colors flex items-center gap-1.5 border cursor-pointer"
          :class="
            roleFilter === filter.value
              ? 'bg-[#0D9488] text-white border-[#0D9488]'
              : 'bg-surface text-nb-secondary border-nb hover:text-nb hover:border-teal-500/40'
          "
          @click="roleFilter = filter.value"
        >
          <NIcon :size="15"><component :is="filter.icon" /></NIcon>
          {{ filter.label }}
          <span
            class="ml-0.5 px-1.5 py-0.5 rounded-full text-xs tabular-nums"
            :class="roleFilter === filter.value ? 'bg-white/20 text-white' : 'bg-surface-alt text-nb-secondary'"
          >
            {{ getRoleFilterCount(filter.value) }}
          </span>
        </button>
      </div>

      <div class="flex items-center gap-1.5">
        <button
          class="px-3 py-1.5 rounded-lg text-sm font-medium border transition-colors cursor-pointer"
          :class="statusFilter === null ? 'bg-[#0D9488] text-white border-[#0D9488]' : 'bg-surface text-nb-secondary border-nb hover:text-nb'"
          @click="statusFilter = null"
        >
          {{ RULES_MANAGE_TEXT.filter.allStatus }}
        </button>
        <button
          class="px-3 py-1.5 rounded-lg text-sm font-medium border transition-colors cursor-pointer"
          :class="statusFilter === true ? 'bg-emerald-600 text-white border-emerald-600' : 'bg-surface text-nb-secondary border-nb hover:text-nb'"
          @click="statusFilter = true"
        >
          {{ RULES_MANAGE_TEXT.filter.enabled }}
        </button>
        <button
          class="px-3 py-1.5 rounded-lg text-sm font-medium border transition-colors cursor-pointer"
          :class="statusFilter === false ? 'bg-slate-600 text-white border-slate-600' : 'bg-surface text-nb-secondary border-nb hover:text-nb'"
          @click="statusFilter = false"
        >
          {{ RULES_MANAGE_TEXT.filter.disabled }}
        </button>
      </div>
    </div>

    <div class="text-xs text-nb-muted">
      {{ RULES_MANAGE_TEXT.summary.totalPrefix }}
      <strong class="text-nb tabular-nums">{{ filteredRules.length }}</strong>
      {{ RULES_MANAGE_TEXT.summary.totalSuffix }}
    </div>

    <NResult
      v-if="isError"
      status="error"
      :title="RULES_MANAGE_TEXT.result.loadFailedTitle"
      :description="RULES_MANAGE_TEXT.result.loadFailedDescription"
    />

    <!-- Rule Cards Grid -->
    <TransitionGroup
      v-else-if="filteredRules.length"
      name="grid-item"
      tag="div"
      class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5"
    >
      <div
        v-for="rule in filteredRules"
        :key="rule.id"
        data-e2e="hover-card"
        class="nb-card p-5 flex flex-col justify-between"
      >
        <div>
          <div class="flex items-center justify-between mb-3">
            <span
              class="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium"
              :class="roleBadgeConfig[rule.targetRole]"
            >
              <NIcon :size="12">
                <component :is="rule.targetRole === 'teacher' ? SchoolOutline : rule.targetRole === 'student' ? PersonOutline : PeopleOutline" />
              </NIcon>
              {{ RULE_TARGET_ROLE_LABELS[rule.targetRole] }}
            </span>
            <NSwitch :value="rule.enabled" @update:value="(v: boolean) => handleToggle(rule.id, v)" />
          </div>

          <p class="text-base font-semibold text-nb truncate mb-1.5">{{ rule.name }}</p>

          <div class="flex items-center gap-2 mb-4 text-xs">
            <span class="w-2 h-2 rounded-full" :class="rule.enabled ? 'bg-emerald-500' : 'bg-slate-400'" />
            <span :class="rule.enabled ? 'text-emerald-600 dark:text-emerald-300 font-medium' : 'text-nb-muted'">
              {{ rule.enabled ? RULES_MANAGE_TEXT.card.enabled : RULES_MANAGE_TEXT.card.disabled }}
            </span>
            <span class="text-nb-muted">·</span>
            <span class="text-nb-secondary tabular-nums">{{ RULES_MANAGE_TEXT.card.priority }} {{ rule.priority }}</span>
          </div>

          <div class="grid grid-cols-2 gap-2.5 mb-4">
            <div class="bg-surface-alt/70 rounded-lg p-2.5">
              <p class="text-[11px] text-nb-muted mb-0.5">{{ RULES_MANAGE_TEXT.card.maxDuration }}</p>
              <p class="text-sm font-semibold text-nb tabular-nums">{{ rule.maxDuration }} {{ RULES_MANAGE_TEXT.card.hourUnit }}</p>
            </div>
            <div class="bg-surface-alt/70 rounded-lg p-2.5">
              <p class="text-[11px] text-nb-muted mb-0.5">{{ RULES_MANAGE_TEXT.card.maxAdvanceDays }}</p>
              <p class="text-sm font-semibold text-nb tabular-nums">{{ rule.maxAdvanceDays }} {{ RULES_MANAGE_TEXT.card.dayUnit }}</p>
            </div>
            <div class="bg-surface-alt/70 rounded-lg p-2.5">
              <p class="text-[11px] text-nb-muted mb-0.5">{{ RULES_MANAGE_TEXT.card.minCancelHours }}</p>
              <p class="text-sm font-semibold text-nb tabular-nums">{{ rule.minCancelHours }} {{ RULES_MANAGE_TEXT.card.hourUnit }}</p>
            </div>
            <div class="bg-surface-alt/70 rounded-lg p-2.5">
              <p class="text-[11px] text-nb-muted mb-0.5">{{ RULES_MANAGE_TEXT.card.maxActiveReservations }}</p>
              <p class="text-sm font-semibold text-nb tabular-nums">{{ rule.maxActiveReservations }} {{ RULES_MANAGE_TEXT.card.countUnit }}</p>
            </div>
          </div>

          <div class="mb-4">
            <div class="flex items-center justify-between mb-1.5 text-xs">
              <span class="text-nb-muted">{{ RULES_MANAGE_TEXT.card.minCreditScore }}</span>
              <span class="font-semibold text-nb tabular-nums">{{ rule.minCreditScore }}</span>
            </div>
            <div class="h-2 rounded-full w-full bg-surface-alt overflow-hidden">
              <div
                class="h-full rounded-full transition-all duration-500"
                :class="getCreditColor(rule.minCreditScore)"
                :style="{ width: `${Math.min(rule.minCreditScore, 100)}%` }"
              />
            </div>
          </div>
        </div>

        <div class="pt-3 border-t border-nb flex gap-2.5">
          <button
            class="flex-1 flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg text-xs font-medium bg-surface-alt hover:bg-teal-50 hover:text-primary dark:hover:bg-teal-500/15 text-nb transition-colors cursor-pointer"
            @click="openEdit(rule)"
          >
            <NIcon :size="14"><CreateOutline /></NIcon>
            {{ RULES_MANAGE_TEXT.card.edit }}
          </button>
          <button
            class="flex-1 flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg text-xs font-medium bg-rose-50 hover:bg-rose-100 text-rose-600 dark:bg-rose-500/15 dark:text-rose-300 transition-colors cursor-pointer"
            @click="handleDelete(rule.id)"
          >
            <NIcon :size="14"><TrashOutline /></NIcon>
            {{ RULES_MANAGE_TEXT.card.delete }}
          </button>
        </div>
      </div>
    </TransitionGroup>

    <!-- Empty State -->
    <div v-else-if="!loading" class="nb-card py-16 flex flex-col items-center">
      <div class="w-14 h-14 rounded-2xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
        <NIcon :size="28"><SettingsOutline /></NIcon>
      </div>
      <p class="text-sm font-medium text-nb mb-1">{{ RULES_MANAGE_TEXT.result.emptyRules }}</p>
      <p class="text-xs text-nb-muted mb-4">
        {{ hasActiveFilters ? RULES_MANAGE_TEXT.result.emptyFilteredRules : RULES_MANAGE_TEXT.result.emptyDescription }}
      </p>
      <button
        v-if="!hasActiveFilters"
        class="px-5 py-2 rounded-lg text-sm font-medium text-white bg-[#0D9488] hover:bg-[#0F766E] transition-colors cursor-pointer"
        @click="openCreate"
      >
        {{ RULES_MANAGE_TEXT.result.emptyActionButton }}
      </button>
    </div>

    <!-- Form Modal -->
    <NModal
      v-model:show="showModal"
      preset="card"
      :title="editingRule ? RULES_MANAGE_TEXT.form.modalTitleEdit : RULES_MANAGE_TEXT.form.modalTitleCreate"
      class="!w-[620px] !max-w-[92vw]"
    >
      <NForm ref="formRef" :model="model" :rules="formRules" label-placement="top">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5 gap-y-1">
          <NFormItem path="name" :label="RULES_MANAGE_TEXT.form.fields.name" class="sm:col-span-2">
            <NInput v-model:value="model.name" :placeholder="RULES_MANAGE_TEXT.form.fields.namePlaceholder" />
          </NFormItem>
          <NFormItem :label="RULES_MANAGE_TEXT.form.fields.targetRole" class="sm:col-span-2">
            <NSelect v-model:value="model.targetRole" :options="roleOptions" />
          </NFormItem>
        </div>

        <p class="text-xs font-semibold text-nb-secondary mt-3 mb-3 border-b border-nb pb-1.5">
          {{ RULES_MANAGE_TEXT.form.sectionTime }}
        </p>
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5 gap-y-1">
          <NFormItem :label="RULES_MANAGE_TEXT.form.fields.maxDuration">
            <NInputNumber v-model:value="model.maxDuration" :min="1" class="w-full">
              <template #suffix>{{ RULES_MANAGE_TEXT.card.hourUnit }}</template>
            </NInputNumber>
          </NFormItem>
          <NFormItem :label="RULES_MANAGE_TEXT.form.fields.maxAdvanceDays">
            <NInputNumber v-model:value="model.maxAdvanceDays" :min="1" class="w-full">
              <template #suffix>{{ RULES_MANAGE_TEXT.card.dayUnit }}</template>
            </NInputNumber>
          </NFormItem>
          <NFormItem :label="RULES_MANAGE_TEXT.form.fields.minCancelHours">
            <NInputNumber v-model:value="model.minCancelHours" :min="0" class="w-full">
              <template #suffix>{{ RULES_MANAGE_TEXT.card.hourUnit }}</template>
            </NInputNumber>
          </NFormItem>
          <NFormItem :label="RULES_MANAGE_TEXT.form.fields.maxActiveReservations">
            <NInputNumber v-model:value="model.maxActiveReservations" :min="1" class="w-full" />
          </NFormItem>
        </div>

        <p class="text-xs font-semibold text-nb-secondary mt-3 mb-3 border-b border-nb pb-1.5">
          {{ RULES_MANAGE_TEXT.form.sectionAccess }}
        </p>
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5 gap-y-1">
          <NFormItem :label="RULES_MANAGE_TEXT.form.fields.priority">
            <NInputNumber v-model:value="model.priority" :min="0" class="w-full" />
          </NFormItem>
          <NFormItem :label="RULES_MANAGE_TEXT.form.fields.minCreditScore">
            <NInputNumber v-model:value="model.minCreditScore" :min="0" class="w-full" />
          </NFormItem>
        </div>
      </NForm>

      <template #footer>
        <div class="flex gap-2.5 justify-end">
          <button
            class="px-4 py-2 rounded-lg text-sm font-medium text-nb bg-surface border border-nb hover:bg-surface-alt transition-colors cursor-pointer"
            @click="showModal = false"
          >
            {{ RULES_MANAGE_TEXT.form.actions.cancel }}
          </button>
          <button
            class="px-4 py-2 rounded-lg text-sm font-medium text-white bg-[#0D9488] hover:bg-[#0F766E] transition-colors cursor-pointer"
            :disabled="saving"
            @click="handleSave"
          >
            {{ saving ? '...' : RULES_MANAGE_TEXT.form.actions.save }}
          </button>
        </div>
      </template>
    </NModal>
  </div>
</template>
