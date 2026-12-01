import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import RentalListView from '../RentalListView.vue'

const mockPush = vi.fn()

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: mockPush }),
  }
})

vi.mock('@/api/modules/rental', () => ({
  getRentalList: vi.fn(),
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQuery: () => ({
      data: ref({
        records: [
          {
            id: 101,
            contractNo: 'RNT-20261125-001',
            externalOrg: '华测半导体技术有限公司',
            contactName: '王工',
            contactPhone: '13900001111',
            labName: '光学精密实验室',
            date: '2026-12-01',
            startTime: '09:00',
            endTime: '12:00',
            amount: 2400,
            paymentStatus: 'paid',
            status: 'active',
            reservationStatus: 'approved',
          },
        ],
        total: 1,
      }),
      isLoading: ref(false),
      isError: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'size'], emits: ['click'] },
  NDatePicker: { name: 'NDatePicker', template: '<input />', props: ['formattedValue', 'type', 'clearable'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'placeholder', 'clearable'] },
  NPagination: { name: 'NPagination', template: '<div />', props: ['page', 'pageCount'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status', 'title', 'description'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options', 'placeholder', 'clearable'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type', 'size', 'bordered'] },
}))

describe('RentalListView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders external rental organization name and status tags cleanly', () => {
    const wrapper = mount(RentalListView)
    expect(wrapper.text()).toContain('华测半导体技术有限公司')
    expect(wrapper.text()).toContain('已付款')
    expect(wrapper.text()).not.toContain('王工')
  })

  it('navigates to rental creation form when clicking create button', async () => {
    const wrapper = mount(RentalListView)
    const createBtn = wrapper.findAll('button').find((b) => b.text().includes('办理租借'))
    expect(createBtn).toBeDefined()
    await createBtn!.trigger('click')
    expect(mockPush).toHaveBeenCalledWith('/admin/rentals/create')
  })
})
