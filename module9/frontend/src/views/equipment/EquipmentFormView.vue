<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
  NButton,
  NDatePicker,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  NSelect,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import { ArrowBackOutline, ImageOutline } from '@vicons/ionicons5'
import { useRoute, useRouter } from 'vue-router'
import { useQuery, useQueryClient } from '@tanstack/vue-query'
import { createEquipment, getEquipmentDetail, updateEquipment, uploadEquipmentImage } from '@/api/modules/equipment'
import { getLabList } from '@/api/modules/lab'
import { buildEquipmentSerialNumber, DEPARTMENT_OPTIONS } from '@/constants/department'
import { useDictStore } from '@/stores/dict'

const route = useRoute()
const router = useRouter()
const message = useMessage()
const dictStore = useDictStore()
const queryClient = useQueryClient()
const formRef = ref<FormInst | null>(null)
const saving = ref(false)

const isEdit = computed(() => !!route.params.id)
const pageTitle = computed(() => (isEdit.value ? '编辑设备' : '新增设备'))

const imageFile = ref<File | null>(null)
const imagePreview = ref<string>('')
const fileInputRef = ref<HTMLInputElement | null>(null)

function handleFileSelect(event: Event) {
  const target = event.target as HTMLInputElement
  const file = target.files?.[0]
  if (!file) return
  imageFile.value = file
  imagePreview.value = URL.createObjectURL(file)
}

const model = reactive({
  name: '',
  model: '',
  serialNumber: '',
  category: null as string | null,
  department: '计算机科学与技术学院' as string | null,
  labId: null as number | null,
  batchCount: 1,
  description: '',
  manufacturer: '',
  vendorContact: '',
  vendorPhone: '',
  purchaseDate: null as number | null,
  serviceLifeYears: 10 as number | null,
  value: null as number | null,
})

function generateSerialNumber() {
  const year = model.purchaseDate ? new Date(model.purchaseDate).getFullYear() : new Date().getFullYear()
  const randSeq = Math.floor(Math.random() * 80) + 10
  model.serialNumber = buildEquipmentSerialNumber(model.category, year, randSeq)
}

function nextSerialNumber(base: string, offset: number): string {
  if (offset === 0) return base
  const match = base.match(/^(.*?)(\d+)$/)
  if (match) {
    const [, prefix, numStr] = match
    const nextNum = Number(numStr) + offset
    return `${prefix}${String(nextNum).padStart(numStr.length, '0')}`
  }
  return `${base}-${String(offset + 1).padStart(3, '0')}`
}

const { data: labData } = useQuery({
  queryKey: ['labs', 'list', { page: 1, size: 100 }],
  queryFn: () => getLabList({ page: 1, size: 100 }).then((r) => r.data.data),
})
const labOptions = computed(() =>
  (labData.value?.records ?? []).map((l) => ({ label: l.name, value: l.id })),
)

const equipmentId = computed(() => {
  const n = Number(route.params.id)
  return Number.isFinite(n) ? n : 0
})
const { data: equipmentData } = useQuery({
  queryKey: ['equipment', 'detail', equipmentId],
  queryFn: () => getEquipmentDetail(equipmentId.value).then((r) => r.data.data),
  enabled: isEdit,
})

watch(
  equipmentData,
  (e) => {
    if (!e) return
    model.name = e.name
    model.model = e.model
    model.serialNumber = e.serialNumber
    model.category = e.category
    model.department = e.department ?? null
    model.labId = e.labId ?? null
    model.description = e.description ?? ''
    model.manufacturer = e.manufacturer ?? ''
    model.vendorContact = e.vendorContact ?? ''
    model.vendorPhone = e.vendorPhone ?? ''
    model.purchaseDate = e.purchaseDate ? new Date(e.purchaseDate).getTime() : null
    model.serviceLifeYears = e.serviceLifeYears ?? 10
    model.value = e.value ?? null
    if (e.image) imagePreview.value = e.image
  },
  { immediate: true },
)

const categoryOptions = dictStore.getDict('equipmentCategory').map((d) => ({
  label: d.label,
  value: d.value as string,
}))

const rules: FormRules = {
  name: { required: true, message: '请输入设备名称', trigger: 'blur' },
  model: { required: true, message: '请输入设备型号', trigger: 'blur' },
  serialNumber: { required: true, message: '请输入序列号', trigger: 'blur' },
  category: { required: true, message: '请选择设备类型', trigger: 'change' },
}

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    const baseParams = {
      name: model.name,
      model: model.model,
      serialNumber: model.serialNumber,
      category: model.category!,
      department: model.department ?? undefined,
      labId: model.labId ?? undefined,
      description: model.description || undefined,
      manufacturer: model.manufacturer || undefined,
      vendorContact: model.vendorContact || undefined,
      vendorPhone: model.vendorPhone || undefined,
      purchaseDate: model.purchaseDate ? new Date(model.purchaseDate).toISOString().slice(0, 10) : undefined,
      serviceLifeYears: model.serviceLifeYears ?? 10,
      value: model.value ?? undefined,
    }
    let resultId: number
    if (isEdit.value) {
      await updateEquipment(Number(route.params.id), baseParams)
      resultId = Number(route.params.id)
      message.success('设备更新成功')
    } else {
      const count = Math.min(20, Math.max(1, model.batchCount || 1))
      let firstId = 0
      for (let i = 0; i < count; i++) {
        const response = await createEquipment({
          ...baseParams,
          serialNumber: nextSerialNumber(model.serialNumber.trim(), i),
        })
        if (i === 0) firstId = response.data.data.id
      }
      resultId = firstId
      message.success(count > 1 ? `已批量创建 ${count} 台独立编号设备` : '设备创建成功')
    }
    if (imageFile.value) {
      try {
        await uploadEquipmentImage(resultId, imageFile.value)
      } catch {
        message.warning('设备已保存，但图片上传失败')
      }
    }
    queryClient.invalidateQueries({ queryKey: ['equipment'] })
    router.push('/admin/equipment')
  } catch {
    message.error('操作失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="max-w-4xl mx-auto space-y-5">
    <nav class="flex items-center gap-2 text-sm">
      <button
        class="flex items-center gap-1 text-nb-secondary hover:text-primary transition-colors cursor-pointer"
        @click="router.push('/admin/equipment')"
      >
        <NIcon :size="16"><ArrowBackOutline /></NIcon>
        设备列表
      </button>
      <span class="text-nb-muted">/</span>
      <span class="text-nb font-medium">{{ pageTitle }}</span>
    </nav>

    <div>
      <h1 class="text-2xl font-semibold text-nb">{{ pageTitle }}</h1>
    </div>

    <div class="nb-card p-6 lg:p-8">
      <NForm ref="formRef" :model="model" :rules="rules" label-placement="top">
        <div>
          <h3 class="text-sm font-semibold text-nb mb-3">设备图片</h3>
          <div
            class="w-48 h-36 rounded-xl border border-dashed border-nb hover:border-teal-500 transition-colors cursor-pointer flex items-center justify-center overflow-hidden relative group bg-surface-alt/50"
            @click="fileInputRef?.click()"
          >
            <template v-if="imagePreview">
              <img :src="imagePreview" class="w-full h-full object-cover" />
              <div class="absolute inset-0 bg-black/50 flex flex-col items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity">
                <NIcon :size="22" color="#fff"><ImageOutline /></NIcon>
                <span class="text-xs text-white mt-1 font-medium">更换图片</span>
              </div>
            </template>
            <template v-else>
              <div class="flex flex-col items-center">
                <NIcon :size="28" class="text-nb-muted"><ImageOutline /></NIcon>
                <span class="text-xs font-medium text-nb-secondary mt-2">点击上传图片</span>
                <span class="text-[11px] text-nb-muted mt-0.5">支持 JPG、PNG，最大 10MB</span>
              </div>
            </template>
          </div>
          <input ref="fileInputRef" type="file" accept="image/*" class="hidden" @change="handleFileSelect" />
        </div>

        <div class="border-t border-nb my-6" />

        <div>
          <h3 class="text-sm font-semibold text-nb mb-3">基本信息</h3>
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-1">
            <NFormItem path="name" label="设备名称">
              <NInput v-model:value="model.name" placeholder="请输入设备名称" />
            </NFormItem>
            <NFormItem path="model" label="设备型号">
              <NInput v-model:value="model.model" placeholder="厂商规格型号（如 DSO-X3054A）" />
            </NFormItem>
            <NFormItem path="serialNumber" label="资产编号（序列号）">
              <div class="flex items-center gap-2 w-full">
                <NInput v-model:value="model.serialNumber" placeholder="规则：SN-类别-年份-序号（如 SN-ELE-2026-001）" />
                <NButton v-if="!isEdit" secondary size="medium" @click="generateSerialNumber">自动生成</NButton>
              </div>
            </NFormItem>
            <NFormItem path="category" label="设备类型">
              <NSelect v-model:value="model.category" :options="categoryOptions" placeholder="请选择类型" />
            </NFormItem>
            <NFormItem path="department" label="采购 / 归属学院">
              <NSelect
                v-model:value="model.department"
                :options="DEPARTMENT_OPTIONS as unknown as Array<{ label: string; value: string }>"
                clearable
                placeholder="请选择归属学院"
              />
            </NFormItem>
            <NFormItem v-if="!isEdit" label="批量建档数量（同型号多台自动递增编号）">
              <NInputNumber v-model:value="model.batchCount" :min="1" :max="20" class="w-full" />
            </NFormItem>
          </div>
        </div>

        <div class="border-t border-nb my-6" />

        <div>
          <h3 class="text-sm font-semibold text-nb mb-3">归属实验室与厂商联系方式</h3>
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-1">
            <NFormItem path="labId" label="所属实验室（可选，支持先建档后关联）">
              <NSelect v-model:value="model.labId" :options="labOptions" filterable clearable placeholder="暂不分配（进入待分配设备池）" />
            </NFormItem>
            <NFormItem path="manufacturer" label="生产厂家 / 发行供应商">
              <NInput v-model:value="model.manufacturer" placeholder="如 是德科技（中国）有限公司" />
            </NFormItem>
            <NFormItem path="vendorContact" label="售后联系人">
              <NInput v-model:value="model.vendorContact" placeholder="如 马工程师" />
            </NFormItem>
            <NFormItem path="vendorPhone" label="联系方式（电话 / 邮箱）">
              <NInput v-model:value="model.vendorPhone" placeholder="如 400-810-0189 / support@vendor.com" />
            </NFormItem>
            <NFormItem path="purchaseDate" label="购入日期">
              <NDatePicker v-model:value="model.purchaseDate" type="date" class="w-full" clearable />
            </NFormItem>
            <NFormItem path="serviceLifeYears" label="定期更换年限（年）">
              <NInputNumber v-model:value="model.serviceLifeYears" :min="1" :max="30" placeholder="默认 10 年" class="w-full" />
            </NFormItem>
            <NFormItem path="value" label="设备价值">
              <NInputNumber v-model:value="model.value" :min="0" prefix="¥" placeholder="请输入价值" class="w-full" clearable />
            </NFormItem>
          </div>
        </div>

        <div class="border-t border-nb my-6" />

        <div>
          <h3 class="text-sm font-semibold text-nb mb-3">描述信息</h3>
          <NFormItem path="description" label="设备描述">
            <NInput v-model:value="model.description" type="textarea" :rows="4" placeholder="请输入设备描述" />
          </NFormItem>
        </div>

        <div class="border-t border-nb pt-6 mt-4 flex justify-end gap-3">
          <NButton size="large" @click="router.back()">取消</NButton>
          <NButton size="large" type="primary" :loading="saving" @click="handleSubmit">
            {{ isEdit ? '保存修改' : '创建设备' }}
          </NButton>
        </div>
      </NForm>
    </div>
  </div>
</template>
