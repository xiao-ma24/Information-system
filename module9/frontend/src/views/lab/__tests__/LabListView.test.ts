import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import LabListView from '../LabListView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))
vi.mock('@/composables/useOverlayScrollLock', () => ({ useOverlayScrollLock: () => ({ lock: vi.fn(), unlock: vi.fn() }) }))
vi.mock('@vueuse/core', () => ({ refDebounced: (v: unknown) => v }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn() }), useRoute: () => ({ path: '/admin/labs' }) }
})

vi.mock('@/composables/usePermission', () => ({ usePermission: () => ({ hasRole: () => true }) }))
vi.mock('@/api/modules/lab', () => ({
  getLabList: vi.fn(),
  searchLabs: vi.fn(),
  createLab: vi.fn(),
  updateLab: vi.fn(),
}))
vi.mock('@/api/modules/user', () => ({ getUserList: vi.fn() }))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: ref({
        records: [
          {
            id: 1,
            name: '物理实验室',
            building: 'A栋',
            roomNumber: '101',
            floor: 3,
            status: 'open',
            labType: 'shared',
            openTime: '08:00',
            closeTime: '22:00',
            capacity: 30,
            equipmentCount: 5,
            manager: '张老师',
            managerId: 1,
          },
        ],
        total: 1,
      }),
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
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'loading'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size', 'color'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'placeholder', 'clearable', 'bordered'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value', 'min', 'max'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options', 'placeholder', 'filterable', 'clearable'] },
  NModal: { name: 'NModal', template: '<div v-if="show"><slot /><slot name="footer" /></div>', props: ['show', 'preset', 'title'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model', 'rules'] },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status', 'title', 'description'] },
  NPagination: { name: 'NPagination', template: '<div />', props: ['page', 'pageCount'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('LabListView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders lab cards from query data', () => {
    const wrapper = mount(LabListView)
    expect(wrapper.text()).toContain('物理实验室')
    expect(wrapper.text()).toContain('A栋')
  })

  it('renders status filter buttons', () => {
    const wrapper = mount(LabListView)
    expect(wrapper.findAll('button').length).toBeGreaterThan(0)
  })

  it('renders create button for admin', () => {
    const wrapper = mount(LabListView)
    expect(wrapper.text()).toContain('新建实验室')
  })
})
