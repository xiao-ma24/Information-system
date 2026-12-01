import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import RulesManageView from '../RulesManageView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))
vi.mock('@/composables/useOverlayScrollLock', () => ({ useOverlayScrollLock: () => ({ lock: vi.fn(), unlock: vi.fn() }) }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn() }) }
})

vi.mock('@/api/modules/rules', () => ({ getRuleList: vi.fn(), createRule: vi.fn(), updateRule: vi.fn(), deleteRule: vi.fn(), toggleRule: vi.fn() }))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: ref({ records: [{ id: 1, name: '基础规则', enabled: true, maxDailyReservations: 3, maxDuration: 4, minAdvanceHours: 2, scoreDeduction: 10, targetRole: 'student' }], total: 1 }),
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
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'size', 'loading'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'placeholder'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value'] },
  NSwitch: { name: 'NSwitch', template: '<input type="checkbox" />', props: ['value'] },
  NModal: { name: 'NModal', template: '<div v-if="show"><slot /><slot name="footer" /></div>', props: ['show'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model', 'rules'] },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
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

describe('RulesManageView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders rules list', () => {
    const wrapper = mount(RulesManageView)
    expect(wrapper.text()).toContain('基础规则')
  })

  it('renders create button', () => {
    const wrapper = mount(RulesManageView)
    expect(wrapper.findAll('button').length).toBeGreaterThan(0)
  })
})
