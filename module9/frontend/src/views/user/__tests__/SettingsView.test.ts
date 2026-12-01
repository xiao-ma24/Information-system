import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import SettingsView from '../SettingsView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))

vi.mock('@/api/modules/notification', () => ({
  getNotificationSubscriptions: vi.fn(),
  updateNotificationSubscriptions: vi.fn(),
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: ref({ data: { data: { submit: true, approve: true, reject: true, modify: true, cancel: true, 'check-in': true, 'check-out': true, lock: true, unlock: true } } }),
      isLoading: ref(false),
      isError: ref(false),
    }),
    useMutation: (config: { onSuccess?: () => void }) => ({
      mutate: () => config.onSuccess?.(),
      isPending: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NSwitch: { name: 'NSwitch', template: '<input type="checkbox" />', props: ['value'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', () => new Proxy({}, { get: (_, name) => ({ name, template: '<svg />' }) }))

describe('SettingsView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    useAuthStore().user = { id: 1, username: 'admin', realName: '管理员', email: '', phone: '', role: 'admin', department: '', creditScore: 100, status: 'active', createdAt: '', permissions: [] }
  })

  it('renders notification subscription toggles', () => {
    const wrapper = mount(SettingsView)
    expect(wrapper.findAll('input[type="checkbox"]').length).toBeGreaterThanOrEqual(1)
  })

  it('renders subscription labels', () => {
    const wrapper = mount(SettingsView)
    expect(wrapper.text()).toContain('预约提交')
  })
})
