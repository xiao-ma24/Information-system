import { mount } from '@vue/test-utils'
import PendingApprovalView from '../PendingApprovalView.vue'

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    RouterLink: { name: 'RouterLink', template: '<a><slot /></a>', props: ['to'] },
  }
})

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button><slot /></button>', props: ['type', 'block'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size', 'color'] },
}))

vi.mock('@vicons/ionicons5', () => ({
  TimeOutline: { template: '<svg />' },
}))

describe('PendingApprovalView', () => {
  it('renders pending approval message', () => {
    const wrapper = mount(PendingApprovalView)
    expect(wrapper.text()).toContain('审核中')
    expect(wrapper.text()).toContain('请等待管理员审核')
  })

  it('renders back to login link', () => {
    const wrapper = mount(PendingApprovalView)
    expect(wrapper.text()).toContain('返回登录')
    expect(wrapper.find('a').exists()).toBe(true)
  })
})
