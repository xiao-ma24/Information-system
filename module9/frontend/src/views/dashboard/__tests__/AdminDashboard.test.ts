import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import AdminDashboard from '../AdminDashboard.vue'

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn() }) }
})

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQuery: () => ({
      data: ref({ data: { data: { pendingReviews: 3, totalEquipment: 10, todayReservations: 5, totalUsers: 20, equipmentByStatus: {} } } }),
      isLoading: ref(false),
      isError: ref(false),
    }),
  }
})

vi.mock('@/api/modules/dashboard', () => ({ getDashboardStatistics: vi.fn() }))
vi.mock('@/api/modules/review', () => ({ getPendingReviews: vi.fn() }))
vi.mock('@/api/modules/reservation', () => ({ getReservationList: vi.fn() }))
vi.mock('@/utils/date', () => ({ formatDate: () => '2026-02-25', getRelativeTime: () => '刚刚' }))

vi.mock('naive-ui', () => ({
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size', 'color', 'component'] },
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'secondary', 'ghost', 'text'], emits: ['click'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type', 'size', 'bordered'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show', 'size'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status', 'title', 'description'] },
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('AdminDashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    const auth = useAuthStore()
    auth.user = { id: 1, username: 'admin', realName: '管理员', email: '', phone: '', role: 'admin', department: '', creditScore: 100, status: 'active', createdAt: '', permissions: [] }
  })

  it('renders admin greeting with realName', () => {
    const wrapper = mount(AdminDashboard)
    expect(wrapper.text()).toContain('管理员')
  })

  it('renders quick action buttons', () => {
    const wrapper = mount(AdminDashboard)
    expect(wrapper.text()).toContain('预约审核')
    expect(wrapper.text()).toContain('添加设备')
    expect(wrapper.text()).toContain('实验室管理')
  })
})
