import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createRouter, createMemoryHistory } from 'vue-router'
import Topbar from '../Topbar.vue'
import { useAuthStore } from '@/stores/auth'

const mockLogout = vi.fn()

vi.mock('@/composables/useAuth', () => ({
  useAuth: () => ({ logout: mockLogout }),
}))

// Mock NotificationBell to avoid its deep dependency chain
vi.mock('../NotificationBell.vue', () => ({
  default: {
    name: 'NotificationBell',
    template: '<div data-testid="notification-bell">notifications</div>',
  },
}))

vi.mock('naive-ui', () => ({
  NLayoutHeader: {
    name: 'NLayoutHeader',
    template: '<header v-bind="$attrs"><slot /></header>',
    props: ['bordered'],
  },
  NBreadcrumb: {
    name: 'NBreadcrumb',
    template: '<nav class="breadcrumb"><slot /></nav>',
  },
  NBreadcrumbItem: {
    name: 'NBreadcrumbItem',
    template: '<span class="breadcrumb-item"><slot /></span>',
  },
  NButton: {
    name: 'NButton',
    template: '<button v-bind="$attrs"><slot name="icon" /><slot /></button>',
    props: ['text', 'circle'],
  },
  NIcon: {
    name: 'NIcon',
    template: '<i><slot /></i>',
    props: ['size'],
  },
  NDropdown: {
    name: 'NDropdown',
    template: '<div class="dropdown"><slot /></div>',
    props: ['options', 'placement', 'trigger'],
    emits: ['select'],
  },
  NAvatar: {
    name: 'NAvatar',
    template: '<span class="avatar" />',
    props: ['round', 'size'],
  },
}))

vi.mock('@vicons/ionicons5', () => ({
  MenuOutline: { name: 'MenuOutline', template: '<svg />' },
  PersonCircleOutline: { name: 'PersonCircleOutline', template: '<svg />' },
  LogOutOutline: { name: 'LogOutOutline', template: '<svg />' },
  SettingsOutline: { name: 'SettingsOutline', template: '<svg />' },
  SunnyOutline: { name: 'SunnyOutline', template: '<svg />' },
  MoonOutline: { name: 'MoonOutline', template: '<svg />' },
}))

function createTestRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/admin',
        meta: { title: '管理后台' },
        children: [
          {
            path: 'dashboard',
            meta: { title: '仪表盘' },
            component: { template: '<div />' },
          },
        ],
        component: { template: '<router-view />' },
      },
    ],
  })
}

async function createWrapper(collapsed = false, setupUser = true) {
  const pinia = createPinia()
  setActivePinia(pinia)

  const router = createTestRouter()
  router.push('/admin/dashboard')
  await router.isReady()

  if (setupUser) {
    const authStore = useAuthStore()
    authStore.setUser({
      id: 1, username: 'admin', realName: '管理员', email: '', phone: '',
      role: 'admin', department: '', creditScore: 100, status: 'active', createdAt: '',
    })
  }

  return mount(Topbar, {
    props: { collapsed },
    global: { plugins: [pinia, router] },
  })
}

describe('Topbar', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  describe('rendering', () => {
    it('renders the header element', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.find('header').exists()).toBe(true)
    })

    it('renders breadcrumb items from route', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.text()).toContain('管理后台')
      expect(wrapper.text()).toContain('仪表盘')
    })

    it('renders the notification bell', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.find('[data-testid="notification-bell"]').exists()).toBe(true)
    })

    it('renders user avatar area', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.find('.avatar').exists()).toBe(true)
    })

    it('renders user real name', async () => {
      const wrapper = await createWrapper()
      expect(wrapper.text()).toContain('管理员')
    })

    it('renders toggle and dark mode buttons', async () => {
      const wrapper = await createWrapper()
      const buttons = wrapper.findAll('button')
      expect(buttons.length).toBeGreaterThanOrEqual(2)
    })
  })

  describe('sidebar toggle', () => {
    it('emits toggle-sidebar when hamburger menu is clicked', async () => {
      const wrapper = await createWrapper()
      const buttons = wrapper.findAll('button')
      await buttons[0].trigger('click')
      expect(wrapper.emitted('toggle-sidebar')).toBeTruthy()
    })
  })

  describe('user display', () => {
    it('shows fallback text when no user is set', async () => {
      const wrapper = await createWrapper(false, false)
      expect(wrapper.text()).toContain('用户')
    })
  })
})
