import { mount } from '@vue/test-utils'
import StatusBadge from '../StatusBadge.vue'

type EquipmentStatus = 'available' | 'in-use' | 'maintenance' | 'scrapped'

function createWrapper(status: EquipmentStatus) {
  return mount(StatusBadge, {
    props: { status },
  })
}

describe('StatusBadge', () => {
  describe('rendering', () => {
    it('renders the correct text for available status', () => {
      const wrapper = createWrapper('available')
      expect(wrapper.text()).toContain('空闲可用')
    })

    it('renders the correct text for in-use status', () => {
      const wrapper = createWrapper('in-use')
      expect(wrapper.text()).toContain('使用中')
    })

    it('renders the correct text for maintenance status', () => {
      const wrapper = createWrapper('maintenance')
      expect(wrapper.text()).toContain('维护中')
    })

    it('renders the correct text for scrapped status', () => {
      const wrapper = createWrapper('scrapped')
      expect(wrapper.text()).toContain('已报废')
    })
  })

  describe('status colors', () => {
    it('applies emerald styling for available status', () => {
      const wrapper = createWrapper('available')
      const badge = wrapper.find('span')
      expect(badge.classes()).toContain('bg-emerald-50')
      expect(badge.classes()).toContain('text-emerald-700')
    })

    it('applies teal styling for in-use status', () => {
      const wrapper = createWrapper('in-use')
      const badge = wrapper.find('span')
      expect(badge.classes()).toContain('bg-teal-50')
      expect(badge.classes()).toContain('text-teal-700')
    })

    it('applies amber styling for maintenance status', () => {
      const wrapper = createWrapper('maintenance')
      const badge = wrapper.find('span')
      expect(badge.classes()).toContain('bg-amber-50')
      expect(badge.classes()).toContain('text-amber-700')
    })

    it('applies slate styling for scrapped status', () => {
      const wrapper = createWrapper('scrapped')
      const badge = wrapper.find('span')
      expect(badge.classes()).toContain('bg-slate-100')
      expect(badge.classes()).toContain('text-slate-600')
    })
  })

  describe('pulse animation', () => {
    it('shows pulse animation for available status', () => {
      const wrapper = createWrapper('available')
      expect(wrapper.find('.animate-ping').exists()).toBe(true)
    })

    it('does not show pulse animation for in-use status', () => {
      const wrapper = createWrapper('in-use')
      expect(wrapper.find('.animate-ping').exists()).toBe(false)
    })

    it('does not show pulse animation for maintenance status', () => {
      const wrapper = createWrapper('maintenance')
      expect(wrapper.find('.animate-ping').exists()).toBe(false)
    })

    it('does not show pulse animation for scrapped status', () => {
      const wrapper = createWrapper('scrapped')
      expect(wrapper.find('.animate-ping').exists()).toBe(false)
    })
  })

  describe('common styling', () => {
    it('always renders with rounded pill border styling', () => {
      const wrapper = createWrapper('available')
      const badge = wrapper.find('span')
      expect(badge.classes()).toContain('rounded-full')
      expect(badge.classes()).toContain('border')
      expect(badge.classes()).toContain('font-medium')
    })

    it('always renders the indicator dot', () => {
      const wrapper = createWrapper('scrapped')
      const dot = wrapper.find('.relative.inline-flex.h-2.w-2')
      expect(dot.exists()).toBe(true)
    })
  })
})
