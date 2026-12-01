import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref, unref } from 'vue'
import NotificationBell from '../NotificationBell.vue'
import { useAuthStore } from '@/stores/auth'
import type { UserInfo } from '@/api/types/user'

const mockInvalidateQueries = vi.fn()
const mockMutate = vi.fn()
const queryKeyCalls: unknown[][] = []

function createUser(id: number): UserInfo {
  return {
    id,
    username: `user-${id}`,
    realName: `User ${id}`,
    email: `user${id}@example.com`,
    phone: '13800138000',
    role: 'student',
    department: 'Computer Science',
    creditScore: 100,
    status: 'active',
    createdAt: '2026-01-01T00:00:00',
    permissions: [],
  }
}

// Mock @tanstack/vue-query before the component is imported
vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({
      invalidateQueries: mockInvalidateQueries,
    }),
    useQuery: ({ queryKey }: { queryKey: unknown[] }) => {
      const resolvedQueryKey = unref(queryKey) as unknown[]
      queryKeyCalls.push(resolvedQueryKey)
      if (resolvedQueryKey.includes('unreadCount')) {
        return { data: ref({ data: { data: 3 } }) }
      }
      return { data: ref({ data: { data: { records: [] } } }) }
    },
    useMutation: ({ onSuccess }: { onSuccess: () => void }) => ({
      mutate: () => {
        mockMutate()
        onSuccess()
      },
    }),
  }
})

vi.mock('@/api/modules/notification', () => ({
  getNotifications: vi.fn(),
  getUnreadCount: vi.fn(),
  markNotificationRead: vi.fn(),
  markAllNotificationsRead: vi.fn(),
}))

vi.mock('@/utils/date', () => ({
  getRelativeTime: () => '刚刚',
}))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: vi.fn() }),
    RouterLink: {
      name: 'RouterLink',
      template: '<a><slot /></a>',
      props: ['to'],
    },
  }
})

// Mock naive-ui components
vi.mock('naive-ui', () => ({
  NPopover: {
    name: 'NPopover',
    template: '<div><slot name="trigger" /><slot /></div>',
    props: ['trigger', 'placement', 'width', 'raw'],
  },
  NBadge: {
    name: 'NBadge',
    template: '<span class="n-badge" :data-value="value"><slot /></span>',
    props: ['value', 'max'],
  },
  NButton: {
    name: 'NButton',
    template: '<button :aria-label="ariaLabel"><slot name="icon" /><slot /></button>',
    props: ['circle', 'text', 'ariaLabel', 'type', 'size'],
  },
  NIcon: {
    name: 'NIcon',
    template: '<i><slot /></i>',
    props: ['size'],
  },
  NList: {
    name: 'NList',
    template: '<ul><slot /></ul>',
    props: ['hoverable', 'clickable'],
  },
  NListItem: {
    name: 'NListItem',
    template: '<li><slot /></li>',
  },
  NThing: {
    name: 'NThing',
    template: '<div><slot name="description" /><slot /></div>',
    props: ['title'],
  },
}))

vi.mock('@vicons/ionicons5', () => ({
  NotificationsOutline: {
    name: 'NotificationsOutline',
    template: '<svg />',
  },
  CalendarOutline: {
    name: 'CalendarOutline',
    template: '<svg />',
  },
  CheckmarkDoneOutline: {
    name: 'CheckmarkDoneOutline',
    template: '<svg />',
  },
  HardwareChipOutline: {
    name: 'HardwareChipOutline',
    template: '<svg />',
  },
}))

function createWrapper() {
  return mount(NotificationBell)
}

describe('NotificationBell', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    queryKeyCalls.length = 0
    setActivePinia(createPinia())
    useAuthStore().setUser(createUser(101))
  })

  describe('rendering', () => {
    it('renders the notification bell button', () => {
      const wrapper = createWrapper()
      const button = wrapper.find('button')
      expect(button.exists()).toBe(true)
    })

    it('renders the badge with unread count from query', () => {
      const wrapper = createWrapper()
      const badge = wrapper.find('.n-badge')
      expect(badge.attributes('data-value')).toBe('3')
    })

    it('displays empty state message when no notifications', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('暂无新消息')
    })

    it('renders the header with title', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('消息通知')
    })

    it('renders mark all read button', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('全部已读')
    })

    it('renders footer text', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('全部通知')
    })
  })

  describe('notification isolation', () => {
    it('includes current userId in notification query keys', () => {
      createWrapper()
      expect(queryKeyCalls).toContainEqual(['notifications', 101, 'unreadCount'])
      expect(queryKeyCalls).toContainEqual(['notifications', 101, 'list'])
    })
  })

  describe('empty notifications state', () => {
    it('shows empty message when notifications list is empty', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('暂无新消息')
    })

    it('does not render list when no notifications', () => {
      const wrapper = createWrapper()
      expect(wrapper.find('ul').exists()).toBe(false)
    })
  })

  describe('mark all read', () => {
    it('calls mutate and invalidates queries when mark all read is clicked', async () => {
      const wrapper = createWrapper()
      const buttons = wrapper.findAll('button')
      const markAllReadBtn = buttons.find((b) => b.text().includes('全部已读'))
      expect(markAllReadBtn).toBeTruthy()
      await markAllReadBtn!.trigger('click')
      expect(mockMutate).toHaveBeenCalled()
      expect(mockInvalidateQueries).toHaveBeenCalledWith({ queryKey: ['notifications', 101] })
    })
  })
})
