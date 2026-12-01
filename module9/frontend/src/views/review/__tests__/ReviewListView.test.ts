import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import ReviewListView from '../ReviewListView.vue'

const mockPush = vi.fn()

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return { ...actual, useRouter: () => ({ push: mockPush, currentRoute: ref({ path: '/admin/reviews' }) }) }
})

vi.mock('@/api/modules/lab', () => ({
  getLabList: vi.fn().mockResolvedValue({ data: { data: { records: [], total: 0 } } }),
}))

vi.mock('@/api/modules/review', () => ({
  getPendingReviews: vi.fn(),
  getReviewedList: vi.fn(),
}))

vi.mock('@/api/modules/reservation', () => ({
  getRescheduleList: vi.fn().mockResolvedValue({ data: { data: { records: [], total: 0 } } }),
  reviewReschedule: vi.fn(),
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: () => ({
      data: ref({
        records: [{ id: 1, status: 'pending', equipmentName: '显微镜', labName: '光学室', userName: '张三', date: '2026-03-01', startTime: '10:00', endTime: '11:00' }],
        total: 1,
        page: 1,
        size: 10,
        pages: 1,
      }),
      isLoading: ref(false),
      isError: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'size', 'secondary'], emits: ['click'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type', 'size'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn(), warning: vi.fn() }),
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('ReviewListView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('directly displays 申请：xxxxx实验室 without extra pending badge', () => {
    const wrapper = mount(ReviewListView)
    expect(wrapper.text()).toContain('申请：光学室')
    expect(wrapper.text()).toContain('查看详情')
  })

  it('navigates to detail review page when clicking 查看详情', async () => {
    const wrapper = mount(ReviewListView)
    const detailBtn = wrapper.findAll('button').find((b) => b.text().includes('查看详情'))
    expect(detailBtn).toBeDefined()
    await detailBtn!.trigger('click')
    expect(mockPush).toHaveBeenCalledWith('/admin/reviews/1')
  })
})
