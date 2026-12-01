import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import EquipmentFormView from '../EquipmentFormView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn(), back: vi.fn() }), useRoute: () => ({ params: { id: '1' }, path: '/admin/equipment/1/edit' }) }
})

vi.mock('@/api/modules/equipment', () => ({ getEquipmentDetail: vi.fn(), createEquipment: vi.fn(), updateEquipment: vi.fn() }))
vi.mock('@/api/modules/lab', () => ({ getLabList: vi.fn() }))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: ref({ id: 1, name: '示波器', labId: 1, category: '电子', status: 'available' }),
      isLoading: ref(false),
      isError: ref(false),
    }),
    useMutation: (config: { onSuccess?: () => void }) => ({
      mutateAsync: vi.fn().mockImplementation(() => { config.onSuccess?.(); return Promise.resolve() }),
      isPending: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'loading'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model', 'rules'], methods: { validate: () => Promise.resolve() } },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'type', 'placeholder'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options'] },
  NDatePicker: { name: 'NDatePicker', template: '<input type="date" />', props: ['value', 'type'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('EquipmentFormView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders form elements', () => {
    const wrapper = mount(EquipmentFormView)
    expect(wrapper.find('form').exists()).toBe(true)
  })

  it('renders submit button', () => {
    const wrapper = mount(EquipmentFormView)
    expect(wrapper.findAll('button').length).toBeGreaterThan(0)
  })
})
