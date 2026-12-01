import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useQueryClient } from '@tanstack/vue-query'
import { createReservation } from '@/api/modules/reservation'
import type { ReservationCreateParams } from '@/api/types/reservation'
import { useMessage } from 'naive-ui'
import { RESERVATION_COMPOSABLE_TEXT } from '@/constants/reservation'

export function useReservation() {
  const router = useRouter()
  const message = useMessage()
  const queryClient = useQueryClient()
  const submitting = ref(false)

  async function submit(params: ReservationCreateParams) {
    submitting.value = true
    try {
      await createReservation(params)
      message.success(RESERVATION_COMPOSABLE_TEXT.submitSuccess)
      await queryClient.invalidateQueries({ queryKey: ['reservations'] })
      router.push('/my-reservations')
    } catch (error) {
      message.error(error instanceof Error ? error.message : RESERVATION_COMPOSABLE_TEXT.submitFailed)
    } finally {
      submitting.value = false
    }
  }

  return { submit, submitting }
}
