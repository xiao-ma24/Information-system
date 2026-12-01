import { mount } from '@vue/test-utils'
import LoginView from '../LoginView.vue'

const mockLogin = vi.fn()
const mockPush = vi.fn()
const mockMessageError = vi.fn()
const mockValidate = vi.fn()

vi.mock('@/composables/useAuth', () => ({
  useAuth: () => ({ login: mockLogin }),
}))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: mockPush }),
    RouterLink: { name: 'RouterLink', template: '<a><slot /></a>', props: ['to'] },
  }
})

vi.mock('naive-ui', () => ({
  NForm: {
    name: 'NForm',
    template: '<form><slot /></form>',
    props: ['model', 'rules'],
    methods: { validate: (...args: unknown[]) => mockValidate(...args) },
  },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['path', 'label'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'type', 'placeholder'] },
  NButton: {
    name: 'NButton',
    props: ['type', 'block', 'loading'],
    emits: ['click'],
    template: '<button @click="$emit(\'click\')"><slot /></button>',
  },
  NCheckbox: { name: 'NCheckbox', template: '<label><slot /></label>', props: ['checked'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size', 'color'] },
  useMessage: () => ({ error: mockMessageError }),
}))

vi.mock('@vicons/ionicons5', () => ({
  CalendarOutline: { template: '<svg />' },
  ShieldCheckmarkOutline: { template: '<svg />' },
  PulseOutline: { template: '<svg />' },
}))

vi.mock('@/utils/error-codes', () => ({
  BusinessError: class BusinessError extends Error {
    code: number

    constructor(code: number, message: string) {
      super(message)
      this.code = code
    }
  },
}))

function createWrapper() {
  return mount(LoginView)
}

describe('LoginView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockValidate.mockResolvedValue(undefined)
  })

  it('renders login form with username and password fields', () => {
    const wrapper = createWrapper()
    expect(wrapper.find('form').exists()).toBe(true)
    expect(wrapper.findAll('input').length).toBeGreaterThanOrEqual(1)
    expect(wrapper.text()).toContain('Login')
  })

  it('renders register link', () => {
    const wrapper = createWrapper()
    expect(wrapper.text()).toContain('立即注册')
  })

  it('calls login with the form model on submit', async () => {
    mockLogin.mockResolvedValue(undefined)
    const wrapper = createWrapper()
    ;(wrapper.vm as { model: { username: string; password: string } }).model.username = 'student1'
    ;(wrapper.vm as { model: { username: string; password: string } }).model.password = 'password123'

    await (wrapper.findAll('button').find((button) => button.text().includes('登录'))?.trigger('click') ?? Promise.resolve())

    expect(mockLogin).toHaveBeenCalledWith({ username: 'student1', password: 'password123' })
  })

  it('redirects to /pending-approval on BusinessError 1005', async () => {
    const { BusinessError } = await import('@/utils/error-codes')
    mockLogin.mockRejectedValue(new BusinessError(1005, 'pending'))
    const wrapper = createWrapper()

    await (wrapper.findAll('button').find((button) => button.text().includes('登录'))?.trigger('click') ?? Promise.resolve())
    await Promise.resolve()

    expect(mockPush).toHaveBeenCalledWith('/pending-approval')
  })

  it('shows an error message when login fails with invalid credentials', async () => {
    const { BusinessError } = await import('@/utils/error-codes')
    mockLogin.mockRejectedValue(new BusinessError(1001, '用户名或密码错误'))
    const wrapper = createWrapper()

    await (wrapper.findAll('button').find((button) => button.text().includes('登录'))?.trigger('click') ?? Promise.resolve())
    await Promise.resolve()

    expect(mockMessageError).toHaveBeenCalledWith('用户名或密码错误')
    expect(mockPush).not.toHaveBeenCalled()
  })

  it('does not submit when form validation fails', async () => {
    mockValidate.mockRejectedValue(new Error('invalid'))
    const wrapper = createWrapper()

    await (wrapper.findAll('button').find((button) => button.text().includes('登录'))?.trigger('click') ?? Promise.resolve())

    expect(mockLogin).not.toHaveBeenCalled()
  })

  it('shows a generic message for unknown login failures', async () => {
    mockLogin.mockRejectedValue('boom')
    const wrapper = createWrapper()

    await (wrapper.findAll('button').find((button) => button.text().includes('登录'))?.trigger('click') ?? Promise.resolve())
    await Promise.resolve()

    expect(mockMessageError).toHaveBeenCalledWith('登录失败，请稍后重试')
  })
})
