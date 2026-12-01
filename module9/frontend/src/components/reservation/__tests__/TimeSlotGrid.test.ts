import { mount } from '@vue/test-utils'
import TimeSlotGrid from '../TimeSlotGrid.vue'
import type { TimeSlot } from '@/api/types/reservation'
import { RESERVATION_SLOT_LEGEND_TEXT } from '@/constants/reservation'

const availableSlot: TimeSlot = {
  startTime: '08:00',
  endTime: '09:00',
  available: true,
}

const occupiedSlot: TimeSlot = {
  startTime: '09:00',
  endTime: '10:00',
  available: false,
  reservationId: 100,
}

const availableSlot2: TimeSlot = {
  startTime: '10:00',
  endTime: '11:00',
  available: true,
}

function createWrapper(props: { slots: TimeSlot[]; selectedSlots?: string[] }) {
  return mount(TimeSlotGrid, {
    props: {
      selectedSlots: [],
      ...props,
    },
  })
}

describe('TimeSlotGrid', () => {
  describe('rendering', () => {
    it('renders legend text', () => {
      const wrapper = createWrapper({ slots: [] })
      expect(wrapper.text()).toContain(RESERVATION_SLOT_LEGEND_TEXT.available)
      expect(wrapper.text()).toContain(RESERVATION_SLOT_LEGEND_TEXT.selected)
      expect(wrapper.text()).toContain(RESERVATION_SLOT_LEGEND_TEXT.occupied)
    })

    it('renders slot buttons for each time slot', () => {
      const slots = [availableSlot, occupiedSlot, availableSlot2]
      const wrapper = createWrapper({ slots })
      expect(wrapper.findAll('button')).toHaveLength(3)
    })

    it('renders start and end time in each slot button', () => {
      const wrapper = createWrapper({ slots: [availableSlot] })
      const button = wrapper.find('button')
      expect(button.text()).toContain('08:00')
      expect(button.text()).toContain('09:00')
    })

    it('renders no buttons when slots array is empty', () => {
      const wrapper = createWrapper({ slots: [] })
      expect(wrapper.findAll('button')).toHaveLength(0)
    })

    it('sets data-testid on each slot button', () => {
      const wrapper = createWrapper({ slots: [availableSlot] })
      expect(wrapper.find('[data-testid="slot-08:00-09:00"]').exists()).toBe(true)
    })
  })

  describe('slot states', () => {
    it('disables occupied slot buttons', () => {
      const wrapper = createWrapper({ slots: [occupiedSlot] })
      expect(wrapper.find('button').attributes('disabled')).toBeDefined()
    })

    it('does not disable available slot buttons', () => {
      const wrapper = createWrapper({ slots: [availableSlot] })
      expect(wrapper.find('button').attributes('disabled')).toBeUndefined()
    })

    it('applies occupied class to unavailable slot', () => {
      const wrapper = createWrapper({ slots: [occupiedSlot] })
      expect(wrapper.find('button').classes()).toContain('cursor-not-allowed')
    })

    it('applies Precision Teal selected class to selected slot', () => {
      const wrapper = createWrapper({
        slots: [availableSlot],
        selectedSlots: ['08:00-09:00'],
      })
      const button = wrapper.find('button')
      expect(button.classes()).toContain('bg-[#0D9488]')
    })

    it('applies available class to unselected available slot', () => {
      const wrapper = createWrapper({
        slots: [availableSlot],
        selectedSlots: [],
      })
      expect(wrapper.find('button').classes()).toContain('cursor-pointer')
    })
  })

  describe('interactions', () => {
    it('emits update:selectedSlots with slot key when clicking available slot', async () => {
      const wrapper = createWrapper({ slots: [availableSlot] })
      await wrapper.find('button').trigger('click')
      expect(wrapper.emitted('update:selectedSlots')).toBeTruthy()
      expect(wrapper.emitted('update:selectedSlots')![0]).toEqual([['08:00-09:00']])
    })

    it('emits update:selectedSlots removing key when clicking selected slot', async () => {
      const wrapper = createWrapper({
        slots: [availableSlot],
        selectedSlots: ['08:00-09:00'],
      })
      await wrapper.find('button').trigger('click')
      expect(wrapper.emitted('update:selectedSlots')![0]).toEqual([[]])
    })

    it('does not emit when clicking occupied slot', async () => {
      const wrapper = createWrapper({ slots: [occupiedSlot] })
      await wrapper.find('button').trigger('click')
      expect(wrapper.emitted('update:selectedSlots')).toBeFalsy()
    })

    it('appends to existing selected slots when selecting additional slot', async () => {
      const wrapper = createWrapper({
        slots: [availableSlot, availableSlot2],
        selectedSlots: ['08:00-09:00'],
      })
      const buttons = wrapper.findAll('button')
      await buttons[1].trigger('click')
      expect(wrapper.emitted('update:selectedSlots')![0]).toEqual([['08:00-09:00', '10:00-11:00']])
    })

    it('removes only the clicked slot from selected slots', async () => {
      const wrapper = createWrapper({
        slots: [availableSlot, availableSlot2],
        selectedSlots: ['08:00-09:00', '10:00-11:00'],
      })
      const buttons = wrapper.findAll('button')
      await buttons[0].trigger('click')
      expect(wrapper.emitted('update:selectedSlots')![0]).toEqual([['10:00-11:00']])
    })
  })
})
