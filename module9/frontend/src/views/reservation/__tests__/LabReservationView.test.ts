import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import LabReservationView from '../LabReservationView.vue'
import { useAuthStore } from '@/stores/auth'

const mockSubmit = vi.fn()

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: vi.fn(), back: vi.fn() }),
    useRoute: () => ({ query: {} }),
  }
})

vi.mock('@/composables/useReservation', () => ({
  useReservation: () => ({
    submit: mockSubmit,
    submitting: ref(false),
  }),
}))

vi.mock('@/api/modules/equipment', () => ({
  getEquipmentList: vi.fn().mockResolvedValue({
    data: {
      data: {
        records: [],
        total: 0,
      },
    },
  }),
}))

vi.mock('@/api/modules/lab', () => ({
  getLabList: vi.fn().mockResolvedValue({
    data: {
      data: {
        records: [
          {
            id: 1,
            name: '光学精密实验室',
            building: '理工楼A区',
            roomNumber: '301',
            labType: 'shared',
            status: 'open',
            capacity: 30,
            openTime: '08:00',
            closeTime: '22:00',
          },
          {
            id: 4,
            name: '分析化学科研实验室',
            building: '理工楼C区',
            roomNumber: '102',
            labType: 'research',
            status: 'open',
            capacity: 20,
            openTime: '08:30',
            closeTime: '18:00',
          },
        ],
        total: 2,
      },
    },
  }),
  getLabAvailability: vi.fn().mockResolvedValue({
    data: {
      data: {
        available: true,
        conflictReason: null,
      },
    },
  }),
}))

vi.mock('naive-ui', () => ({
  NAlert: { name: 'NAlert', template: '<div><slot /></div>', props: ['type', 'showIcon'] },
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'loading', 'disabled'], emits: ['click'] },
  NDatePicker: { name: 'NDatePicker', template: '<input />', props: ['formattedValue', 'type', 'isDateDisabled'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model', 'rules'] },
  NFormItem: { name: 'NFormItem', template: '<div class="form-item"><label>{{ label }}</label><slot /></div>', props: ['label', 'path'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'placeholder', 'type', 'rows'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value', 'min', 'max'] },
  NSelect: { name: 'NSelect', template: '<select :data-count="options?.length || 0" />', props: ['value', 'options', 'loading', 'placeholder'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type', 'size', 'bordered'] },
  NTimePicker: { name: 'NTimePicker', template: '<input />', props: ['formattedValue', 'format'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn(), warning: vi.fn() }),
}))

describe('LabReservationView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('filters labs to shared only and shows advisor field for student role', async () => {
    const authStore = useAuthStore()
    authStore.user = {
      id: 3,
      username: 'student1',
      realName: '李同学',
      role: 'student',
      grade: 3,
      bookingPermission: 1,
      status: 'active',
    } as never

    const wrapper = mount(LabReservationView)
    await flushPromises()

    expect(wrapper.text()).toContain('学生申请')
    expect(wrapper.text()).toContain('指导教师')
    expect(wrapper.find('select').attributes('data-count')).toBe('1')
  })

  it('allows both shared and research labs for teacher role', async () => {
    const authStore = useAuthStore()
    authStore.user = {
      id: 2,
      username: 'teacher1',
      realName: '张教授',
      role: 'teacher',
      status: 'active',
    } as never

    const wrapper = mount(LabReservationView)
    await flushPromises()

    expect(wrapper.text()).toContain('教师申请')
    expect(wrapper.find('select').attributes('data-count')).toBe('2')
  })
})
