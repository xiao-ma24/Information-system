import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import OrderDetailView from '../OrderDetailView.vue'
import { useAuthStore } from '@/stores/auth'

const mockSubmitReview = vi.fn().mockResolvedValue({ data: { code: 200 } })

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: () => ({ init: vi.fn() }) }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn(), back: vi.fn() }), useRoute: () => ({ params: { id: '1' }, path: '/admin/reviews/1' }) }
})

vi.mock('@/api/modules/equipment', () => ({
  getEquipmentList: vi.fn().mockResolvedValue({
    data: {
      data: {
        records: [{ id: 3, name: '示波器', model: 'DSO-X3054A', status: 'available' }],
        total: 1,
      },
    },
  }),
}))

vi.mock('@/api/modules/lab', () => ({
  getLabDetail: vi.fn().mockResolvedValue({
    data: {
      data: {
        id: 2,
        name: '电子工程开放实验室',
        location: '理工楼B区2楼205室',
        capacity: 25,
        openTime: '08:00',
        closeTime: '20:00',
        labType: 'shared',
      },
    },
  }),
  getLabCalendar: vi.fn().mockResolvedValue({ data: { data: [] } }),
}))

vi.mock('@/api/modules/reservation', () => ({
  getReservation: vi.fn(),
  getRescheduleList: vi.fn().mockResolvedValue({ data: { data: { records: [], total: 0 } } }),
  reviewReschedule: vi.fn(),
  submitReschedule: vi.fn(),
  withdrawReschedule: vi.fn(),
}))

vi.mock('@/api/modules/review', () => ({
  getOrderByReservation: vi.fn(),
  submitReview: (...args: unknown[]) => mockSubmitReview(...args),
}))

vi.mock('@/utils/date', () => ({ formatDateTime: (v: string) => v, getRelativeTime: () => '刚刚' }))

const mockReservationData = ref({
  id: 1,
  labId: 2,
  status: 'pending',
  equipmentName: '示波器',
  labName: '电子工程开放实验室',
  userName: '张三',
  date: '2026-03-01',
  startTime: '10:00',
  endTime: '11:00',
  purpose: '信号电路实验',
  participants: 2,
  createdAt: '2026-02-28 10:00:00',
  updatedAt: '2026-02-28 10:00:00',
})

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: mockReservationData,
      isLoading: ref(false),
      isError: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'size', 'loading', 'secondary'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type', 'size'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn(), warning: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('OrderDetailView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('prominently displays applied laboratory name and equipment detail', async () => {
    const wrapper = mount(OrderDetailView)
    await flushPromises()
    expect(wrapper.text()).toContain('被申请的实验室')
    expect(wrapper.text()).toContain('电子工程开放实验室')
    expect(wrapper.text()).toContain('示波器')
  })

  it('allows admin to submit review decision after inspecting details', async () => {
    const authStore = useAuthStore()
    authStore.user = { id: 1, username: 'admin', role: 'admin', status: 'active' } as never

    const wrapper = mount(OrderDetailView)
    await flushPromises()

    expect(wrapper.text()).toContain('预约审核处理')
    const submitBtn = wrapper.findAll('button').find((b) => b.text().includes('确认提交审核'))
    expect(submitBtn).toBeDefined()
    await submitBtn!.trigger('click')
    expect(mockSubmitReview).toHaveBeenCalledWith({
      reservationId: 1,
      action: 'approve',
      comment: undefined,
    })
  })
})
