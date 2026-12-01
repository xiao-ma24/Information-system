import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import CreditManageView from '../CreditManageView.vue'

vi.mock('@/composables/useOverlayScrollLock', () => ({ useOverlayScrollLock: () => ({ lock: vi.fn(), unlock: vi.fn() }) }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: vi.fn(), back: vi.fn() }), useRoute: () => ({ params: { id: '1' } }) }
})

vi.mock('@/api/modules/user', () => ({ getUser: vi.fn(), getCreditRecords: vi.fn(), adjustCredit: vi.fn() }))
vi.mock('@/utils/date', () => ({ formatDateTime: (v: string) => v }))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: ref({ id: 1, username: 'stu1', realName: '张三', creditScore: 90 }),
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
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'size', 'loading'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NDataTable: { name: 'NDataTable', template: '<table />', props: ['columns', 'data', 'loading'] },
  NModal: { name: 'NModal', template: '<div v-if="show"><slot /></div>', props: ['show'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model', 'rules'], methods: { validate: () => Promise.resolve() } },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'placeholder'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('CreditManageView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders user credit info', () => {
    const wrapper = mount(CreditManageView)
    expect(wrapper.text()).toContain('张三')
  })

  it('renders adjust credit button', () => {
    const wrapper = mount(CreditManageView)
    expect(wrapper.findAll('button').length).toBeGreaterThan(0)
  })
})
