import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import UsageStatusView from '../UsageStatusView.vue'

vi.mock('@/composables/useScrollAnimation', () => ({ useScrollAnimation: vi.fn() }))
vi.mock('@/composables/useRealtime', () => ({
  useRealtime: () => ({ connected: ref(true), data: ref(null), disconnect: vi.fn() }),
}))
vi.mock('@/api/modules/usage', () => ({ getRealtimeStatus: vi.fn().mockResolvedValue({ data: { data: [] } }) }))
vi.mock('@/api/modules/lab', () => ({ getLabList: vi.fn().mockResolvedValue({ data: { data: { records: [] } } }) }))
vi.mock('@/components/equipment/EquipmentStatusGrid.vue', () => ({ default: { template: '<div class="status-grid" />' } }))

vi.mock('naive-ui', () => ({
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size', 'color'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options', 'placeholder', 'clearable', 'filterable'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NSwitch: { name: 'NSwitch', template: '<input type="checkbox" />', props: ['value', 'size'] },
}))

vi.mock('@vicons/ionicons5', async () => {
  const actual = await vi.importActual('@vicons/ionicons5')
  return actual
})

describe('UsageStatusView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders connection status indicator', () => {
    const wrapper = mount(UsageStatusView)
    expect(wrapper.text()).toContain('实时推送连接正常')
  })

  it('renders empty state when no data', () => {
    const wrapper = mount(UsageStatusView)
    expect(wrapper.text()).toContain('设备状态')
    expect(wrapper.text()).toContain('设备总数')
  })
})
