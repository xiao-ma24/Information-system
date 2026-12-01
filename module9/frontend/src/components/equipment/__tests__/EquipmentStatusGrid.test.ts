import { mount } from '@vue/test-utils'
import EquipmentStatusGrid from '../EquipmentStatusGrid.vue'
import type { EquipmentRealtimeStatus } from '@/api/types/usage'

vi.mock('naive-ui', () => ({
  NIcon: {
    name: 'NIcon',
    template: '<i><slot /></i>',
    props: ['size'],
  },
}))

vi.mock('@vicons/ionicons5', () => ({
  TimeOutline: {
    name: 'TimeOutline',
    template: '<svg />',
  },
}))

function createItem(overrides: Partial<EquipmentRealtimeStatus> = {}): EquipmentRealtimeStatus {
  return {
    equipmentId: 1,
    equipmentName: '光谱分析仪',
    status: 'available',
    ...overrides,
  }
}

function createWrapper(items: EquipmentRealtimeStatus[] = [createItem()]) {
  return mount(EquipmentStatusGrid, {
    props: { items },
  })
}

describe('EquipmentStatusGrid', () => {
  describe('rendering', () => {
    it('renders equipment name', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('光谱分析仪')
    })

    it('renders multiple items', () => {
      const items = [
        createItem({ equipmentId: 1, equipmentName: '设备A' }),
        createItem({ equipmentId: 2, equipmentName: '设备B' }),
        createItem({ equipmentId: 3, equipmentName: '设备C' }),
      ]
      const wrapper = createWrapper(items)
      expect(wrapper.text()).toContain('设备A')
      expect(wrapper.text()).toContain('设备B')
      expect(wrapper.text()).toContain('设备C')
    })

    it('renders empty grid when no items', () => {
      const wrapper = createWrapper([])
      expect(wrapper.findAll('h4')).toHaveLength(0)
    })
  })

  describe('status labels', () => {
    it('shows "空闲" for available status', () => {
      const wrapper = createWrapper([createItem({ status: 'available' })])
      expect(wrapper.text()).toContain('空闲')
    })

    it('shows "使用中" for in-use status', () => {
      const wrapper = createWrapper([createItem({ status: 'in-use' })])
      expect(wrapper.text()).toContain('使用中')
    })

    it('shows "已锁定" for locked status', () => {
      const wrapper = createWrapper([createItem({ status: 'locked' })])
      expect(wrapper.text()).toContain('已锁定')
    })

    it('shows "维护中" for maintenance status', () => {
      const wrapper = createWrapper([createItem({ status: 'maintenance' })])
      expect(wrapper.text()).toContain('维护中')
    })

    it('shows "已报废" for scrapped status', () => {
      const wrapper = createWrapper([createItem({ status: 'scrapped' })])
      expect(wrapper.text()).toContain('已报废')
    })
  })

  describe('current user display', () => {
    it('shows current user name when present', () => {
      const wrapper = createWrapper([createItem({ currentUser: '张三', status: 'in-use' })])
      expect(wrapper.text()).toContain('张三')
    })

    it('shows user initial', () => {
      const wrapper = createWrapper([createItem({ currentUser: '李四', status: 'in-use' })])
      expect(wrapper.text()).toContain('李')
    })

    it('does not show user section when no current user', () => {
      const wrapper = createWrapper([createItem({ currentUser: undefined })])
      // No user avatar or name should be present
      const userAvatars = wrapper.findAll('.w-6.h-6')
      expect(userAvatars).toHaveLength(0)
    })
  })

  describe('estimated end time', () => {
    it('shows estimated end time when present', () => {
      const wrapper = createWrapper([createItem({ estimatedEndTime: '15:30', status: 'in-use' })])
      expect(wrapper.text()).toContain('预计 15:30 结束')
    })

    it('does not show end time when not present', () => {
      const wrapper = createWrapper([createItem({ estimatedEndTime: undefined })])
      expect(wrapper.text()).not.toContain('预计')
    })
  })

  describe('pulse animation', () => {
    it('shows ping animation for available status', () => {
      const wrapper = createWrapper([createItem({ status: 'available' })])
      expect(wrapper.find('.animate-ping').exists()).toBe(true)
    })

    it('does not show ping animation for in-use status', () => {
      const wrapper = createWrapper([createItem({ status: 'in-use' })])
      expect(wrapper.find('.animate-ping').exists()).toBe(false)
    })
  })

  describe('unknown status fallback', () => {
    it('falls back to scrapped config for unknown status', () => {
      const wrapper = createWrapper([createItem({ status: 'unknown' as EquipmentRealtimeStatus['status'] })])
      expect(wrapper.text()).toContain('已报废')
    })
  })
})
