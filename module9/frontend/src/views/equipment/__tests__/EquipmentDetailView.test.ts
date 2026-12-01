import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import EquipmentDetailView from '../EquipmentDetailView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))
vi.mock('@/composables/usePermission', () => ({ usePermission: () => ({ hasRole: () => true }) }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn(), back: vi.fn() }), useRoute: () => ({ params: { id: '1' }, path: '/admin/equipment/1' }) }
})

vi.mock('@/api/modules/equipment', () => ({
  getEquipmentDetail: vi.fn(),
  deleteEquipment: vi.fn(),
  getEquipmentConfig: vi.fn().mockResolvedValue({ data: { data: null } }),
  saveEquipmentConfig: vi.fn(),
  transitionEquipmentState: vi.fn(),
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: ref({ id: 1, name: '示波器X1', status: 'available', category: '电子', model: 'DS1054Z', labName: '电子实验室' }),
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
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn() }),
  useDialog: () => ({ warning: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('EquipmentDetailView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders equipment name', () => {
    const wrapper = mount(EquipmentDetailView)
    expect(wrapper.text()).toContain('示波器X1')
  })

  it('renders admin action buttons', () => {
    const wrapper = mount(EquipmentDetailView)
    expect(wrapper.findAll('button').length).toBeGreaterThan(0)
  })
})
