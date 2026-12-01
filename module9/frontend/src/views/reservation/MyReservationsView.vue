<script setup lang="ts">
import { computed, reactive } from 'vue'
import { NIcon, NPagination, NResult, NSelect, NSpin, useMessage } from 'naive-ui'
import { CalendarOutline } from '@vicons/ionicons5'
import { useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { cancelReservation, getReservationList } from '@/api/modules/reservation'
import type { ReservationStatus } from '@/api/types/reservation'
import ReservationCard from '@/components/reservation/ReservationCard.vue'
import { MY_RESERVATIONS_TEXT } from '@/constants/reservation'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'

const router = useRouter()
const authStore = useAuthStore()
const dictStore = useDictStore()
const message = useMessage()
const queryClient = useQueryClient()

const query = reactive({
  status: null as ReservationStatus | null,
  page: 1,
  size: 12,
})

const statusOptions = dictStore.getDict('reservationStatus').map((d) => ({
  label: d.label,
  value: d.value as string,
}))

const currentUserId = computed(() => authStore.user?.id)

const queryParams = computed(() => ({
  userId: currentUserId.value!,
  status: query.status ?? undefined,
  page: 1,
  size: 100,
}))

const { data: pageData, isLoading: loading, isError } = useQuery({
  queryKey: ['reservations', 'list', queryParams],
  queryFn: () => getReservationList(queryParams.value).then((r) => r.data.data),
  enabled: computed(() => !!currentUserId.value),
  placeholderData: (prev: unknown) => prev,
})

const personalReservations = computed(() =>
  (pageData.value?.records ?? []).filter((r) => r.sourceType !== 'teaching'),
)
const total = computed(() => personalReservations.value.length)
const reservations = computed(() => {
  const start = (query.page - 1) * query.size
  return personalReservations.value.slice(start, start + query.size)
})

const cancelMutation = useMutation({
  mutationFn: cancelReservation,
  onSuccess: () => {
    message.success(MY_RESERVATIONS_TEXT.cancelSuccess)
    queryClient.invalidateQueries({ queryKey: ['reservations'] })
  },
  onError: () => {
    message.error(MY_RESERVATIONS_TEXT.cancelFailed)
  },
})

function handleCancel(id: number) {
  cancelMutation.mutate(id)
}

function handleDetail(id: number) {
  router.push(`/my-reservations/${id}`)
}
</script>

<template>
  <div class="space-y-5">
    <div class="nb-card p-6 flex items-center justify-between flex-wrap gap-4">
      <h1 class="text-xl lg:text-2xl font-semibold text-nb">{{ MY_RESERVATIONS_TEXT.title }}</h1>
      <div class="flex items-center gap-3 shrink-0">
        <NSelect
          v-model:value="query.status"
          :options="statusOptions"
          :placeholder="MY_RESERVATIONS_TEXT.statusPlaceholder"
          clearable
          :consistent-menu-width="false"
          :style="{ width: '176px' }"
          @update:value="() => { query.page = 1 }"
        />
      </div>
    </div>

    <NSpin :show="loading">
      <NResult
        v-if="isError"
        status="error"
        :title="MY_RESERVATIONS_TEXT.loadFailedTitle"
        :description="MY_RESERVATIONS_TEXT.loadFailedDescription"
      />
      <div v-else-if="reservations.length" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        <ReservationCard
          v-for="r in reservations"
          :key="r.id"
          :reservation="r"
          @cancel="handleCancel"
          @detail="handleDetail"
        />
      </div>
      <div v-else class="nb-card flex flex-col items-center py-14">
        <div class="w-12 h-12 rounded-xl bg-teal-50 dark:bg-teal-500/15 text-primary flex items-center justify-center mb-3">
          <NIcon size="24"><CalendarOutline /></NIcon>
        </div>
        <p class="text-sm text-nb-secondary mb-4">{{ MY_RESERVATIONS_TEXT.emptyText }}</p>
        <button
          class="bg-[#0D9488] hover:bg-[#0F766E] text-white px-5 py-2 text-sm font-medium rounded-lg transition-colors cursor-pointer"
          @click="router.push('/labs')"
        >
          去预约实验室
        </button>
      </div>
    </NSpin>

    <div v-if="total > query.size" class="flex justify-center">
      <NPagination
        :page="query.page"
        :page-count="Math.ceil(total / query.size)"
        @update:page="(p: number) => { query.page = p }"
      />
    </div>
  </div>
</template>
