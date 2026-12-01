import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import StudentDashboard from '../StudentDashboard.vue'

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn() }) }
})

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQuery: () => ({
      data: ref({ records: [], total: 0 }),
      isLoading: ref(false),
      isError: ref(false),
    }),
  }
})

vi.mock('@/api/modules/reservation', () => ({ getReservationList: vi.fn() }))
vi.mock('@/api/modules/equipment', () => ({ getEquipmentList: vi.fn() }))
vi.mock('@/components/reservation/ReservationCard.vue', () => ({ default: { template: '<div />' } }))
vi.mock('@/components/equipment/EquipmentCard.vue', () => ({ default: { template: '<div />' } }))

vi.mock('naive-ui', () => ({
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size', 'color'] },
  NButton: { name: 'NButton', template: '<button><slot /></button>', props: ['type', 'ghost', 'text', 'size', 'block'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status', 'title', 'description'] },
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('StudentDashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    const auth = useAuthStore()
    auth.user = { id: 2, username: 'stu', realName: '张三', email: '', phone: '', role: 'student', department: '', creditScore: 100, status: 'active', createdAt: '', permissions: [] }
  })

  it('renders student greeting', () => {
    const wrapper = mount(StudentDashboard)
    expect(wrapper.text()).toContain('张三')
  })

  it('shows empty state when no reservations', () => {
    const wrapper = mount(StudentDashboard)
    expect(wrapper.text()).toContain('暂无预约记录')
  })
})
