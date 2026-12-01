import { mount } from '@vue/test-utils'
import { createRouter, createMemoryHistory } from 'vue-router'
import { createPinia, setActivePinia } from 'pinia'
import Sidebar from '../Sidebar.vue'

const mockPush = vi.fn()

vi.mock('naive-ui', () => ({
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NAvatar: { name: 'NAvatar', template: '<span class="n-avatar"><slot /></span>', props: ['round', 'size'] },
}))

const sampleMenuOptions = [
  { label: '管理面板', key: '/admin/dashboard', icon: { template: '<svg />' } },
  { label: '设备管理', key: '/admin/equipment', icon: { template: '<svg />' } },
  { label: '实验室管理', key: '/admin/labs', icon: { template: '<svg />' } },
  { label: '用户管理', key: '/admin/users', icon: { template: '<svg />' } },
  { label: '消息通知', key: '/admin/notifications', icon: { template: '<svg />' } },
]

function createTestRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/admin/dashboard', component: { template: '<div />' } },
      { path: '/admin/equipment', component: { template: '<div />' } },
      { path: '/admin/labs', component: { template: '<div />' } },
      { path: '/admin/users', component: { template: '<div />' } },
      { path: '/admin/notifications', component: { template: '<div />' } },
    ],
  })
}

async function createWrapper(collapsed = false) {
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createTestRouter()
  router.push('/admin/dashboard')
  await router.isReady()
  vi.spyOn(router, 'push').mockImplementation(mockPush)

  return mount(Sidebar, {
    props: { collapsed, menuOptions: sampleMenuOptions },
    global: { plugins: [router, pinia] },
  })
}

describe('Sidebar', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  describe('rendering', () => {
    it('renders the sidebar with branding', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.text()).toContain('LabAdmin')
    })

    it('renders menu items', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.findAll('.sidebar-item').length).toBeGreaterThan(0)
    })

    it('renders the teal branding logo block', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.find('.bg-\\[\\#0D9488\\]').exists()).toBe(true)
    })

    it('renders group labels when expanded', async () => {
      const wrapper = await createWrapper(false)
      expect(wrapper.text()).toContain('资源管理')
    })
  })

  describe('collapsed state', () => {
    it('hides branding text when collapsed', async () => {
      const wrapper = await createWrapper(true)
      expect(wrapper.text()).not.toContain('LabAdmin')
    })

    it('shows branding text when expanded', async () => {
      const wrapper = await createWrapper(false)
      expect(wrapper.text()).toContain('LabAdmin')
    })

    it('hides group labels when collapsed', async () => {
      const wrapper = await createWrapper(true)
      expect(wrapper.text()).not.toContain('资源管理')
    })
  })

  describe('styling', () => {
    it('applies clean SaaS minimalist border and background styling', async () => {
      const wrapper = await createWrapper()
      const aside = wrapper.find('aside')
      expect(aside.classes()).toContain('border-r')
      expect(aside.classes()).toContain('border-nb')
      expect(aside.classes()).toContain('bg-[#FAFAFA]')
    })

    it('renders the clean sidebar header', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.find('.sidebar-header').exists()).toBe(true)
    })
  })

  describe('navigation', () => {
    it('navigates when menu item is clicked', async () => {
      const wrapper = await createWrapper()
      const items = wrapper.findAll('.sidebar-item')
      await items[0].trigger('click')
      expect(mockPush).toHaveBeenCalled()
    })

    it('emits update:collapsed when toggle is clicked', async () => {
      const wrapper = await createWrapper(false)
      const buttons = wrapper.findAll('button')
      const toggleBtn = buttons[buttons.length - 1]
      await toggleBtn.trigger('click')
      expect(wrapper.emitted('update:collapsed')).toBeTruthy()
    })
  })
})
