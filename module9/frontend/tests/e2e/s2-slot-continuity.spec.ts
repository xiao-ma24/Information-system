import { expect, test } from './fixtures/e2e.fixture'

test('S2 smoke: 预约时段选择与连续性提示', async ({ page, api, calendarPage }) => {
  await api.setupAuthenticatedSession()
  await api.mockReservationCalendar()

  await calendarPage.goto(1)
  await calendarPage.expectLoaded()

  await calendarPage.selectSlot('09:00-10:00')
  await calendarPage.selectSlot('11:00-12:00')

  const gapHint = calendarPage.gapHint()
  await expect(gapHint).toBeVisible()

  await calendarPage.selectSlot('10:00-11:00')
  await expect(gapHint).toHaveCount(0)
  await expect(calendarPage.selectedRange(/09:00 - 12:00/)).toBeVisible()

  const nextButton = calendarPage.nextStepButtons()
  await expect(nextButton).toHaveCount(1)
  await calendarPage.clickNextStep()
  await expect(page).toHaveURL(/\/reservation\/submit\?/)
})
