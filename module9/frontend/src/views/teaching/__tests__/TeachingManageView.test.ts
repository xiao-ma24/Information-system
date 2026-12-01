import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref, unref } from 'vue'
import TeachingManageView from '../TeachingManageView.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/modules/lab', () => ({ getLabList: vi.fn() }))
vi.mock('@/api/modules/equipment', () => ({ getEquipmentList: vi.fn() }))
vi.mock('@/api/modules/user', () => ({ getUserList: vi.fn() }))
vi.mock('@/api/modules/teaching', () => ({
  activateTeachingCourse: vi.fn(),
  cancelTeachingSession: vi.fn(),
  createTeachingCourse: vi.fn(),
  createTeachingSession: vi.fn(),
  createTeachingSessionBatch: vi.fn(),
  deactivateTeachingCourse: vi.fn(),
  getTeachingCourseList: vi.fn(),
  getTeachingSessionList: vi.fn(),
  rescheduleTeachingSession: vi.fn(),
  updateTeachingCourse: vi.fn(),
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: (opts: { queryKey: unknown }) => {
      const rawKey = unref(opts.queryKey) as unknown[]
      const keyStr = Array.isArray(rawKey) ? rawKey.map((k) => (typeof k === 'string' ? k : '')).join(':') : ''
      if (keyStr.includes('courses')) {
        return {
          data: ref({
            records: [
              {
                id: 1,
                courseCode: 'CS302',
                courseName: '计算机网络综合实验',
                semester: '2026-2027-1',
                className: '计科2301班',
                studentCount: 38,
                teacherId: 2,
                teacherName: '张教授',
                status: 'active',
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
  NAlert: { name: 'NAlert', template: '<div><slot /></div>', props: ['type', 'showIcon'] },
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'size', 'loading', 'disabled'], emits: ['click'] },
  NDatePicker: { name: 'NDatePicker', template: '<input />', props: ['formattedValue', 'type'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model', 'rules'] },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'placeholder', 'clearable', 'type'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value', 'min', 'max'] },
  NModal: { name: 'NModal', template: '<div v-if="show"><slot /><slot name="footer" /></div>', props: ['show', 'preset', 'title'] },
  NPagination: { name: 'NPagination', template: '<div />', props: ['page', 'pageCount'] },
  NPopconfirm: { name: 'NPopconfirm', template: '<div><slot name="trigger" /><slot /></div>' },
  NResult: { name: 'NResult', template: '<div />', props: ['status', 'title', 'description'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options', 'placeholder', 'clearable'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NTabPane: { name: 'NTabPane', template: '<div><slot /></div>', props: ['name', 'tab'] },
  NTabs: { name: 'NTabs', template: '<div><slot /></div>', props: ['value', 'type'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type', 'size', 'bordered'] },
  NTimePicker: { name: 'NTimePicker', template: '<input />', props: ['formattedValue', 'format'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn(), warning: vi.fn() }),
}))

describe('TeachingManageView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders read-only synchronized teaching course list for admin without manual scheduling buttons', () => {
    const authStore = useAuthStore()
    authStore.user = {
      id: 1,
      username: 'admin',
      realName: '系统管理员',
      role: 'admin',
      status: 'active',
    } as never

    const wrapper = mount(TeachingManageView)
    expect(wrapper.text()).toContain('计算机网络综合实验')
    expect(wrapper.text()).toContain('CS302')
    expect(wrapper.text()).toContain('查看课次')
    expect(wrapper.text()).toContain('教务排课系统同步')
    expect(wrapper.text()).not.toContain('新建课程')
    expect(wrapper.text()).not.toContain('单次排课')
    expect(wrapper.text()).not.toContain('批量排课')
    expect(wrapper.text()).not.toContain('管理员停课')
  })

  it('renders schedule-only view for teacher without course management buttons', () => {
    const authStore = useAuthStore()
    authStore.user = {
      id: 2,
      username: 'teacher1',
      realName: '张教授',
      role: 'teacher',
      status: 'active',
    } as never

    const wrapper = mount(TeachingManageView)
    expect(wrapper.text()).toContain('我的实验课表')
    expect(wrapper.text()).not.toContain('新建课程')
    expect(wrapper.text()).not.toContain('批量排课')
  })
})
