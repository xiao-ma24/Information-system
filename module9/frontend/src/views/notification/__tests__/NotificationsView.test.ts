import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref, unref } from 'vue'
import type { Notification } from '@/api/types/notification'
import type { UserInfo } from '@/api/types/user'
import { useAuthStore } from '@/stores/auth'
import NotificationsView from '../NotificationsView.vue'

const {
  mockPush,
  mockInvalidateQueries,
  mockMarkReadMutate,
  mockMarkAllReadMutate,
  queryKeyCalls,
  notificationsState,
  unreadCountState,
  loadingState,
  errorState,
  mutationBehavior,
  mutationIndexState,
} = vi.hoisted(() => ({
  mockPush: vi.fn(),
  mockInvalidateQueries: vi.fn(),
  mockMarkReadMutate: vi.fn(),
  mockMarkAllReadMutate: vi.fn(),
  queryKeyCalls: [] as unknown[][],
  notificationsState: {
    value: { records: [] as Notification[], total: 0, page: 1, size: 12, pages: 0 },
  },
  unreadCountState: { value: 0 },
  loadingState: { value: false },
  errorState: { value: false },
  mutationBehavior: {
    readError: null as Error | null,
    markAllError: null as Error | null,
  },
  mutationIndexState: { value: 0 },
}))

function createUser(id: number, role: UserInfo['role'] = 'student'): UserInfo {
  return {
    id,
    username: `user-${id}`,
    realName: `User ${id}`,
    email: `user${id}@example.com`,
    phone: '13800138000',
    role,
    department: 'Computer Science',
    creditScore: 100,
    status: 'active',
    createdAt: '2026-01-01T00:00:00',
    permissions: [],
  }
}

function createNotification(overrides: Partial<Notification> = {}): Notification {
  return {
    id: 1,
    title: '新的通知',
    content: '内容',
    type: 'review',
    read: false,
    reservationId: 12,
    createdAt: '2026-03-07T00:00:00',
    ...overrides,
  }
}

vi.mock('@/composables/useScrollAnimation', () => ({
  useScrollAnimation: vi.fn(),
}))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: mockPush }),
  }
})

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({
      invalidateQueries: mockInvalidateQueries,
    }),
    useQuery: ({ queryKey }: { queryKey: unknown }) => {
      const resolvedQueryKey = unref(queryKey) as unknown[]
      queryKeyCalls.push(resolvedQueryKey)

      if (resolvedQueryKey.includes('unreadCount')) {
        return {
          data: ref({ data: { data: unreadCountState.value } }),
          isLoading: ref(false),
          isError: ref(false),
        }
      }

      return {
        data: ref(notificationsState.value),
        isLoading: ref(loadingState.value),
        isError: ref(errorState.value),
      }
    },
    useMutation: ({
      onSuccess,
      onError,
    }: {
      onSuccess?: () => void
      onError?: (error: unknown) => void
    }) => {
      mutationIndexState.value += 1
      const isReadMutation = mutationIndexState.value % 2 === 1

      return {
        mutate: (payload?: unknown) => {
          if (isReadMutation) {
            mockMarkReadMutate(payload)
            if (mutationBehavior.readError) {
              onError?.(mutationBehavior.readError)
              return
            }
          } else {
            mockMarkAllReadMutate(payload)
            if (mutationBehavior.markAllError) {
              onError?.(mutationBehavior.markAllError)
              return
            }
          }

          onSuccess?.()
        },
      }
    },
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

vi.mock('naive-ui', () => ({
  NButton: {
    name: 'NButton',
    template: '<button @click="$emit(\'click\')"><slot name="icon" /><slot /></button>',
    props: ['type', 'secondary', 'size'],
    emits: ['click'],
  },
  NIcon: {
    name: 'NIcon',
    template: '<i><slot /></i>',
    props: ['size', 'color'],
  },
  NSelect: {
    name: 'NSelect',
    props: ['value', 'options', 'placeholder', 'clearable'],
    emits: ['update:value'],
    template: `
      <select :value="value ?? ''" @change="$emit('update:value', $event.target.value || null)">
        <option value=""></option>
        <option v-for="option in options" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    `,
  },
  NSpin: {
    name: 'NSpin',
    template: '<div><slot /></div>',
    props: ['show'],
  },
  NPagination: {
    name: 'NPagination',
    template: '<div />',
    props: ['page', 'pageCount'],
  },
  NResult: {
    name: 'NResult',
    template: '<div>{{ title }} {{ description }}</div>',
    props: ['status', 'title', 'description'],
  },
}))

vi.mock('@vicons/ionicons5', () => ({
  NotificationsOutline: { name: 'NotificationsOutline', template: '<svg />' },
  CalendarOutline: { name: 'CalendarOutline', template: '<svg />' },
  CheckmarkDoneOutline: { name: 'CheckmarkDoneOutline', template: '<svg />' },
  HardwareChipOutline: { name: 'HardwareChipOutline', template: '<svg />' },
  CheckmarkCircleOutline: { name: 'CheckmarkCircleOutline', template: '<svg />' },
}))

function createWrapper() {
  return mount(NotificationsView)
}

describe('NotificationsView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    queryKeyCalls.length = 0
    mutationIndexState.value = 0
    notificationsState.value = { records: [], total: 0, page: 1, size: 12, pages: 0 }
    unreadCountState.value = 0
    loadingState.value = false
    errorState.value = false
    mutationBehavior.readError = null
    mutationBehavior.markAllError = null
    setActivePinia(createPinia())
  })

  it('includes current userId in notifications query keys', () => {
    useAuthStore().setUser(createUser(88))
    createWrapper()

    expect(queryKeyCalls).toContainEqual(['notifications', 88, 'unreadCount'])
    expect(
      queryKeyCalls.some(
        (key) => key[0] === 'notifications' && key[1] === 88 && key[2] === 'page',
      ),
    ).toBe(true)
  })

  it('marks unread notifications as read and routes admins to review details', async () => {
    useAuthStore().setUser(createUser(101, 'admin'))
    notificationsState.value = {
      records: [createNotification({ id: 99, title: '待审核预约', reservationId: 88, read: false })],
      total: 1,
      page: 1,
      size: 12,
      pages: 1,
    }

    const wrapper = createWrapper()
    await wrapper.find('.cursor-pointer').trigger('click')

    expect(mockMarkReadMutate).toHaveBeenCalledWith(99)
    expect(mockPush).toHaveBeenCalledWith('/admin/reviews/88')
    expect(mockInvalidateQueries).toHaveBeenCalledWith({ queryKey: ['notifications', 101] })
  })

  it('routes students to my reservations without remarking read notifications', async () => {
    useAuthStore().setUser(createUser(202, 'student'))
    notificationsState.value = {
      records: [createNotification({ id: 12, title: '预约已完成', reservationId: 66, read: true })],
      total: 1,
      page: 1,
      size: 12,
      pages: 1,
    }

    const wrapper = createWrapper()
    await wrapper.find('.cursor-pointer').trigger('click')

    expect(mockMarkReadMutate).not.toHaveBeenCalled()
    expect(mockPush).toHaveBeenCalledWith('/my-reservations/66')
  })

  it('marks all notifications as read from the hero action', async () => {
    useAuthStore().setUser(createUser(303))
    unreadCountState.value = 2

    const wrapper = createWrapper()
    const markAllButton = wrapper.findAll('button').find((button) => button.text().includes('全部已读'))

    expect(markAllButton).toBeTruthy()
    await markAllButton!.trigger('click')

    expect(mockMarkAllReadMutate).toHaveBeenCalled()
    expect(mockInvalidateQueries).toHaveBeenCalledWith({ queryKey: ['notifications', 303] })
  })

  it('renders error state when notifications query fails', () => {
    useAuthStore().setUser(createUser(404))
    errorState.value = true

    const wrapper = createWrapper()

    expect(wrapper.text()).toContain('加载失败')
    expect(wrapper.text()).toContain('无法获取通知列表，请稍后重试')
  })

  it('renders empty state when there are no notifications', () => {
    useAuthStore().setUser(createUser(505))

    const wrapper = createWrapper()

    expect(wrapper.text()).toContain('暂无通知')
    expect(wrapper.text()).toContain('没有找到符合条件的通知')
  })
})
