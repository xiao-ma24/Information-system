<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
  NButton,
  NDatePicker,
  NIcon,
  NInput,
  NModal,
  NPopconfirm,
  NResult,
  NSelect,
  NSpin,
  NTag,
  NTimePicker,
  useMessage,
} from 'naive-ui'
import {
  ArrowBackOutline,
  CashOutline,
  CheckmarkDoneOutline,
  CloseCircleOutline,
  RefreshOutline,
  RepeatOutline,
  ReturnDownBackOutline,
} from '@vicons/ionicons5'
import { useRoute, useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  cancelRental,
  getRental,
  handoverRental,
  rescheduleRental,
  returnRental,
  updateRentalPayment,
} from '@/api/modules/rental'
import { getLabList } from '@/api/modules/lab'
import type {
  RentalPaymentParams,
  RentalRescheduleParams,
  RentalReturnParams,
} from '@/api/types/rental'
import {
  RENTAL_PAYMENT_LABELS,
  RENTAL_PAYMENT_TAG_TYPES,
  RENTAL_STATUS_LABELS,
  RENTAL_STATUS_TAG_TYPES,
  RENTAL_TEXT,
  RESERVATION_STATUS_LABELS,
} from '@/constants/rental'

const route = useRoute()
const router = useRouter()
const message = useMessage()
const queryClient = useQueryClient()

const rentalId = computed(() => Number(route.params.id))
const validId = computed(() => Number.isFinite(rentalId.value) && rentalId.value > 0)

const { data, isLoading, isError, refetch } = useQuery({
  queryKey: ['rentals', 'detail', rentalId],
  queryFn: () => getRental(rentalId.value).then((r) => r.data.data),
  enabled: validId,
})

const rental = computed(() => data.value)

const payTarget = computed<'paid' | 'refunded'>(() =>
  rental.value?.paymentStatus === 'paid' ? 'refunded' : 'paid',
)
const payLabel = computed(() =>
  rental.value?.paymentStatus === 'paid' ? RENTAL_TEXT.detail.refund : RENTAL_TEXT.detail.pay,
)

const canPay = computed(() => {
  if (!rental.value || rental.value.paymentStatus === 'refunded') return false
  if (rental.value.paymentStatus === 'paid') return true
  return (
    rental.value.status !== 'cancelled' &&
    !['rejected', 'cancelled'].includes(rental.value.reservationStatus)
  )
})

const canHandover = computed(() =>
  !!rental.value
    && rental.value.status === 'submitted'
    && rental.value.reservationStatus === 'approved'
    && rental.value.paymentStatus === 'paid',
)
const canReturn = computed(() => rental.value?.status === 'handed_over')
const canReschedule = computed(() =>
  rental.value?.status === 'submitted' && rental.value.reservationStatus === 'approved',
)
const canCancel = computed(() => rental.value?.status === 'submitted')

const paymentOpen = ref(false)
const paymentRemark = ref('')

const handoverOpen = ref(false)

const returnOpen = ref(false)
const returnForm = reactive({ issueNo: '' })

const rescheduleOpen = ref(false)
const rescheduleForm = reactive({
  labId: null as number | null,
  date: null as string | null,
  startTime: null as string | null,
  endTime: null as string | null,
  reason: '',
})

const { data: labData } = useQuery({
  queryKey: ['labs', 'rental-options'],
  queryFn: () => getLabList({ page: 1, size: 200 }).then((r) => r.data.data),
})

const labOptions = computed(() =>
  (labData.value?.records ?? [])
    .filter((lab) => lab.status === 'open' && (lab.labType ?? 'shared') === 'shared')
    .map((lab) => ({
      label: `${lab.name}（${lab.building}${lab.roomNumber}）`,
      value: lab.id,
    })),
)

function invalidateRentals() {
  queryClient.invalidateQueries({ queryKey: ['rentals'] })
}

function errorMessage(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

function openPayment() {
  paymentRemark.value = ''
  paymentOpen.value = true
}

const paymentMutation = useMutation({
  mutationFn: (params: RentalPaymentParams) => updateRentalPayment(rentalId.value, params),
  onSuccess: () => {
    message.success(payTarget.value === 'paid' ? RENTAL_TEXT.action.paySuccess : RENTAL_TEXT.action.refundSuccess)
    paymentOpen.value = false
    invalidateRentals()
  },
  onError: (error) => message.error(errorMessage(error, RENTAL_TEXT.action.failed)),
})

const paymentVoucherNo = ref('')
const paymentSubjectCode = ref('400105')

function submitPayment() {
  paymentMutation.mutate({
    paymentStatus: payTarget.value,
    remark: paymentRemark.value.trim() || undefined,
    voucherNo: payTarget.value === 'paid' ? (paymentVoucherNo.value.trim() || undefined) : undefined,
    subjectCode: payTarget.value === 'paid' ? (paymentSubjectCode.value.trim() || undefined) : undefined,
  })
}

function generateFlowNo(prefix: 'HO' | 'RT') {
  const now = new Date()
  const ymd = `${now.getFullYear()}${String(now.getMonth() + 1).padStart(2, '0')}${String(now.getDate()).padStart(2, '0')}`
  const seq = String(rental.value?.id ?? 0).padStart(3, '0')
  return `${prefix}-${ymd}-${seq}`
}

function openHandover() {
  handoverOpen.value = true
}

const handoverMutation = useMutation({
  mutationFn: (handoverValue: string) => handoverRental(rentalId.value, { handoverNo: handoverValue }),
  onSuccess: () => {
    message.success(RENTAL_TEXT.action.handoverSuccess)
    handoverOpen.value = false
    invalidateRentals()
  },
  onError: (error) => message.error(errorMessage(error, RENTAL_TEXT.action.failed)),
})

function submitHandover() {
  handoverMutation.mutate(generateFlowNo('HO'))
}

function openReturn() {
  returnForm.issueNo = ''
  returnOpen.value = true
}

const returnMutation = useMutation({
  mutationFn: (params: RentalReturnParams) => returnRental(rentalId.value, params),
  onSuccess: () => {
    message.success(RENTAL_TEXT.action.returnSuccess)
    returnOpen.value = false
    invalidateRentals()
  },
  onError: (error) => message.error(errorMessage(error, RENTAL_TEXT.action.failed)),
})

function submitReturn() {
  returnMutation.mutate({
    returnNo: generateFlowNo('RT'),
    issueNo: returnForm.issueNo.trim() || undefined,
  })
}

function openReschedule() {
  if (!rental.value) return
  rescheduleForm.labId = rental.value.labId
  rescheduleForm.date = rental.value.date
  rescheduleForm.startTime = rental.value.startTime
  rescheduleForm.endTime = rental.value.endTime
  rescheduleForm.reason = ''
  rescheduleOpen.value = true
}

const rescheduleMutation = useMutation({
  mutationFn: (params: RentalRescheduleParams) => rescheduleRental(rentalId.value, params),
  onSuccess: () => {
    message.success(RENTAL_TEXT.action.rescheduleSuccess)
    rescheduleOpen.value = false
    invalidateRentals()
  },
  onError: (error) => message.error(errorMessage(error, RENTAL_TEXT.action.failed)),
})

function submitReschedule() {
  if (!rescheduleForm.labId || !rescheduleForm.date || !rescheduleForm.startTime || !rescheduleForm.endTime) {
    message.warning('请完整填写改期场地与时段')
    return
  }
  if (rescheduleForm.startTime >= rescheduleForm.endTime) {
    message.warning('开始时间必须早于结束时间')
    return
  }
  if (!rescheduleForm.reason.trim()) {
    message.warning('请填写改期原因')
    return
  }
  rescheduleMutation.mutate({
    labId: rescheduleForm.labId,
    equipmentId: rental.value?.equipmentId ?? undefined,
    date: rescheduleForm.date,
    startTime: rescheduleForm.startTime,
    endTime: rescheduleForm.endTime,
    reason: rescheduleForm.reason.trim(),
  })
}

const cancelMutation = useMutation({
  mutationFn: () => cancelRental(rentalId.value),
  onSuccess: () => {
    message.success(RENTAL_TEXT.action.cancelSuccess)
    invalidateRentals()
  },
  onError: (error) => message.error(errorMessage(error, RENTAL_TEXT.action.failed)),
})

function reservationStatusLabel(status: string) {
  return RESERVATION_STATUS_LABELS[status] ?? status
}
</script>

<template>
  <div class="max-w-5xl mx-auto space-y-4">
    <div class="flex items-center justify-between gap-3 flex-wrap">
      <NButton secondary size="small" @click="router.push('/admin/rentals')">
        <template #icon>
          <NIcon><ArrowBackOutline /></NIcon>
        </template>
        {{ RENTAL_TEXT.detail.back }}
      </NButton>
      <NButton secondary size="small" @click="refetch()">
        <template #icon>
          <NIcon><RefreshOutline /></NIcon>
        </template>
        {{ RENTAL_TEXT.detail.refresh }}
      </NButton>
    </div>

    <NSpin :show="isLoading">
      <NResult
        v-if="isError || (!rental && !isLoading)"
        status="404"
        :title="RENTAL_TEXT.detail.notFound"
        :description="RENTAL_TEXT.detail.loadFailed"
      />

      <template v-else-if="rental">
        <div class="nb-card p-6">
          <div class="flex items-start justify-between gap-4 flex-wrap">
            <div>
              <p class="text-xs font-medium text-primary">{{ rental.externalOrg }}</p>
              <h1 class="text-2xl font-semibold text-nb mt-1 tabular-nums">
                合同 {{ rental.contractNo }}
              </h1>
              <p class="text-sm text-nb-secondary mt-1 tabular-nums">
                {{ rental.labName }}
                <template v-if="rental.equipmentName"> · {{ rental.equipmentName }}</template>
                · {{ rental.date }} {{ rental.startTime }}-{{ rental.endTime }}
              </p>
            </div>
            <div class="flex items-center gap-2 flex-wrap">
              <NTag :type="RENTAL_STATUS_TAG_TYPES[rental.status]">
                {{ RENTAL_STATUS_LABELS[rental.status] }}
              </NTag>
              <NTag :type="RENTAL_PAYMENT_TAG_TYPES[rental.paymentStatus]">
                {{ RENTAL_PAYMENT_LABELS[rental.paymentStatus] }}
              </NTag>
              <NTag>{{ reservationStatusLabel(rental.reservationStatus) }}</NTag>
            </div>
          </div>
        </div>

        <div class="nb-card p-4 flex flex-wrap gap-3">
          <NButton v-if="canPay" type="primary" @click="openPayment">
            <template #icon><NIcon><CashOutline /></NIcon></template>
            {{ payLabel }}
          </NButton>
          <NButton v-if="canHandover" type="primary" secondary @click="openHandover">
            <template #icon><NIcon><CheckmarkDoneOutline /></NIcon></template>
            {{ RENTAL_TEXT.detail.handover }}
          </NButton>
          <NButton v-if="canReturn" type="info" secondary @click="openReturn">
            <template #icon><NIcon><ReturnDownBackOutline /></NIcon></template>
            {{ RENTAL_TEXT.detail.return }}
          </NButton>
          <NButton v-if="canReschedule" secondary @click="openReschedule">
            <template #icon><NIcon><RepeatOutline /></NIcon></template>
            {{ RENTAL_TEXT.detail.reschedule }}
          </NButton>
          <NButton
            v-if="rental.reservationStatus === 'pending'"
            type="warning"
            secondary
            @click="router.push('/admin/reviews')"
          >
            <template #icon><NIcon><CheckmarkDoneOutline /></NIcon></template>
            {{ RENTAL_TEXT.detail.approve }}
          </NButton>
          <NPopconfirm v-if="canCancel" @positive-click="cancelMutation.mutate()">
            <template #trigger>
              <NButton type="error" ghost>
                <template #icon><NIcon><CloseCircleOutline /></NIcon></template>
                {{ RENTAL_TEXT.detail.cancel }}
              </NButton>
            </template>
            {{ RENTAL_TEXT.action.confirmCancel }}
          </NPopconfirm>
        </div>

        <div class="nb-card p-5">
          <div class="flex items-center justify-between gap-2 pb-2.5 mb-3 border-b border-nb">
            <h2 class="text-sm font-semibold text-nb">财务收入对接信息（收入记录表）</h2>
            <NTag
              size="small"
              :type="rental.financeAuditStatus === '已审' ? 'success' : rental.financeAuditStatus === '退回' ? 'error' : 'warning'"
            >
              财务{{ rental.financeAuditStatus || '待审' }}
            </NTag>
          </div>
          <dl class="grid grid-cols-2 sm:grid-cols-4 gap-x-4 gap-y-3 text-sm">
            <div>
              <dt class="text-xs text-nb-muted">收入记录编号</dt>
              <dd class="font-mono font-medium text-nb mt-0.5">{{ rental.incomeNo || '—' }}</dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">收入项目</dt>
              <dd class="font-medium text-nb mt-0.5">{{ rental.incomeItem || '实验室校外租借费' }}</dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">缴款单位编码</dt>
              <dd class="font-mono font-medium text-nb mt-0.5">{{ rental.payerId || '—' }}</dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">入账科目</dt>
              <dd class="font-mono font-medium text-nb mt-0.5">{{ rental.subjectCode || '400105' }}</dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">上报应收金额</dt>
              <dd class="font-medium text-nb tabular-nums mt-0.5">¥{{ Number(rental.amount).toFixed(2) }}</dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">财务实收金额</dt>
              <dd class="font-semibold text-primary tabular-nums mt-0.5">
                {{ rental.receivedAmount != null ? `¥${Number(rental.receivedAmount).toFixed(2)}` : '待财务确认' }}
              </dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">收入确认日</dt>
              <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.incomeDate || '—' }}</dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">财务凭证号</dt>
              <dd class="font-mono font-medium text-nb mt-0.5">{{ rental.voucherNo || '—' }}</dd>
            </div>
          </dl>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <div class="nb-card p-5">
            <h2 class="text-sm font-semibold text-nb pb-2.5 mb-3 border-b border-nb">
              {{ RENTAL_TEXT.detail.sectionBase }}
            </h2>
            <dl class="grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
              <div>
                <dt class="text-xs text-nb-muted">租借编号</dt>
                <dd class="font-medium text-nb tabular-nums mt-0.5">#{{ rental.id }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">预约编号</dt>
                <dd class="font-medium text-nb tabular-nums mt-0.5">#{{ rental.reservationId }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">合同金额</dt>
                <dd class="font-semibold text-primary tabular-nums mt-0.5">¥{{ Number(rental.amount).toFixed(2) }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">费用状态</dt>
                <dd class="font-medium text-nb mt-0.5">{{ RENTAL_PAYMENT_LABELS[rental.paymentStatus] }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">联系人</dt>
                <dd class="font-medium text-nb mt-0.5">{{ rental.contactName }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">联系电话</dt>
                <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.contactPhone }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">经办人</dt>
                <dd class="font-medium text-nb mt-0.5">{{ rental.createdByName }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">办理时间</dt>
                <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.createdAt }}</dd>
              </div>
              <div v-if="rental.paymentRemark" class="col-span-2">
                <dt class="text-xs text-nb-muted">费用备注</dt>
                <dd class="font-medium text-nb mt-0.5">{{ rental.paymentRemark }}</dd>
              </div>
            </dl>
          </div>

          <div class="nb-card p-5">
            <h2 class="text-sm font-semibold text-nb pb-2.5 mb-3 border-b border-nb">
              {{ RENTAL_TEXT.detail.sectionVenue }}
            </h2>
            <dl class="grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
              <div class="col-span-2">
                <dt class="text-xs text-nb-muted">实验室 / 设备</dt>
                <dd class="font-medium text-nb mt-0.5">
                  {{ rental.labName }}
                  <span v-if="rental.equipmentName" class="text-nb-secondary"> · {{ rental.equipmentName }}</span>
                </dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">使用日期</dt>
                <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.date }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">使用时段</dt>
                <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.startTime }}-{{ rental.endTime }}</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">参与人数</dt>
                <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.participants }} 人</dd>
              </div>
              <div>
                <dt class="text-xs text-nb-muted">预约状态</dt>
                <dd class="font-medium text-nb mt-0.5">{{ reservationStatusLabel(rental.reservationStatus) }}</dd>
              </div>
              <div class="col-span-2">
                <dt class="text-xs text-nb-muted">使用目的</dt>
                <dd class="font-medium text-nb mt-0.5">{{ rental.purpose }}</dd>
              </div>
            </dl>
          </div>
        </div>

        <div class="nb-card p-5">
          <h2 class="text-sm font-semibold text-nb pb-2.5 mb-3 border-b border-nb">
            {{ RENTAL_TEXT.detail.sectionFlow }}
          </h2>
          <dl class="grid grid-cols-1 sm:grid-cols-3 gap-4 text-sm">
            <div>
              <dt class="text-xs text-nb-muted">交接单号</dt>
              <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.handoverNo || '—' }}</dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">归还单号</dt>
              <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.returnNo || '—' }}</dd>
            </div>
            <div>
              <dt class="text-xs text-nb-muted">问题单号</dt>
              <dd class="font-medium text-nb tabular-nums mt-0.5">{{ rental.issueNo || '—' }}</dd>
            </div>
          </dl>
        </div>
      </template>
    </NSpin>

    <NModal v-model:show="paymentOpen" preset="card" :title="payLabel" class="max-w-md">
      <div class="space-y-4">
        <p class="text-sm text-nb">
          当前费用状态：<span class="font-semibold">{{ rental ? RENTAL_PAYMENT_LABELS[rental.paymentStatus] : '' }}</span>
          → <span class="font-semibold text-primary">{{ RENTAL_PAYMENT_LABELS[payTarget] }}</span>
        </p>
        <NInput
          v-if="payTarget === 'paid'"
          v-model:value="paymentVoucherNo"
          maxlength="100"
          placeholder="财务凭证号（例如 PZ-202611-0090，选填）"
        />
        <NInput
          v-if="payTarget === 'paid'"
          v-model:value="paymentSubjectCode"
          maxlength="40"
          placeholder="入账科目编码（默认 400105）"
        />
        <NInput v-model:value="paymentRemark" type="textarea" :rows="3" maxlength="500" placeholder="收据号或费用备注（可选）" />
        <div class="flex justify-end gap-2">
          <NButton @click="paymentOpen = false">取消</NButton>
          <NButton type="primary" :loading="paymentMutation.isPending.value" @click="submitPayment">确认</NButton>
        </div>
      </div>
    </NModal>

    <NModal v-model:show="handoverOpen" preset="card" :title="RENTAL_TEXT.detail.handover" class="max-w-md">
      <div class="space-y-4">
        <p class="text-sm text-nb">
          确认已完成场地与设备现场交接？确认后系统将自动生成交接流水号并标记为使用中。
        </p>
        <p class="text-xs text-nb-secondary">交接要求：预约已审批通过、已结清费用，且当前处于租借使用时段内。</p>
        <div class="flex justify-end gap-2">
          <NButton @click="handoverOpen = false">取消</NButton>
          <NButton type="primary" :loading="handoverMutation.isPending.value" @click="submitHandover">确认交接</NButton>
        </div>
      </div>
    </NModal>

    <NModal v-model:show="returnOpen" preset="card" :title="RENTAL_TEXT.detail.return" class="max-w-md">
      <div class="space-y-4">
        <p class="text-sm text-nb">
          确认场地与设备已按期归还？系统将自动生成归还流水号。
        </p>
        <NInput v-model:value="returnForm.issueNo" maxlength="50" placeholder="设备异常/损坏备注（无异常可留空）" />
        <div class="flex justify-end gap-2">
          <NButton @click="returnOpen = false">取消</NButton>
          <NButton type="primary" :loading="returnMutation.isPending.value" @click="submitReturn">确认归还</NButton>
        </div>
      </div>
    </NModal>

    <NModal v-model:show="rescheduleOpen" preset="card" :title="RENTAL_TEXT.detail.reschedule" class="max-w-lg">
      <div class="space-y-3">
        <p class="text-sm text-nb-secondary">改期会提交至统一改期审批流，管理员审批通过后生效。</p>
        <NSelect v-model:value="rescheduleForm.labId" :options="labOptions" filterable placeholder="选择实验室" />
        <NDatePicker
          v-model:formatted-value="rescheduleForm.date"
          type="date"
          value-format="yyyy-MM-dd"
          clearable
          class="w-full"
        />
        <div class="grid grid-cols-2 gap-3">
          <NTimePicker
            v-model:formatted-value="rescheduleForm.startTime"
            value-format="HH:mm"
            format="HH:mm"
            clearable
            placeholder="开始时间"
          />
          <NTimePicker
            v-model:formatted-value="rescheduleForm.endTime"
            value-format="HH:mm"
            format="HH:mm"
            clearable
            placeholder="结束时间"
          />
        </div>
        <NInput v-model:value="rescheduleForm.reason" type="textarea" :rows="3" maxlength="500" placeholder="改期原因（必填）" />
        <div class="flex justify-end gap-2">
          <NButton @click="rescheduleOpen = false">取消</NButton>
          <NButton type="primary" :loading="rescheduleMutation.isPending.value" @click="submitReschedule">提交申请</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
