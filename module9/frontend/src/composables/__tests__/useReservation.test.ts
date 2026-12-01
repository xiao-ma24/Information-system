import { setActivePinia, createPinia } from 'pinia'
import { useReservation } from '../useReservation'
import type { ReservationCreateParams } from '@/api/types/reservation'
import { RESERVATION_COMPOSABLE_TEXT } from '@/constants/reservation'

const mockPush = vi.fn()
const mockSuccess = vi.fn()
const mockError = vi.fn()

vi.mock('vue-router', () => ({
  useRouter: () => ({ push: mockPush }),
}))

vi.mock('naive-ui', () => ({
  useMessage: () => ({ success: mockSuccess, error: mockError }),
}))

const mockCreateReservation = vi.fn()

vi.mock('@/api/modules/reservation', () => ({
  createReservation: (...args: unknown[]) => mockCreateReservation(...args),
}))

const mockInvalidateQueries = vi.fn()

vi.mock('@tanstack/vue-query', () => ({
  useQueryClient: () => ({ invalidateQueries: mockInvalidateQueries }),
}))

const validParams: ReservationCreateParams = {
  equipmentId: 1,
  date: '2026-03-01',
  startTime: '09:00',
  endTime: '11:00',
  purpose: 'Physics experiment',
  participants: 3,
}

describe('useReservation', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  describe('submit', () => {
    it('calls createReservation with the provided params', async () => {
      mockCreateReservation.mockResolvedValue({})

      const { submit } = useReservation()
      await submit(validParams)

      expect(mockCreateReservation).toHaveBeenCalledWith(validParams)
    })

    it('shows success message and navigates to my-reservations on success', async () => {
      mockCreateReservation.mockResolvedValue({})

      const { submit } = useReservation()
      await submit(validParams)

      expect(mockSuccess).toHaveBeenCalledWith(RESERVATION_COMPOSABLE_TEXT.submitSuccess)
      expect(mockPush).toHaveBeenCalledWith('/my-reservations')
    })

    it('shows error message with error.message on failure', async () => {
      mockCreateReservation.mockRejectedValue(new Error('Time slot conflict'))

      const { submit } = useReservation()
      await submit(validParams)

      expect(mockError).toHaveBeenCalledWith('Time slot conflict')
      expect(mockPush).not.toHaveBeenCalled()
    })

    it('shows default error message for non-Error exceptions', async () => {
      mockCreateReservation.mockRejectedValue('unknown error')

      const { submit } = useReservation()
      await submit(validParams)

      expect(mockError).toHaveBeenCalledWith(RESERVATION_COMPOSABLE_TEXT.submitFailed)
    })
  })

  describe('submitting state', () => {
    it('is false initially', () => {
      const { submitting } = useReservation()
      expect(submitting.value).toBe(false)
    })

    it('is true while submit is in progress', async () => {
      let resolvePromise!: () => void
      mockCreateReservation.mockReturnValue(
        new Promise<void>((resolve) => {
          resolvePromise = resolve
        })
      )

      const { submit, submitting } = useReservation()
      const promise = submit(validParams)

      expect(submitting.value).toBe(true)

      resolvePromise()
      await promise

      expect(submitting.value).toBe(false)
    })

    it('resets to false after failure', async () => {
      mockCreateReservation.mockRejectedValue(new Error('fail'))

      const { submit, submitting } = useReservation()
      await submit(validParams)

      expect(submitting.value).toBe(false)
    })
  })
})
