import { mount } from '@vue/test-utils'
import ReservationCard from '../ReservationCard.vue'
import type { Reservation, ReservationStatus } from '@/api/types/reservation'
import { RESERVATION_CARD_TEXT, RESERVATION_STATUS_LABELS } from '@/constants/reservation'

vi.mock('naive-ui', () => ({
  NIcon: {
    name: 'NIcon',
    template: '<i><slot /></i>',
    props: ['size'],
  },
}))

vi.mock('@vicons/ionicons5', () => ({
  CalendarOutline: { name: 'CalendarOutline', template: '<svg />' },
  TimeOutline: { name: 'TimeOutline', template: '<svg />' },
  CloseCircleOutline: { name: 'CloseCircleOutline', template: '<svg />' },
  EyeOutline: { name: 'EyeOutline', template: '<svg />' },
}))

function createReservation(overrides: Partial<Reservation> = {}): Reservation {
  return {
    id: 1,
    userId: 100,
    userName: 'John',
    equipmentId: 200,
    equipmentName: 'Microscope',
    labName: 'Biology Lab',
    date: '2026-03-01',
    startTime: '09:00',
    endTime: '11:00',
    purpose: 'Research experiment',
    participants: 3,
    status: 'pending',
    createdAt: '2026-02-28T10:00:00Z',
    updatedAt: '2026-02-28T10:00:00Z',
    ...overrides,
  }
}

function createWrapper(reservation: Reservation = createReservation()) {
  return mount(ReservationCard, {
    props: { reservation },
  })
}

describe('ReservationCard', () => {
  describe('rendering', () => {
    it('renders equipment name', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('Microscope')
    })

    it('falls back to lab name when equipmentName is absent', () => {
      const wrapper = createWrapper(createReservation({ equipmentId: undefined, equipmentName: undefined }))
      expect(wrapper.text()).toContain('Biology Lab')
    })

    it('renders reservation date', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('2026-03-01')
    })

    it('renders time range', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('09:00')
      expect(wrapper.text()).toContain('11:00')
    })

    it('renders purpose text', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('Research experiment')
    })

    it('renders detail button text from constants', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain(RESERVATION_CARD_TEXT.detail)
    })
  })

  describe('status labels', () => {
    const statuses: ReservationStatus[] = ['pending', 'approved', 'rejected', 'cancelled', 'completed', 'in-use']

    statuses.forEach((status) => {
      it(`renders correct label for ${status} status`, () => {
        const wrapper = createWrapper(createReservation({ status }))
        expect(wrapper.text()).toContain(RESERVATION_STATUS_LABELS[status])
      })
    })
  })

  describe('status tag colors', () => {
    it('applies amber pill for pending status', () => {
      const wrapper = createWrapper(createReservation({ status: 'pending' }))
      const tag = wrapper.find('.status-tag')
      expect(tag.classes()).toContain('bg-amber-50')
    })

    it('applies emerald pill for approved status', () => {
      const wrapper = createWrapper(createReservation({ status: 'approved' }))
      const tag = wrapper.find('.status-tag')
      expect(tag.classes()).toContain('bg-emerald-50')
    })

    it('applies rose pill for rejected status', () => {
      const wrapper = createWrapper(createReservation({ status: 'rejected' }))
      const tag = wrapper.find('.status-tag')
      expect(tag.classes()).toContain('bg-rose-50')
    })

    it('applies sky pill for completed status', () => {
      const wrapper = createWrapper(createReservation({ status: 'completed' }))
      const tag = wrapper.find('.status-tag')
      expect(tag.classes()).toContain('bg-sky-50')
    })

    it('applies teal pill for in-use status', () => {
      const wrapper = createWrapper(createReservation({ status: 'in-use' }))
      const tag = wrapper.find('.status-tag')
      expect(tag.classes()).toContain('bg-teal-50')
    })
  })

  describe('cancel button visibility', () => {
    it('shows cancel button for pending status', () => {
      const wrapper = createWrapper(createReservation({ status: 'pending' }))
      expect(wrapper.text()).toContain(RESERVATION_CARD_TEXT.cancel)
    })

    it('shows cancel button for approved status', () => {
      const wrapper = createWrapper(createReservation({ status: 'approved' }))
      expect(wrapper.text()).toContain(RESERVATION_CARD_TEXT.cancel)
    })

    it('hides cancel button for rejected status', () => {
      const wrapper = createWrapper(createReservation({ status: 'rejected' }))
      const cancelBtn = wrapper.findAll('button').find((b) => b.text().includes(RESERVATION_CARD_TEXT.cancel))
      expect(cancelBtn).toBeUndefined()
    })

    it('hides cancel button for cancelled status', () => {
      const wrapper = createWrapper(createReservation({ status: 'cancelled' }))
      const cancelBtn = wrapper.findAll('button').find((b) => b.text().includes(RESERVATION_CARD_TEXT.cancel))
      expect(cancelBtn).toBeUndefined()
    })

    it('hides cancel button for completed status', () => {
      const wrapper = createWrapper(createReservation({ status: 'completed' }))
      const cancelBtn = wrapper.findAll('button').find((b) => b.text().includes(RESERVATION_CARD_TEXT.cancel))
      expect(cancelBtn).toBeUndefined()
    })

    it('hides cancel button for in-use status', () => {
      const wrapper = createWrapper(createReservation({ status: 'in-use' }))
      const cancelBtn = wrapper.findAll('button').find((b) => b.text().includes(RESERVATION_CARD_TEXT.cancel))
      expect(cancelBtn).toBeUndefined()
    })
  })

  describe('events', () => {
    it('emits detail event with reservation id when detail button is clicked', async () => {
      const wrapper = createWrapper(createReservation({ id: 77 }))
      const detailBtn = wrapper.findAll('button').find((b) => b.text().includes(RESERVATION_CARD_TEXT.detail))
      await detailBtn!.trigger('click')
      expect(wrapper.emitted('detail')).toBeTruthy()
      expect(wrapper.emitted('detail')![0]).toEqual([77])
    })

    it('emits cancel event with reservation id when cancel button is clicked', async () => {
      const wrapper = createWrapper(createReservation({ id: 77, status: 'pending' }))
      const cancelBtn = wrapper.findAll('button').find((b) => b.text().includes(RESERVATION_CARD_TEXT.cancel))
      await cancelBtn!.trigger('click')
      expect(wrapper.emitted('cancel')).toBeTruthy()
      expect(wrapper.emitted('cancel')![0]).toEqual([77])
    })
  })
})
