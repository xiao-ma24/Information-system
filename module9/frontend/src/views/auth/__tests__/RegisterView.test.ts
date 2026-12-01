import { mount } from '@vue/test-utils'
import { defineComponent, h, nextTick } from 'vue'
import RegisterView from '../RegisterView.vue'

const mockPush = vi.fn()
const messageSuccess = vi.fn()
const messageError = vi.fn()
const mockRegister = vi.fn()
const mockValidate = vi.fn()

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: mockPush }),
    RouterLink: { name: 'RouterLink', template: '<a><slot /></a>', props: ['to'] },
  }
})

vi.mock('@/api/modules/auth', () => ({
  register: (...args: unknown[]) => mockRegister(...args),
}))

vi.mock('naive-ui', () => {
  const NForm = defineComponent({
    name: 'NForm',
    props: ['model', 'rules', 'labelPlacement', 'size'],
    setup(_props, { slots, expose }) {
      expose({ validate: mockValidate })
      return () => h('form', slots.default?.())
    },
  })

  const NFormItem = defineComponent({
    name: 'NFormItem',
    props: ['path', 'label'],
    setup(props, { slots }) {
      return () => h('label', { 'data-path': props.path }, slots.default?.())
    },
  })

  const NInput = defineComponent({
    name: 'NInput',
    props: ['value', 'type', 'placeholder', 'showPasswordOn'],
    emits: ['update:value'],
    template:
      '<input :type="type === \'password\' ? \'password\' : \'text\'" :placeholder="placeholder" :value="value ?? \'\'" @input="$emit(\'update:value\', $event.target.value)" />',
  })

  const NSelect = defineComponent({
    name: 'NSelect',
    props: ['value', 'options', 'placeholder'],
    emits: ['update:value'],
    template: `
      <select :value="value ?? ''" @change="$emit('update:value', $event.target.value || null)">
        <option value="">{{ placeholder }}</option>
        <option v-for="option in options" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    `,
  })

  const NButton = defineComponent({
    name: 'NButton',
    props: ['type', 'block', 'loading'],
    emits: ['click'],
    template:
      '<button type="button" :data-loading="loading ? \'true\' : \'false\'" @click="$emit(\'click\')"><slot /></button>',
  })

  return {
    NForm,
    NFormItem,
    NInput,
    NButton,
    NSelect,
    NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size', 'color'] },
    useMessage: () => ({ success: messageSuccess, error: messageError }),
  }
})

vi.mock('@vicons/ionicons5', () => ({
  PersonOutline: { template: '<svg />' },
  FlashOutline: { template: '<svg />' },
  StarOutline: { template: '<svg />' },
}))

function createWrapper() {
  return mount(RegisterView)
}

async function fillBaseFields(wrapper: ReturnType<typeof createWrapper>) {
  await wrapper.find('input[placeholder="请输入用户名"]').setValue('alice')
  await wrapper.find('input[placeholder="请输入真实姓名"]').setValue('Alice')
  await wrapper.find('input[placeholder="请输入密码"]').setValue('secret123')
  await wrapper.find('input[placeholder="请再次输入密码"]').setValue('secret123')
  await wrapper.find('input[placeholder="请输入邮箱"]').setValue('alice@example.com')
  await wrapper.find('input[placeholder="请输入手机号"]').setValue('13800138000')
  await wrapper.find('input[placeholder="请输入所属院系"]').setValue('Computer Science')
}

function findSubmitButton(wrapper: ReturnType<typeof createWrapper>) {
  return wrapper.findAll('button').find((button) => button.text().includes('注册'))
}

describe('RegisterView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockValidate.mockResolvedValue(undefined)
  })

  it('renders registration form and login link', () => {
    const wrapper = createWrapper()
    expect(wrapper.find('form').exists()).toBe(true)
    expect(wrapper.text()).toContain('Sign Up')
    expect(wrapper.text()).toContain('去登录')
  })

  it('shows studentId field only when student role is selected', async () => {
    const wrapper = createWrapper()

    expect(wrapper.find('input[placeholder="请输入学号"]').exists()).toBe(false)

    await wrapper.find('select').setValue('student')
    await nextTick()
    expect(wrapper.find('input[placeholder="请输入学号"]').exists()).toBe(true)

    await wrapper.find('select').setValue('teacher')
    await nextTick()
    expect(wrapper.find('input[placeholder="请输入学号"]').exists()).toBe(false)
  })

  it('submits student registration payload and redirects on success', async () => {
    mockRegister.mockResolvedValue({ data: { code: 200 } })
    const wrapper = createWrapper()

    await fillBaseFields(wrapper)
    await wrapper.find('select').setValue('student')
    await nextTick()
    await wrapper.find('input[placeholder="请输入学号"]').setValue('S20260001')

    await findSubmitButton(wrapper)!.trigger('click')

    expect(mockRegister).toHaveBeenCalledWith({
      username: 'alice',
      password: 'secret123',
      realName: 'Alice',
      email: 'alice@example.com',
      phone: '13800138000',
      role: 'student',
      department: 'Computer Science',
      studentId: 'S20260001',
      grade: 3,
    })
    expect(messageSuccess).toHaveBeenCalledWith('注册成功，待管理员审核后可登录')
    expect(mockPush).toHaveBeenCalledWith('/login')
  })

  it('omits studentId for teacher registration and shows backend error on failure', async () => {
    mockRegister.mockRejectedValue(new Error('用户名已存在'))
    const wrapper = createWrapper()

    await fillBaseFields(wrapper)
    await wrapper.find('select').setValue('teacher')
    await nextTick()

    await findSubmitButton(wrapper)!.trigger('click')

    expect(mockRegister).toHaveBeenCalledWith({
      username: 'alice',
      password: 'secret123',
      realName: 'Alice',
      email: 'alice@example.com',
      phone: '13800138000',
      role: 'teacher',
      department: 'Computer Science',
      studentId: undefined,
    })
    expect(messageError).toHaveBeenCalledWith('用户名已存在')
    expect(mockPush).not.toHaveBeenCalled()
  })
})
