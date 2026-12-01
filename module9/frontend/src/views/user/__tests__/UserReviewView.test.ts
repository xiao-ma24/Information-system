import { flushPromises, mount } from '@vue/test-utils'
import { ref } from 'vue'
import type { UserReviewItem } from '@/api/types/user-review'
import UserReviewView from '../UserReviewView.vue'

const {
  mockInvalidateQueries,
  messageSuccess,
  messageError,
  messageWarning,
  approveMutate,
  rejectMutate,
  reviewPageState,
  queryErrorState,
  mutationState,
  mutationIndexState,
} = vi.hoisted(() => ({
  mockInvalidateQueries: vi.fn(),
  messageSuccess: vi.fn(),
  messageError: vi.fn(),
  messageWarning: vi.fn(),
  approveMutate: vi.fn(),
  rejectMutate: vi.fn(),
  reviewPageState: {
    value: {
      records: [
        {
          id: 1,
          username: 'pending-user',
          realName: '待审用户',
          email: 'pending@example.com',
          phone: '13800138000',
          role: 'student',
          department: '计算机学院',
          status: 'pending',
          createdAt: '2026-02-25T08:30:00',
        },
      ] as UserReviewItem[],
      total: 1,
      page: 1,
      size: 10,
      pages: 1,
    },
  },
  queryErrorState: { value: false },
  mutationState: {
    approveError: null as Error | null,
    rejectError: null as Error | null,
  },
  mutationIndexState: { value: 0 },
}))

vi.mock('@/composables/useScrollAnimation', () => ({
  useScrollAnimation: vi.fn(),
}))

vi.mock('@/api/modules/user-review', () => ({
  getUserReviewList: vi.fn(),
  submitUserReview: vi.fn(),
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({
      invalidateQueries: mockInvalidateQueries,
    }),
    useQuery: () => ({
      data: ref(reviewPageState.value),
      isLoading: ref(false),
      isError: ref(queryErrorState.value),
    }),
    useMutation: (config: { onSuccess?: () => void; onError?: (error: unknown) => void }) => {
      mutationIndexState.value += 1
      const isApproveMutation = mutationIndexState.value % 2 === 1

      if (isApproveMutation) {
        return {
          mutate: (payload: number, options?: { onSettled?: () => void }) => {
            approveMutate(payload)
            if (mutationState.approveError) {
              config.onError?.(mutationState.approveError)
              options?.onSettled?.()
              return
            }
            config.onSuccess?.()
            options?.onSettled?.()
          },
        }
      }

      return {
        mutate: (
          payload: { userId: number; comment: string },
          options?: { onSettled?: () => void },
        ) => {
          rejectMutate(payload)
          if (mutationState.rejectError) {
            config.onError?.(mutationState.rejectError)
            options?.onSettled?.()
            return
          }
          config.onSuccess?.()
          options?.onSettled?.()
        },
      }
    },
  }
})

vi.mock('naive-ui', () => ({
  NButton: {
    name: 'NButton',
    props: ['type', 'size', 'loading'],
    emits: ['click'],
    template: '<button @click="$emit(\'click\')"><slot /></button>',
  },
  NIcon: {
    name: 'NIcon',
    props: ['size'],
    template: '<i><slot /></i>',
  },
  NInput: {
    name: 'NInput',
    props: ['value', 'type', 'placeholder', 'clearable', 'autosize'],
    emits: ['update:value', 'keydown'],
    template: `
      <div>
        <slot name="prefix" />
        <textarea
          v-if="type === 'textarea'"
          :value="value"
          :placeholder="placeholder"
          @input="$emit('update:value', $event.target.value)"
        />
        <input
          v-else
          :value="value"
          :placeholder="placeholder"
          @input="$emit('update:value', $event.target.value)"
          @keydown="$emit('keydown', $event)"
        />
      </div>
    `,
  },
  NSelect: {
    name: 'NSelect',
    props: ['value', 'options', 'clearable', 'placeholder'],
    emits: ['update:value'],
    template: `
      <select :value="value ?? ''" @change="$emit('update:value', $event.target.value || null)">
        <option value=""></option>
        <option v-for="option in options" :key="option.value" :value="option.value">
          {{ option.label }}
        </option>
      </select>
    `,
  },
  NPagination: {
    name: 'NPagination',
    props: ['page', 'pageCount'],
    emits: ['update:page'],
    template: '<div />',
  },
  NResult: {
    name: 'NResult',
    props: ['status', 'title', 'description'],
    template: '<div>{{ title }} {{ description }}</div>',
  },
  NEmpty: {
    name: 'NEmpty',
    props: ['description'],
    template: '<div>{{ description }}</div>',
  },
  NSpin: {
    name: 'NSpin',
    props: ['size'],
    template: '<div />',
  },
  NModal: {
    name: 'NModal',
    props: ['show', 'preset', 'title', 'bordered', 'maskClosable'],
    emits: ['update:show'],
    template: '<div v-if="show"><slot /></div>',
  },
  useMessage: () => ({
    success: messageSuccess,
    error: messageError,
    warning: messageWarning,
  }),
}))

vi.mock('@vicons/ionicons5', () => ({
  CheckmarkOutline: { name: 'CheckmarkOutline', template: '<svg />' },
  CloseOutline: { name: 'CloseOutline', template: '<svg />' },
  SearchOutline: { name: 'SearchOutline', template: '<svg />' },
  TimeOutline: { name: 'TimeOutline', template: '<svg />' },
}))

function createWrapper() {
  return mount(UserReviewView)
}

function findButtonByText(wrapper: ReturnType<typeof createWrapper>, text: string) {
  return wrapper.findAll('button').find((button) => button.text().includes(text))
}

describe('UserReviewView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mutationIndexState.value = 0
    queryErrorState.value = false
    mutationState.approveError = null
    mutationState.rejectError = null
    reviewPageState.value = {
      records: [
        {
          id: 1,
          username: 'pending-user',
          realName: '待审用户',
          email: 'pending@example.com',
          phone: '13800138000',
          role: 'student',
          department: '计算机学院',
          status: 'pending',
          createdAt: '2026-02-25T08:30:00',
        },
      ],
      total: 1,
      page: 1,
      size: 10,
      pages: 1,
    }
  })

  it('supports approving pending users', async () => {
    const wrapper = createWrapper()
    expect(wrapper.text()).toContain('@pending-user')

    const approveButton = findButtonByText(wrapper, '通过')
    expect(approveButton).toBeTruthy()
    await approveButton!.trigger('click')

    expect(approveMutate).toHaveBeenCalledWith(1)
    expect(messageSuccess).toHaveBeenCalledWith('已通过用户审核')
    expect(mockInvalidateQueries).toHaveBeenCalledWith({ queryKey: ['user-reviews'] })
  })

  it('shows approve errors from the mutation callback', async () => {
    mutationState.approveError = new Error('审核失败')

    const wrapper = createWrapper()
    const approveButton = findButtonByText(wrapper, '通过')
    await approveButton!.trigger('click')

    expect(messageError).toHaveBeenCalledWith('审核失败')
  })

  it('requires reject comment before submitting', async () => {
    const wrapper = createWrapper()

    const rejectButton = findButtonByText(wrapper, '驳回')
    expect(rejectButton).toBeTruthy()
    await rejectButton!.trigger('click')

    const confirmRejectButton = findButtonByText(wrapper, '确认驳回')
    expect(confirmRejectButton).toBeTruthy()
    await confirmRejectButton!.trigger('click')

    expect(messageWarning).toHaveBeenCalledWith('请输入驳回备注')
    expect(rejectMutate).not.toHaveBeenCalled()
  })

  it('submits reject comments and closes the modal on success', async () => {
    const wrapper = createWrapper()

    const rejectButton = findButtonByText(wrapper, '驳回')
    await rejectButton!.trigger('click')

    const textarea = wrapper.find('textarea')
    await textarea.setValue('资料不完整')

    const confirmRejectButton = findButtonByText(wrapper, '确认驳回')
    await confirmRejectButton!.trigger('click')
    await flushPromises()

    expect(rejectMutate).toHaveBeenCalledWith({ userId: 1, comment: '资料不完整' })
    expect(messageSuccess).toHaveBeenCalledWith('已驳回用户审核')
    expect(mockInvalidateQueries).toHaveBeenCalledWith({ queryKey: ['user-reviews'] })
    expect(wrapper.find('textarea').exists()).toBe(false)
  })

  it('keeps the reject modal open and surfaces errors when rejection fails', async () => {
    mutationState.rejectError = new Error('驳回失败')

    const wrapper = createWrapper()

    const rejectButton = findButtonByText(wrapper, '驳回')
    await rejectButton!.trigger('click')

    await wrapper.find('textarea').setValue('备注内容')
    const confirmRejectButton = findButtonByText(wrapper, '确认驳回')
    await confirmRejectButton!.trigger('click')
    await flushPromises()

    expect(messageError).toHaveBeenCalledWith('驳回失败')
    expect(wrapper.find('textarea').exists()).toBe(true)
  })

  it('renders error state when the review list fails to load', () => {
    queryErrorState.value = true

    const wrapper = createWrapper()

    expect(wrapper.text()).toContain('加载失败')
    expect(wrapper.text()).toContain('无法获取待审核用户列表，请稍后重试')
  })

  it('renders empty state when there are no pending users', () => {
    reviewPageState.value = {
      records: [],
      total: 0,
      page: 1,
      size: 10,
      pages: 0,
    }

    const wrapper = createWrapper()

    expect(wrapper.text()).toContain('暂无待审核用户')
  })
})
