import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import MyReservationsView from '../MyReservationsView.vue'
import type { Reservation } from '@/api/types/reservation'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))

const mockPush = vi.fn()
const mockSuccess = vi.fn()
const mockInvalidateQueries = vi.fn()
const mockMutate = vi.fn()
const mockUseQuery = vi.fn()

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: mockPush }) }
})

vi.mock('@/api/modules/reservation', () => ({ getReservationList: vi.fn(), cancelReservation: vi.fn() }))
vi.mock('@/components/reservation/ReservationCard.vue', () => ({
  default: {
    name: 'ReservationCard',
    props: ['reservation'],
    emits: ['cancel', 'detail'],
    template: `
      <div class="res-card">
        <span class="reservation-name">{{ reservation.equipmentName }}</span>
        <button class="detail-btn" @click="$emit('detail', reservation.id)">detail</button>
        <button class="cancel-btn" @click="$emit('cancel', reservation.id)">cancel</button>
      </div>
    `,
  },
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: mockInvalidateQueries }),
    useQuery: (...args: unknown[]) => mockUseQuery(...args),
    useMutation: (config: { onSuccess?: () => void }) => ({
      mutate: (id: number) => {
        mockMutate(id)
        config.onSuccess?.()
      },
      isPending: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options'] },
  NPopconfirm: { name: 'NPopconfirm', template: '<div><slot /><slot name="trigger" /></div>' },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div>{{ title }}{{ description }}</div>', props: ['status', 'title', 'description'] },
  NPagination: { name: 'NPagination', template: '<div />', props: ['page', 'pageCount'] },
  useMessage: () => ({ success: mockSuccess }),
  useDialog: () => ({ warning: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('MyReservationsView', () => {
  const reservation: Reservation = {
    id: 1,
    userId: 1,
    userName: '学生',
    equipmentId: 10,
    equipmentName: '显微镜',
    labName: '实验室A',
    date: '2026-03-01',
    startTime: '09:00',
    endTime: '10:00',
    purpose: '课程实验',
    participants: 2,
    status: 'pending',
    createdAt: '2026-03-01 09:00:00',
    updatedAt: '2026-03-01 09:00:00',
  }

  function arrangeQuery(options?: {
    records?: Reservation[]
    total?: number
    isError?: boolean
  }) {
    mockUseQuery.mockReset()
    mockUseQuery.mockReturnValue({
      data: ref({
        records: options?.records ?? [reservation],
        total: options?.total ?? (options?.records ? options.records.length : 1),
        page: 1,
        size: 10,
        pages: 1,
      }),
      isLoading: ref(false),
      isError: ref(options?.isError ?? false),
    })
  }

  function createWrapper() {
    return mount(MyReservationsView)
  }

  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    arrangeQuery()
    useAuthStore().user = {
      id: 1,
      username: 'stu',
      realName: '学生',
      email: '',
      phone: '',
      role: 'student',
      department: '',
      creditScore: 100,
      status: 'active',
      createdAt: '',
      permissions: [],
    }
  })

  it('renders reservation cards', () => {
    const wrapper = createWrapper()
    expect(wrapper.find('.res-card').exists()).toBe(true)
    expect(wrapper.text()).toContain('显微镜')
  })

  it('navigates to detail page when reservation card emits detail', async () => {
    const wrapper = createWrapper()
    await wrapper.get('.detail-btn').trigger('click')
    expect(mockPush).toHaveBeenCalledWith('/my-reservations/1')
  })

  it('cancels reservation and refreshes the query', async () => {
    const wrapper = createWrapper()
    await wrapper.get('.cancel-btn').trigger('click')

    expect(mockMutate).toHaveBeenCalledWith(1)
    expect(mockSuccess).toHaveBeenCalledWith('预约已取消')
    expect(mockInvalidateQueries).toHaveBeenCalledWith({ queryKey: ['reservations'] })
  })

  it('renders empty state and links to labs page', async () => {
    arrangeQuery({ records: [], total: 0 })
    const wrapper = createWrapper()

    expect(wrapper.text()).toContain('暂无预约记录')
    await wrapper.get('button').trigger('click')
    expect(mockPush).toHaveBeenCalledWith('/labs')
  })

  it('renders error result when list loading fails', () => {
    arrangeQuery({ isError: true })
    const wrapper = createWrapper()

    expect(wrapper.text()).toContain('加载失败')
    expect(wrapper.text()).toContain('无法获取预约列表，请稍后重试')
  })
})
