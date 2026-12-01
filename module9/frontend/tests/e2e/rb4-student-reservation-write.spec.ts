import { expect, test } from '@playwright/test'
import { ReservationCalendarPage } from './pages/reservation-calendar-page'
import { ReservationSubmitPage } from './pages/reservation-submit-page'
import {
  REAL_BACKEND_WRITE_ENABLED,
  REAL_BACKEND_WRITE_SKIP_MESSAGE,
  loginThroughUi,
} from './real-backend'

test.describe('RB4 real backend student reservation write flow', () => {
  test.skip(!REAL_BACKEND_WRITE_ENABLED, REAL_BACKEND_WRITE_SKIP_MESSAGE)

  test('student can create a reservation and see it in my reservations', async ({ page }) => {
    const calendarPage = new ReservationCalendarPage(page)
    const submitPage = new ReservationSubmitPage(page)
    const purpose = `E2E real backend reservation ${Date.now()}`

    await loginThroughUi(page, 'student')

    await calendarPage.goto(7)
    await calendarPage.expectLoaded()
    await calendarPage.switchToAnotherDate()
    await calendarPage.selectFirstAvailableSlot()
    await expect(calendarPage.nextStepButtons().first()).toBeVisible()
    await calendarPage.clickNextStep()

    await submitPage.expectLoaded()
    await submitPage.fillPurpose(purpose)
    await submitPage.submit()

    await expect(page).toHaveURL(/\/my-reservations$/)
    await expect(page.getByText(purpose)).toBeVisible()
    await expect(page.getByText('待审核').first()).toBeVisible()
  })
})
