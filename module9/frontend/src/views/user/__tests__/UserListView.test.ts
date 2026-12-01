import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref, unref } from 'vue'
import UserListView from '../UserListView.vue'

const {
  mockPush,
  mockResetUserPassword,
  mockUpdateUser,
  mockMessageSuccess,
  mockMessageError,
  mockClipboardWriteText,
  mainUsersState,
  statsState,
  loadingState,
  errorState,
} = vi.hoisted(() => ({
  mockPush: vi.fn(),
  mockResetUserPassword: vi.fn(),
  mockUpdateUser: vi.fn(),
  mockMessageSuccess: vi.fn(),
  mockMessageError: vi.fn(),
  mockClipboardWriteText: vi.fn().mockResolvedValue(undefined),
  mainUsersState: {
    value: {
      records: [
        {
          id: 1,
          username: 'stu1',
          realName: '张三',
          role: 'student',
          department: '计算机',
          creditScore: 100,
          status: 'active',
          email: 'a@b.com',
        },
      ],
      total: 1,
      page: 1,
      size: 10,
      pages: 1,
    },
  },
  statsState: {
    value: {
      all: { total: 1 },
      teacher: { total: 0 },
      student: { total: 1 },
    },
  },
  loadingState: { value: false },
  errorState: { value: false },
}))

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))
vi.mock('@vueuse/core', () => ({ refDebounced: (value: unknown) => value }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: mockPush }) }
})

vi.mock('@/api/modules/user', () => ({
  getUserList: vi.fn(),
  resetUserPassword: mockResetUserPassword,
  updateUser: mockUpdateUser,
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: ({ queryKey }: { queryKey: unknown }) => {
      const resolvedQueryKey = unref(queryKey) as unknown[]

      if (resolvedQueryKey[0] === 'users' && resolvedQueryKey[1] === 'stats') {
        const bucket = resolvedQueryKey[2] as 'all' | 'teacher' | 'student'
        return {
          data: ref(statsState.value[bucket]),
          isLoading: ref(false),
          isError: ref(false),
        }
      }

      return {
        data: ref(mainUsersState.value),
        isLoading: ref(loadingState.value),
        isError: ref(errorState.value),
      }
    },
  }
})

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button><slot /></button>', props: ['type'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size', 'component'] },
  NInput: {
    name: 'NInput',
    template:
      '<div><slot name="prefix" /><input :value="value" @input="$emit(\'update:value\', $event.target.value)" @keydown="$emit(\'keydown\', $event)" /></div>',
    props: ['value', 'placeholder', 'type', 'showPasswordOn', 'bordered', 'clearable'],
    emits: ['update:value', 'keydown'],
  },
  NResult: {
    name: 'NResult',
    template: '<div>{{ title }} {{ description }}</div>',
    props: ['status', 'title', 'description'],
  },
  NPagination: { name: 'NPagination', template: '<div />', props: ['page', 'pageCount'] },
  NModal: {
    name: 'NModal',
    template: '<div v-if="show"><slot /></div>',
    props: ['show', 'autoFocus', 'transformOrigin'],
  },
  NForm: {
    name: 'NForm',
    template: '<form><slot /></form>',
    props: ['model', 'rules', 'labelPlacement'],
    methods: { validate: () => Promise.resolve() },
  },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['path', 'label'] },
  useMessage: () => ({ success: mockMessageSuccess, error: mockMessageError }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

function createWrapper() {
  return mount(UserListView)
}

describe('UserListView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    mainUsersState.value = {
      records: [
        {
          id: 1,
          username: 'stu1',
          realName: '张三',
          role: 'student',
          department: '计算机',
          creditScore: 100,
          status: 'active',
          email: 'a@b.com',
        },
      ],
      total: 1,
      page: 1,
      size: 10,
      pages: 1,
    }
    statsState.value = {
      all: { total: 1 },
      teacher: { total: 0 },
      student: { total: 1 },
    }
    loadingState.value = false
    errorState.value = false
    Object.defineProperty(window.navigator, 'clipboard', {
      configurable: true,
      value: { writeText: mockClipboardWriteText },
    })
  })

  it('renders user list with account info and reset password action', () => {
    const wrapper = createWrapper()
    expect(wrapper.text()).toContain('张三')
    expect(wrapper.text()).toContain('账号')
    expect(wrapper.text()).toContain('重置密码')
  })

  it('hides pending users from the management list', () => {
    mainUsersState.value = {
      records: [
        {
          id: 1,
          username: 'stu1',
          realName: '张三',
          role: 'student',
          department: '计算机',
          creditScore: 100,
          status: 'active',
          email: 'a@b.com',
        },
        {
          id: 2,
          username: 'pending1',
          realName: '待审核用户',
          role: 'student',
          department: '自动化',
          creditScore: 100,
          status: 'pending',
          email: 'p@b.com',
        },
      ],
      total: 2,
      page: 1,
      size: 10,
      pages: 1,
    }

    const wrapper = createWrapper()
    expect(wrapper.text()).toContain('张三')
    expect(wrapper.text()).not.toContain('待审核用户')
    expect(wrapper.text()).toContain('找到 1 名用户')
  })

  it('renders search input', () => {
    const wrapper = createWrapper()
    expect(wrapper.find('input').exists()).toBe(true)
  })

  it('routes to credit management when clicking the action button', async () => {
    const wrapper = createWrapper()

    const creditButton = wrapper.findAll('button').find((button) => button.text().includes('信用管理'))
    expect(creditButton).toBeTruthy()

    await creditButton!.trigger('click')

    expect(mockPush).toHaveBeenCalledWith('/admin/users/1/credit')
  })

  it('renders error state when loading users fails', () => {
    errorState.value = true

    const wrapper = createWrapper()

    expect(wrapper.text()).toContain('加载失败')
    expect(wrapper.text()).toContain('无法获取用户列表，请稍后重试')
  })

  it('renders filtered empty state when search criteria produce no results', async () => {
    mainUsersState.value = {
      records: [],
      total: 0,
      page: 1,
      size: 10,
      pages: 0,
    }
    statsState.value = {
      all: { total: 0 },
      teacher: { total: 0 },
      student: { total: 0 },
    }

    const wrapper = createWrapper()
    await wrapper.find('input').setValue('missing-user')
    await wrapper.find('input').trigger('keydown', { key: 'Enter' })
    await flushPromises()

    expect(wrapper.text()).toContain('暂无用户')
    expect(wrapper.text()).toContain('没有找到符合条件的用户，试试其他筛选条件')
  })

  it('renders unfiltered empty state when there are no registered users', () => {
    mainUsersState.value = {
      records: [],
      total: 0,
      page: 1,
      size: 10,
      pages: 0,
    }
    statsState.value = {
      all: { total: 0 },
      teacher: { total: 0 },
      student: { total: 0 },
    }

    const wrapper = createWrapper()

    expect(wrapper.text()).toContain('系统中还没有注册用户')
  })

  it('resets a manually entered password and copies it to clipboard', async () => {
    mockResetUserPassword.mockResolvedValue({ data: { code: 200, message: 'success', data: null } })
    const wrapper = createWrapper()

    const openButton = wrapper.findAll('button').find((button) => button.text().includes('重置密码'))
    await openButton!.trigger('click')

    const inputs = wrapper.findAll('input')
    await inputs[inputs.length - 2].setValue('manual123')
    await inputs[inputs.length - 1].setValue('manual123')

    const confirmButton = wrapper.findAll('button').find((button) => button.text().includes('确认重置'))
    await confirmButton!.trigger('click')
    await flushPromises()

    expect(mockResetUserPassword).toHaveBeenCalledWith(1, { newPassword: 'manual123', temporary: false })
    expect(mockClipboardWriteText).toHaveBeenCalledWith('manual123')
    expect(mockMessageSuccess).toHaveBeenCalledWith('新密码已重置并复制到剪贴板')
  })

  it('shows an error when the reset request fails', async () => {
    mockResetUserPassword.mockRejectedValue(new Error('reset failed'))
    const wrapper = createWrapper()

    const openButton = wrapper.findAll('button').find((button) => button.text().includes('重置密码'))
    await openButton!.trigger('click')

    const inputs = wrapper.findAll('input')
    await inputs[inputs.length - 2].setValue('manual123')
    await inputs[inputs.length - 1].setValue('manual123')

    const confirmButton = wrapper.findAll('button').find((button) => button.text().includes('确认重置'))
    await confirmButton!.trigger('click')
    await flushPromises()

    expect(mockMessageError).toHaveBeenCalledWith('reset failed')
  })

  it('shows a copy warning when clipboard write fails after resetting the password', async () => {
    mockResetUserPassword.mockResolvedValue({ data: { code: 200, message: 'success', data: null } })
    mockClipboardWriteText.mockRejectedValueOnce(new Error('clipboard disabled'))

    const wrapper = createWrapper()

    const openButton = wrapper.findAll('button').find((button) => button.text().includes('重置密码'))
    await openButton!.trigger('click')

    const inputs = wrapper.findAll('input')
    await inputs[inputs.length - 2].setValue('manual123')
    await inputs[inputs.length - 1].setValue('manual123')

    const confirmButton = wrapper.findAll('button').find((button) => button.text().includes('确认重置'))
    await confirmButton!.trigger('click')
    await flushPromises()

    expect(mockMessageError).toHaveBeenCalledWith('新密码已重置，但自动复制失败，请先手动复制当前密码')
  })

  it('generates a temporary password and submits it as temporary', async () => {
    mockResetUserPassword.mockResolvedValue({ data: { code: 200, message: 'success', data: null } })
    const wrapper = createWrapper()

    const openButton = wrapper.findAll('button').find((button) => button.text().includes('重置密码'))
    await openButton!.trigger('click')

    const generateButton = wrapper.findAll('button').find((button) => button.text().includes('生成临时密码'))
    await generateButton!.trigger('click')
    await flushPromises()

    const inputs = wrapper.findAll('input')
    const generatedPassword = (inputs[inputs.length - 2].element as HTMLInputElement).value
    const confirmedPassword = (inputs[inputs.length - 1].element as HTMLInputElement).value

    expect(generatedPassword.length).toBeGreaterThanOrEqual(10)
    expect(confirmedPassword).toBe(generatedPassword)

    const confirmButton = wrapper.findAll('button').find((button) => button.text().includes('确认重置'))
    await confirmButton!.trigger('click')
    await flushPromises()

    expect(mockResetUserPassword).toHaveBeenCalledWith(1, { newPassword: generatedPassword, temporary: true })
    expect(mockClipboardWriteText).toHaveBeenCalledWith(generatedPassword)
    expect(mockMessageSuccess).toHaveBeenCalledWith('临时密码已重置并复制到剪贴板')
  })
})
