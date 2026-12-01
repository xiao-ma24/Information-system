<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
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
  NTimePicker,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import { ArrowBackOutline, SaveOutline } from '@vicons/ionicons5'
import { useRouter } from 'vue-router'
import { useMutation, useQuery } from '@tanstack/vue-query'
import { getEquipmentList } from '@/api/modules/equipment'
import { getLabList } from '@/api/modules/lab'
import { createRental } from '@/api/modules/rental'
import type { Equipment } from '@/api/types/equipment'
import type { Lab } from '@/api/types/lab'
import { RENTAL_TEXT } from '@/constants/rental'

const router = useRouter()
const message = useMessage()
const formRef = ref<FormInst | null>(null)

const model = reactive({
  externalOrg: '',
  contactName: '',
  contactPhone: '',
  contractNo: '',
  amount: null as number | null,
  labId: null as number | null,
  equipmentId: null as number | null,
  date: null as string | null,
  startTime: null as string | null,
  endTime: null as string | null,
  purpose: '',
  participants: 2,
  remark: '',
})

const rules: FormRules = {
  externalOrg: { required: true, message: '请输入校外机构名称', trigger: ['blur', 'input'] },
  contactName: { required: true, message: '请输入联系人', trigger: ['blur', 'input'] },
  contactPhone: { required: true, message: '请输入联系电话', trigger: ['blur', 'input'] },
  contractNo: { required: true, message: '请输入合同号', trigger: ['blur', 'input'] },
  amount: { required: true, type: 'number', message: '请输入合同金额', trigger: ['blur', 'change'] },
  labId: { required: true, type: 'number', message: '请选择使用实验室', trigger: ['blur', 'change'] },
  date: { required: true, message: '请选择使用日期', trigger: ['blur', 'change'] },
  startTime: { required: true, message: '请选择开始时间', trigger: ['blur', 'change'] },
  endTime: { required: true, message: '请选择结束时间', trigger: ['blur', 'change'] },
  purpose: { required: true, message: '请输入使用目的', trigger: ['blur', 'input'] },
  participants: { required: true, type: 'number', min: 1, message: '参与人数至少为 1', trigger: ['blur', 'change'] },
}

const { data: labData } = useQuery({
  queryKey: ['labs', 'rental-options'],
  queryFn: () => getLabList({ page: 1, size: 100 }).then((r) => r.data.data),
})

const labOptions = computed(() =>
  (labData.value?.records ?? [])
    .filter((lab: Lab) => lab.status === 'open' && (lab.labType ?? 'shared') === 'shared')
    .map((lab: Lab) => ({
      label: `${lab.name}（${lab.building}${lab.roomNumber} · 容量 ${lab.capacity}人 · ${lab.openTime}-${lab.closeTime}）`,
      value: lab.id,
    })),
)

const selectedLabId = computed(() => model.labId)

const { data: equipData } = useQuery({
  queryKey: ['equipment', 'rental-options', selectedLabId],
  queryFn: () =>
    getEquipmentList({
      labId: selectedLabId.value ?? undefined,
      status: 'available',
      page: 1,
      size: 100,
    }).then((r) => r.data.data),
  enabled: computed(() => !!selectedLabId.value),
})

const equipmentOptions = computed(() =>
  (equipData.value?.records ?? []).map((eq: Equipment) => ({
    label: `${eq.name}（${eq.model} · ${eq.serialNumber}）`,
    value: eq.id,
  })),
)

const { mutateAsync: doCreate, isPending: submitting } = useMutation({
  mutationFn: createRental,
})

function handleLabChange(val: number) {
  model.labId = val
  model.equipmentId = null
}

function isDateDisabled(timestamp: number) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return timestamp < today.getTime()
}

function validateTimeRange() {
  if (model.startTime && model.endTime && model.startTime >= model.endTime) {
    message.warning('开始时间必须早于结束时间')
    return false
  }
  return true
}

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }

  if (!model.labId || !model.date || !model.startTime || !model.endTime || model.amount === null) {
    message.warning('请完整填写场地与合同信息')
    return
  }
  if (!validateTimeRange()) return

  try {
    const res = await doCreate({
      externalOrg: model.externalOrg.trim(),
      contactName: model.contactName.trim(),
      contactPhone: model.contactPhone.trim(),
      contractNo: model.contractNo.trim(),
      amount: model.amount,
      labId: model.labId,
      equipmentId: model.equipmentId ?? undefined,
      date: model.date,
      startTime: model.startTime,
      endTime: model.endTime,
      purpose: model.purpose.trim(),
      participants: model.participants,
      remark: model.remark.trim() || undefined,
    })
    message.success(RENTAL_TEXT.form.createSuccess)
    router.replace(`/admin/rentals/${res.data.data.id}`)
  } catch (error) {
    message.error(error instanceof Error ? error.message : RENTAL_TEXT.form.createFailed)
  }
}
</script>

<template>
  <div class="max-w-4xl mx-auto space-y-4">
    <NButton secondary size="small" @click="router.push('/admin/rentals')">
      <template #icon>
        <NIcon><ArrowBackOutline /></NIcon>
      </template>
      {{ RENTAL_TEXT.form.back }}
    </NButton>

    <div class="nb-card p-6 md:p-8">
      <h2 class="text-xl font-semibold text-nb mb-2">{{ RENTAL_TEXT.form.title }}</h2>
      <NAlert type="info" :bordered="false" class="mb-6">
        提交后自动创建校外合作（external）场地预约并进入待审批；审批通过且完成费用核销后，可在使用时段内办理设备交接。
      </NAlert>

      <NForm ref="formRef" :model="model" :rules="rules" label-placement="top">
        <div class="mb-2 pb-1.5 border-b border-nb text-sm font-semibold text-nb">
          {{ RENTAL_TEXT.form.sectionOrg }}
        </div>
        <div class="grid grid-cols-1 md:grid-cols-2 gap-x-4 mt-4">
          <NFormItem path="externalOrg" :label="RENTAL_TEXT.form.externalOrg">
            <NInput v-model:value="model.externalOrg" maxlength="100" placeholder="例如：华科智联科技有限公司" />
          </NFormItem>
          <NFormItem path="contractNo" :label="RENTAL_TEXT.form.contractNo">
            <NInput v-model:value="model.contractNo" maxlength="50" placeholder="例如：HT-2026-008" />
          </NFormItem>
          <NFormItem path="contactName" :label="RENTAL_TEXT.form.contactName">
            <NInput v-model:value="model.contactName" maxlength="50" placeholder="校外单位联系人姓名" />
          </NFormItem>
          <NFormItem path="contactPhone" :label="RENTAL_TEXT.form.contactPhone">
            <NInput v-model:value="model.contactPhone" maxlength="20" placeholder="联系电话" />
          </NFormItem>
          <NFormItem path="amount" :label="RENTAL_TEXT.form.amount">
            <NInputNumber v-model:value="model.amount" :min="0" :precision="2" class="w-full" placeholder="0.00" />
          </NFormItem>
        </div>

        <div class="mt-2 mb-2 pb-1.5 border-b border-nb text-sm font-semibold text-nb">
          {{ RENTAL_TEXT.form.sectionVenue }}
        </div>
        <div class="grid grid-cols-1 md:grid-cols-2 gap-x-4 mt-4">
          <NFormItem path="labId" :label="RENTAL_TEXT.form.lab">
            <NSelect
              :value="model.labId"
              :options="labOptions"
              filterable
              placeholder="请选择开放共享实验室"
              @update:value="handleLabChange"
            />
          </NFormItem>
          <NFormItem label="绑定实验设备（可选）">
            <NSelect
              v-model:value="model.equipmentId"
              :options="equipmentOptions"
              clearable
              filterable
              :disabled="!model.labId"
              placeholder="可选：指定租借设备"
            />
          </NFormItem>
          <NFormItem path="date" :label="RENTAL_TEXT.form.date">
            <NDatePicker
              v-model:formatted-value="model.date"
              type="date"
              value-format="yyyy-MM-dd"
              clearable
              class="w-full"
              :is-date-disabled="isDateDisabled"
            />
          </NFormItem>
          <div class="grid grid-cols-2 gap-3">
            <NFormItem path="startTime" :label="RENTAL_TEXT.form.startTime">
              <NTimePicker
                v-model:formatted-value="model.startTime"
                value-format="HH:mm"
                format="HH:mm"
                clearable
                class="w-full"
                placeholder="09:00"
              />
            </NFormItem>
            <NFormItem path="endTime" :label="RENTAL_TEXT.form.endTime">
              <NTimePicker
                v-model:formatted-value="model.endTime"
                value-format="HH:mm"
                format="HH:mm"
                clearable
                class="w-full"
                placeholder="11:00"
              />
            </NFormItem>
          </div>
        </div>

        <div class="mt-2 mb-2 pb-1.5 border-b border-nb text-sm font-semibold text-nb">
          {{ RENTAL_TEXT.form.sectionUse }}
        </div>
        <div class="mt-4">
          <NFormItem path="purpose" :label="RENTAL_TEXT.form.purpose">
            <NInput v-model:value="model.purpose" type="textarea" :rows="3" maxlength="500" show-count placeholder="校外单位测试或合作实验目的" />
          </NFormItem>
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-4">
            <NFormItem path="participants" :label="RENTAL_TEXT.form.participants">
              <NInputNumber v-model:value="model.participants" :min="1" :max="999" class="w-full" />
            </NFormItem>
            <NFormItem path="remark" :label="RENTAL_TEXT.form.remark">
              <NInput v-model:value="model.remark" maxlength="500" placeholder="可选备注" />
            </NFormItem>
          </div>
        </div>

        <div class="flex gap-3 justify-end pt-3">
          <NButton @click="router.push('/admin/rentals')">
            {{ RENTAL_TEXT.form.cancel }}
          </NButton>
          <NButton type="primary" :loading="submitting" @click="handleSubmit">
            <template #icon>
              <NIcon><SaveOutline /></NIcon>
            </template>
            {{ RENTAL_TEXT.form.submit }}
          </NButton>
        </div>
      </NForm>
    </div>
  </div>
</template>
