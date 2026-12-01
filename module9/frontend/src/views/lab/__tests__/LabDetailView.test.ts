import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import LabDetailView from '../LabDetailView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))
vi.mock('@/composables/useOverlayScrollLock', () => ({ useOverlayScrollLock: () => ({ lock: vi.fn(), unlock: vi.fn() }) }))
vi.mock('@/composables/usePermission', () => ({ usePermission: () => ({ hasRole: () => true }) }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn(), back: vi.fn() }), useRoute: () => ({ params: { id: '1' }, path: '/admin/labs/1' }) }
})

vi.mock('@/api/modules/lab', () => ({
  getLabDetail: vi.fn(),
  updateLab: vi.fn(),
  deleteLab: vi.fn(),
  getLabCalendar: vi.fn().mockResolvedValue({ data: { data: [] } }),
  createLabClosure: vi.fn(),
}))
vi.mock('@/api/modules/equipment', () => ({ getEquipmentList: vi.fn() }))
vi.mock('@/api/modules/user', () => ({ getUserList: vi.fn() }))
vi.mock('@/components/equipment/EquipmentCard.vue', () => ({ default: { template: '<div class="eq-card" />' } }))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: ref({
        id: 1,
        name: '化学实验室',
        building: 'B栋',
        roomNumber: '201',
        floor: 2,
        status: 'open',
        labType: 'shared',
        openTime: '08:00',
        closeTime: '22:00',
        capacity: 40,
        equipmentCount: 8,
        manager: '李老师',
        managerId: 2,
        description: '高级化学实验室',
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
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show', 'size'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status', 'title', 'description'] },
  NModal: { name: 'NModal', template: '<div v-if="show"><slot /><slot name="footer" /></div>', props: ['show', 'preset', 'title'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model'] },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'type', 'placeholder'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn(), warning: vi.fn() }),
  useDialog: () => ({ warning: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('LabDetailView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders lab name and details', () => {
    const wrapper = mount(LabDetailView)
    expect(wrapper.text()).toContain('化学实验室')
    expect(wrapper.text()).toContain('B栋')
  })

  it('renders admin action buttons', () => {
    const wrapper = mount(LabDetailView)
    expect(wrapper.text()).toContain('编辑')
    expect(wrapper.text()).toContain('删除')
  })
})
