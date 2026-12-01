import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import ReservationCalendarView from '../ReservationCalendarView.vue'
import type { Equipment } from '@/api/types/equipment'
import type { TimeSlot } from '@/api/types/reservation'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))

const mockPush = vi.fn()
const mockBack = vi.fn()
const mockWarning = vi.fn()
const mockError = vi.fn()
const mockUseQuery = vi.fn()
const mockRoute = {
  params: { equipmentId: '1' },
  path: '/reservation/1',
}

const equipment = {
  id: 1,
  name: '示波器',
  model: 'DS1054Z',
  serialNumber: 'SN-001',
  category: '电子设备',
  labId: 1,
  labName: '电子实验室',
  status: 'available',
  createdAt: '2026-03-01 10:00:00',
} satisfies Equipment

const slots: TimeSlot[] = [
  { startTime: '09:00', endTime: '10:00', available: true },
  { startTime: '10:00', endTime: '11:00', available: true },
  { startTime: '11:00', endTime: '12:00', available: true },
]

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: mockPush, back: mockBack }),
    useRoute: () => mockRoute,
  }
})

vi.mock('@/api/modules/equipment', () => ({ getEquipmentDetail: vi.fn() }))
vi.mock('@/api/modules/reservation', () => ({ getTimeSlots: vi.fn() }))
vi.mock('@/components/common/StatusBadge.vue', () => ({
  default: {
    name: 'StatusBadge',
    props: ['status'],
    template: '<div class="status-badge">{{ status }}</div>',
  },
}))
vi.mock('@/components/reservation/TimeSlotGrid.vue', () => ({
  default: {
    name: 'TimeSlotGrid',
    props: ['slots', 'selectedSlots'],
    emits: ['update:selectedSlots'],
    template: '<div class="time-grid" />',
  },
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQuery: (...args: unknown[]) => mockUseQuery(...args),
  }
})

vi.mock('naive-ui', () => ({
  NButton: {
    name: 'NButton',
    template: '<button @click="$emit(\'click\')"><slot /></button>',
    props: ['type', 'disabled'],
    emits: ['click'],
  },
  NDatePicker: {
    name: 'NDatePicker',
    template: '<button data-testid="date-picker"><slot /></button>',
    props: ['value', 'type', 'isDateDisabled'],
  },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div>{{ title }}{{ description }}</div>', props: ['status', 'title', 'description'] },
  useMessage: () => ({ warning: mockWarning, error: mockError }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('ReservationCalendarView', () => {
  function arrangeQueries(options?: {
    equipmentData?: Equipment | null
    timeSlotsData?: TimeSlot[]
    equipmentError?: boolean
    slotsError?: boolean
  }) {
    mockUseQuery.mockReset()
    mockUseQuery
      .mockReturnValueOnce({
        data: ref(options?.equipmentData ?? equipment),
        isLoading: ref(false),
        isError: ref(options?.equipmentError ?? false),
      })
      .mockReturnValueOnce({
        data: ref(options?.timeSlotsData ?? slots),
        isLoading: ref(false),
        isError: ref(options?.slotsError ?? false),
      })
  }

  function createWrapper() {
    return mount(ReservationCalendarView)
  }

  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    arrangeQueries()
  })

  it('renders equipment details from queries', () => {
    const wrapper = createWrapper()
    expect(wrapper.text()).toContain('预约：示波器')
    expect(wrapper.text()).toContain('DS1054Z')
    expect(wrapper.text()).toContain('电子实验室')
  })

  it('shows load failure state when either query fails', () => {
    arrangeQueries({ equipmentError: true })
    const wrapper = createWrapper()
    expect(wrapper.text()).toContain('加载失败')
    expect(wrapper.text()).toContain('无法获取预约信息，请稍后重试')
  })

  it('warns when submitting without selecting any time slots', async () => {
    const wrapper = createWrapper()
    await (wrapper.vm as { handleSubmit: () => Promise<void> }).handleSubmit()
    expect(mockWarning).toHaveBeenCalledWith('请选择预约时段')
  })

  it('errors when selected slots are not continuous', async () => {
    const wrapper = createWrapper()
    ;(wrapper.vm as { selectedSlots: string[] }).selectedSlots = ['09:00-10:00', '11:00-12:00']

    await (wrapper.vm as { handleSubmit: () => Promise<void> }).handleSubmit()

    expect(mockError).toHaveBeenCalledWith('请选择连续的预约时段')
    expect(mockPush).not.toHaveBeenCalled()
  })

  it('navigates to submit page when selected slots are continuous', async () => {
    const wrapper = createWrapper()
    ;(wrapper.vm as { selectedSlots: string[] }).selectedSlots = ['09:00-10:00', '10:00-11:00']

    await (wrapper.vm as { handleSubmit: () => Promise<void> }).handleSubmit()

    expect(mockPush).toHaveBeenCalledWith({
      path: '/reservation/submit',
      query: {
        equipmentId: '1',
        date: expect.any(String),
        startTime: '09:00',
        endTime: '11:00',
      },
    })
  })

  it('resets selected slots when date changes', () => {
    const wrapper = createWrapper()
    ;(wrapper.vm as { selectedSlots: string[] }).selectedSlots = ['09:00-10:00']

    ;(wrapper.vm as { handleDateChange: (value: number) => void }).handleDateChange(1710000000000)

    expect((wrapper.vm as { selectedSlots: string[] }).selectedSlots).toEqual([])
  })
})
