import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import EquipmentListView from '../EquipmentListView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))
vi.mock('@vueuse/core', () => ({ refDebounced: (v: unknown) => v }))
vi.mock('@/composables/usePermission', () => ({ usePermission: () => ({ hasRole: () => true }) }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn() }), useRoute: () => ({ path: '/admin/equipment', query: {} }) }
})

vi.mock('@/api/modules/equipment', () => ({
  getEquipmentList: vi.fn(),
  getDueReplacementEquipments: vi.fn(),
}))
vi.mock('@/components/equipment/EquipmentCard.vue', () => ({ default: { template: '<div class="eq-card">Card</div>' } }))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQuery: () => ({
      data: ref({ records: [{ id: 1, name: '显微镜', status: 'available', category: '光学' }], total: 1, page: 1, size: 12, pages: 1 }),
      isLoading: ref(false),
      isError: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NAlert: { name: 'NAlert', template: '<div><slot /></div>', props: ['type', 'bordered'] },
  NButton: { name: 'NButton', template: '<button><slot /></button>', props: ['type'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'placeholder'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NSwitch: { name: 'NSwitch', template: '<input type="checkbox" />', props: ['value'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status'] },
  NPagination: { name: 'NPagination', template: '<div />', props: ['page', 'pageCount'] },
  useMessage: () => ({ success: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('EquipmentListView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders equipment cards', () => {
    const wrapper = mount(EquipmentListView)
    expect(wrapper.find('.eq-card').exists()).toBe(true)
  })

  it('renders page title', () => {
    const wrapper = mount(EquipmentListView)
    expect(wrapper.text()).toContain('设备')
  })
})
