import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref, unref } from 'vue'
import SoftwareListView from '../SoftwareListView.vue'

const mockPush = vi.fn()

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: mockPush }),
  }
})

vi.mock('@/api/modules/lab', () => ({ getLabList: vi.fn() }))
vi.mock('@/api/modules/software', () => ({
  getSoftwareList: vi.fn(),
  createSoftware: vi.fn(),
  updateSoftware: vi.fn(),
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: (opts: { queryKey: unknown }) => {
      const rawKey = unref(opts.queryKey) as unknown[]
      const keyStr = Array.isArray(rawKey) ? rawKey.map((k) => (typeof k === 'string' ? k : '')).join(':') : ''
      if (keyStr.includes('software')) {
        return {
          data: ref({
            records: [
              {
                id: 1,
                name: 'Wind 金融终端（高校版）',
                version: '24.10.2',
                category: '金融经管软件',
                publisher: '万得信息技术股份有限公司',
                status: 'due_soon',
                updateAlert: true,
                nextUpdateDate: '2026-12-01',
                deployedLabs: [{ id: 6, name: '金融证券交易模拟机房', location: '经管楼210' }],
              },
            ],
            total: 1,
          }),
          isLoading: ref(false),
          isError: ref(false),
        }
      }
      return {
        data: ref({ records: [], total: 0 }),
        isLoading: ref(false),
        isError: ref(false),
      }
    },
    useMutation: () => ({
      mutate: vi.fn(),
      isPending: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'size'], emits: ['click'] },
  NDatePicker: { name: 'NDatePicker', template: '<input />' },
  NForm: { name: 'NForm', template: '<form><slot /></form>' },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>' },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NInput: { name: 'NInput', template: '<input />' },
  NModal: { name: 'NModal', template: '<div v-if="show"><slot /><slot name="footer" /></div>', props: ['show'] },
  NPagination: { name: 'NPagination', template: '<div />' },
  NResult: { name: 'NResult', template: '<div />' },
  NSelect: { name: 'NSelect', template: '<select />' },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NSwitch: { name: 'NSwitch', template: '<input type="checkbox" />' },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type', 'size'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn(), warning: vi.fn() }),
}))

describe('SoftwareListView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders minimalist software catalog cards with status and detail button', () => {
    const wrapper = mount(SoftwareListView)
    expect(wrapper.text()).toContain('软件管理')
    expect(wrapper.text()).toContain('Wind 金融终端（高校版）')
    expect(wrapper.text()).toContain('临近更新')
    expect(wrapper.text()).toContain('已部署 1 间实验室')
    expect(wrapper.text()).toContain('查看详情')
  })
})
