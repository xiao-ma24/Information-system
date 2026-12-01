import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore } from '@/stores/auth'
import UserProfileView from '../UserProfileView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))

vi.mock('@/api/modules/user', () => ({
  updateProfile: vi.fn(),
  changePassword: vi.fn(),
  uploadAvatar: vi.fn(),
  getUserStats: vi.fn().mockResolvedValue({ data: { data: { totalReservations: 10, completedReservations: 5, approvedReservations: 3, cancelledReservations: 1 } } }),
}))

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'loading'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model', 'rules'], methods: { validate: () => Promise.resolve() } },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'type', 'placeholder'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', () => new Proxy({}, { get: (_, name) => ({ name, template: '<svg />' }) }))

describe('UserProfileView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    useAuthStore().user = { id: 1, username: 'admin', realName: '管理员', email: 'a@b.com', phone: '13800138000', role: 'admin', department: '信息中心', creditScore: 100, status: 'active', createdAt: '2026-01-01', permissions: [] }
  })

  it('renders profile form', () => {
    const wrapper = mount(UserProfileView)
    expect(wrapper.find('form').exists()).toBe(true)
  })

  it('displays user realName', () => {
    const wrapper = mount(UserProfileView)
    expect(wrapper.text()).toContain('管理员')
  })
})
