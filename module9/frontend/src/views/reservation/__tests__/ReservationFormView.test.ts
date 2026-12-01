import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import ReservationFormView from '../ReservationFormView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))

const mockPush = vi.fn()
const mockBack = vi.fn()
const mockSubmit = vi.fn()
const mockWarning = vi.fn()
const mockValidate = vi.fn()
const mockRoute = {
  query: {
    equipmentId: '1',
    date: '2026-03-01',
    startTime: '10:00',
    endTime: '11:00',
  } as Record<string, string>,
}

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: mockPush, back: mockBack }),
    useRoute: () => mockRoute,
  }
})

vi.mock('@/composables/useReservation', () => ({
  useReservation: () => ({
    submit: mockSubmit,
    submitting: ref(false),
  }),
}))

vi.mock('naive-ui', () => ({
  NButton: {
    name: 'NButton',
    template: '<button @click="$emit(\'click\')"><slot /></button>',
    props: ['type', 'loading', 'disabled'],
    emits: ['click'],
  },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'type', 'placeholder'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value', 'min', 'max'] },
  NForm: {
    name: 'NForm',
    template: '<form><slot /></form>',
    props: ['model', 'rules'],
    methods: { validate: (...args: unknown[]) => mockValidate(...args) },
  },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
  useMessage: () => ({ warning: mockWarning, success: vi.fn(), error: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('ReservationFormView', () => {
  function createWrapper() {
    return mount(ReservationFormView)
  }

  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    mockValidate.mockResolvedValue(undefined)
    mockRoute.query = {
      equipmentId: '1',
      date: '2026-03-01',
      startTime: '10:00',
      endTime: '11:00',
    }
  })

  it('renders selected period from route query on mount', async () => {
    const wrapper = createWrapper()
    await Promise.resolve()
    expect(wrapper.text()).toContain('2026-03-01 10:00 - 11:00')
  })

  it('submits normalized reservation payload', async () => {
    const wrapper = createWrapper()
    await Promise.resolve()

    const vm = wrapper.vm as {
      model: {
        purpose: string
        participants: number
        remark: string
      }
      handleSubmit: () => Promise<void>
    }
    vm.model.purpose = '课程实验'
    vm.model.participants = 3
    vm.model.remark = ''

    await vm.handleSubmit()

    expect(mockSubmit).toHaveBeenCalledWith({
      equipmentId: 1,
      date: '2026-03-01',
      startTime: '10:00',
      endTime: '11:00',
      purpose: '课程实验',
      participants: 3,
      remark: undefined,
    })
  })

  it('warns when route params are missing', async () => {
    mockRoute.query = {}
    const wrapper = createWrapper()
    await Promise.resolve()

    await (wrapper.vm as { handleSubmit: () => Promise<void> }).handleSubmit()

    expect(mockWarning).toHaveBeenCalledWith('缺少必要参数，请从设备预约页面进入')
    expect(mockSubmit).not.toHaveBeenCalled()
  })

  it('does not submit when form validation fails', async () => {
    mockValidate.mockRejectedValue(new Error('invalid'))
    const wrapper = createWrapper()
    await Promise.resolve()

    await (wrapper.vm as { handleSubmit: () => Promise<void> }).handleSubmit()

    expect(mockSubmit).not.toHaveBeenCalled()
  })
})
