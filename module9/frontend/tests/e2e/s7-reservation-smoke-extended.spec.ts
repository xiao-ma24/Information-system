import type { ReservationCalendarPage } from './pages/reservation-calendar-page'
import { expect, test } from './fixtures/e2e.fixture'

async function openCalendar(
  setupAuthenticatedSession: () => Promise<void>,
  mockReservationCalendar: () => Promise<void>,
  calendarPage: ReservationCalendarPage,
) {
  await setupAuthenticatedSession()
  await mockReservationCalendar()
  await calendarPage.goto(1)
  await calendarPage.expectLoaded()
}

async function goToReservationForm(
  setupAuthenticatedSession: () => Promise<void>,
  mockReservationCalendar: () => Promise<void>,
  calendarPage: ReservationCalendarPage,
) {
  await openCalendar(setupAuthenticatedSession, mockReservationCalendar, calendarPage)
  await calendarPage.selectSlot('09:00-10:00')
  await calendarPage.selectSlot('10:00-11:00')
  await calendarPage.clickNextStep()
}

test('S4 smoke: 不可用时段按钮不可选中', async ({ api, calendarPage }) => {
  await api.setupAuthenticatedSession()
  await api.mockReservationCalendar({ slots: api.slotsWithUnavailable })
  await calendarPage.goto(1)

  const unavailableSlot = calendarPage.slot('10:00-11:00')
  await expect(unavailableSlot).toBeDisabled()
  await unavailableSlot.click({ force: true })

  await expect(calendarPage.selectedRange(/10:00 - 11:00/)).toHaveCount(0)
  await expect(calendarPage.nextStepButtons()).toHaveCount(0)
})

test('S5 smoke: 历史日期不可选', async ({ api, calendarPage }) => {
  await openCalendar(api.setupAuthenticatedSession, () => api.mockReservationCalendar(), calendarPage)

  const dateInput = calendarPage.dateInput()
  const originalValue = await dateInput.inputValue()

  await calendarPage.openDatePicker()
  const disabledDate = calendarPage.disabledDate()
  await expect(disabledDate).toBeVisible()
  await disabledDate.click({ force: true })

  await expect(dateInput).toHaveValue(originalValue)
})

test('S6 smoke: 提交页返回与取消均可回到上一步', async ({ page, api, calendarPage, submitPage }) => {
  await goToReservationForm(api.setupAuthenticatedSession, () => api.mockReservationCalendar(), calendarPage)
  await expect(page).toHaveURL(/\/reservation\/submit\?/)
  await submitPage.cancelButton().click()
  await expect(page).toHaveURL(/\/reservation\/1/)

  await calendarPage.selectSlot('09:00-10:00')
  await calendarPage.selectSlot('10:00-11:00')
  await calendarPage.clickNextStep()
  await expect(page).toHaveURL(/\/reservation\/submit\?/)

  await submitPage.backButton().click()
  await expect(page).toHaveURL(/\/reservation\/1/)
})
