<script setup lang="ts">
import { computed } from 'vue'
import { NButton, NIcon, NResult, NSpin } from 'naive-ui'
import {
  BookOutline,
  BuildOutline,
  CalendarOutline,
  CheckmarkCircleOutline,
  CubeOutline,
  FlaskOutline,
  HardwareChipOutline,
  InformationCircleOutline,
  TimeOutline,
} from '@vicons/ionicons5'
import { useRouter } from 'vue-router'
import { useQuery } from '@tanstack/vue-query'
import { getEquipmentList } from '@/api/modules/equipment'
import { getReservationList } from '@/api/modules/reservation'
import EquipmentCard from '@/components/equipment/EquipmentCard.vue'
import ReservationCard from '@/components/reservation/ReservationCard.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const currentUserId = computed(() => authStore.user?.id)
const isTeacher = computed(() => authStore.user?.role === 'teacher')

const { data: reserveData, isLoading: resLoading, isError: resError } = useQuery({
  queryKey: ['dashboard', 'student', currentUserId],
  queryFn: () => getReservationList({ userId: currentUserId.value!, page: 1, size: 100 }).then((r) => r.data.data),
  enabled: computed(() => !!currentUserId.value),
})

const { data: equipData, isLoading: equipLoading, isError: equipError } = useQuery({
  queryKey: ['equipment', 'list', { status: 'available', page: 1, size: 4 }],
  queryFn: () => getEquipmentList({ status: 'available', page: 1, size: 4 }).then((r) => r.data.data),
})

const loading = computed(() => resLoading.value || equipLoading.value)
const hasError = computed(() => resError.value || equipError.value)
const allPersonalReservations = computed(() =>
  (reserveData.value?.records ?? []).filter((r) => r.sourceType !== 'teaching'),
)
const myReservations = computed(() => allPersonalReservations.value.slice(0, 4))
const totalReservationsCount = computed(() => allPersonalReservations.value.length)
const availableEquipment = computed(() => equipData.value?.records ?? [])

const pendingCount = computed(() => allPersonalReservations.value.filter((r) => r.status === 'pending').length)
const approvedCount = computed(() =>
  allPersonalReservations.value.filter((r) => ['approved', 'in-use'].includes(r.status)).length,
)

function handleBookEquipment(id: number) {
  router.push(`/reservation/${id}`)
}

function handleReservationDetail(id: number) {
  router.push(`/my-reservations/${id}`)
}
</script>

<template>
  <div class="space-y-6">
    <!-- Hero / Welcome Section -->
    <div class="nb-card p-6 md:p-7">
      <div class="flex items-center justify-between flex-wrap gap-4">
        <div>
          <h1 class="text-2xl font-semibold text-nb tracking-tight">
            {{ authStore.user?.realName ?? '同学' }}，你好！
          </h1>
          <p class="text-nb-secondary mt-1 text-sm">欢迎使用校园实验室场地与仪器设备综合服务平台</p>
        </div>

        <div class="flex items-center gap-4 flex-wrap">
          <div class="px-4 py-2 rounded-xl bg-teal-50/70 dark:bg-teal-500/10 border border-teal-200/70 dark:border-teal-500/25 flex items-center gap-2.5">
            <span class="text-xs text-nb-secondary">信用积分</span>
            <span class="text-xl font-bold text-primary tabular-nums">{{ authStore.user?.creditScore ?? 100 }}</span>
          </div>

          <div class="flex flex-wrap gap-2">
            <NButton v-if="isTeacher" secondary type="primary" @click="router.push('/teaching')">
              <template #icon><NIcon><BookOutline /></NIcon></template>
              教学排课
            </NButton>
            <NButton secondary @click="router.push('/maintenance/faults')">
              <template #icon><NIcon><BuildOutline /></NIcon></template>
              故障报修
            </NButton>
            <NButton v-if="isTeacher" secondary @click="router.push('/maintenance/materials')">
              <template #icon><NIcon><CubeOutline /></NIcon></template>
              耗材申购
            </NButton>
            <NButton type="primary" @click="router.push('/labs')">
              <template #icon><NIcon><FlaskOutline /></NIcon></template>
              实验室预约
            </NButton>
          </div>
        </div>
      </div>
    </div>

    <!-- Stat Cards Row -->
    <div class="grid grid-cols-3 gap-4">
      <div class="nb-card p-4 md:p-5 flex items-center gap-3.5">
        <div class="w-10 h-10 rounded-xl bg-sky-50 text-sky-600 dark:bg-sky-500/15 dark:text-sky-300 flex items-center justify-center shrink-0">
          <NIcon size="20"><CalendarOutline /></NIcon>
        </div>
        <div>
          <div class="text-2xl font-semibold text-nb tabular-nums">{{ totalReservationsCount }}</div>
          <div class="text-xs text-nb-secondary">总预约数</div>
        </div>
      </div>
      <div class="nb-card p-4 md:p-5 flex items-center gap-3.5">
        <div class="w-10 h-10 rounded-xl bg-amber-50 text-amber-600 dark:bg-amber-500/15 dark:text-amber-300 flex items-center justify-center shrink-0">
          <NIcon size="20"><TimeOutline /></NIcon>
        </div>
        <div>
          <div class="text-2xl font-semibold text-nb tabular-nums">{{ pendingCount }}</div>
          <div class="text-xs text-nb-secondary">待审核</div>
        </div>
      </div>
      <div class="nb-card p-4 md:p-5 flex items-center gap-3.5">
        <div class="w-10 h-10 rounded-xl bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-300 flex items-center justify-center shrink-0">
          <NIcon size="20"><CheckmarkCircleOutline /></NIcon>
        </div>
        <div>
          <div class="text-2xl font-semibold text-nb tabular-nums">{{ approvedCount }}</div>
          <div class="text-xs text-nb-secondary">已通过</div>
        </div>
      </div>
    </div>

    <!-- Main Content -->
    <NSpin :show="loading">
      <NResult v-if="hasError" status="error" title="加载失败" description="无法获取数据，请稍后重试" />
      <section v-else>
        <div class="flex items-center justify-between mb-3.5">
          <h2 class="text-base font-semibold text-nb flex items-center gap-1.5">
            <NIcon class="text-primary"><CalendarOutline /></NIcon>
            我的近期预约
          </h2>
          <NButton text type="primary" @click="router.push('/my-reservations')">查看全部</NButton>
        </div>
        <div v-if="myReservations.length" class="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <ReservationCard
            v-for="r in myReservations"
            :key="r.id"
            :reservation="r"
            @detail="handleReservationDetail"
          />
        </div>
        <div v-else class="nb-card flex flex-col items-center py-10">
          <div class="w-12 h-12 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
            <NIcon size="24"><CalendarOutline /></NIcon>
          </div>
          <p class="text-sm text-nb-secondary mb-3">暂无预约记录</p>
          <NButton type="primary" size="small" @click="router.push('/labs')">去预约实验室</NButton>
        </div>
      </section>

      <section class="mt-6">
        <div class="flex items-center justify-between mb-3.5">
          <h2 class="text-base font-semibold text-nb">实验室精选设备</h2>
          <NButton text type="primary" @click="router.push('/labs')">前往实验室预约</NButton>
        </div>
        <div v-if="availableEquipment.length" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <EquipmentCard
            v-for="e in availableEquipment"
            :key="e.id"
            :equipment="e"
            @book="handleBookEquipment"
            @detail="(id) => router.push(`/equipment/${id}`)"
          />
        </div>
        <div v-else class="nb-card flex flex-col items-center py-10">
          <div class="w-12 h-12 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
            <NIcon size="24"><HardwareChipOutline /></NIcon>
          </div>
          <p class="text-sm text-nb-secondary mb-3">暂无可用设备</p>
          <NButton type="primary" size="small" @click="router.push('/labs')">浏览实验室</NButton>
        </div>
      </section>
    </NSpin>

    <!-- Tips Banner -->
    <div class="rounded-xl border border-teal-200/80 dark:border-teal-500/25 bg-teal-50/50 dark:bg-teal-500/10 p-4 flex items-start gap-3">
      <div class="w-8 h-8 rounded-lg bg-teal-100 dark:bg-teal-500/20 text-primary flex items-center justify-center shrink-0 mt-0.5">
        <NIcon size="18"><InformationCircleOutline /></NIcon>
      </div>
      <div class="text-sm">
        <p class="font-medium text-nb mb-0.5">使用提示</p>
        <p class="text-nb-secondary text-xs leading-relaxed">
          保持良好的信用积分可享受更多预约权限。请按时使用已预约的场地与设备；如需变更时间，可在「我的预约」中发起改期申请。
        </p>
      </div>
    </div>
  </div>
</template>
