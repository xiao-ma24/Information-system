import { test as base, expect } from '@playwright/test'
import {
  mockAdminReviewApis,
  mockAdminRulesApis,
  mockReservationCalendarApis,
  mockReservationCalendarFailureApis,
  mockReservationSubmitApis,
  mockReservationSubmitDelayedApis,
  mockReservationSubmitFailureApis,
  mockSlotsWithGap,
  mockSlotsWithUnavailable,
  setupAuthenticatedSession,
} from '../mock-api'
import { LoginPage } from '../pages/login-page'
import { ReservationCalendarPage } from '../pages/reservation-calendar-page'
import { ReservationSubmitPage } from '../pages/reservation-submit-page'

type ApiFixture = {
  setupAuthenticatedSession: (options?: Parameters<typeof setupAuthenticatedSession>[1]) => Promise<void>
  mockReservationCalendar: (options?: Parameters<typeof mockReservationCalendarApis>[1]) => Promise<void>
  mockReservationCalendarFailure: (
    options?: Parameters<typeof mockReservationCalendarFailureApis>[1],
  ) => Promise<void>
  mockReservationSubmit: (onCreateReservation: () => void) => Promise<void>
  mockReservationSubmitDelayed: (delayMs: number, onCreateReservation: () => void) => Promise<void>
  mockReservationSubmitFailure: (onCreateReservation: () => void, failMessage?: string) => Promise<void>
  mockAdminReviewList: (options?: Parameters<typeof mockAdminReviewApis>[1]) => Promise<void>
  mockAdminRulesList: (options?: Parameters<typeof mockAdminRulesApis>[1]) => Promise<void>
  slotsWithGap: typeof mockSlotsWithGap
  slotsWithUnavailable: typeof mockSlotsWithUnavailable
}

type E2EFixtures = {
  loginPage: LoginPage
  calendarPage: ReservationCalendarPage
  submitPage: ReservationSubmitPage
  api: ApiFixture
}

export const test = base.extend<E2EFixtures>({
  loginPage: async ({ page }, use) => {
    await use(new LoginPage(page))
  },
  calendarPage: async ({ page }, use) => {
    await use(new ReservationCalendarPage(page))
  },
  submitPage: async ({ page }, use) => {
    await use(new ReservationSubmitPage(page))
  },
  api: async ({ page }, use) => {
    await use({
      setupAuthenticatedSession: (options) => setupAuthenticatedSession(page, options),
      mockReservationCalendar: (options) => mockReservationCalendarApis(page, options),
      mockReservationCalendarFailure: (options) => mockReservationCalendarFailureApis(page, options),
      mockReservationSubmit: (onCreateReservation) => mockReservationSubmitApis(page, onCreateReservation),
      mockReservationSubmitDelayed: (delayMs, onCreateReservation) =>
        mockReservationSubmitDelayedApis(page, delayMs, onCreateReservation),
      mockReservationSubmitFailure: (onCreateReservation, failMessage) =>
        mockReservationSubmitFailureApis(page, onCreateReservation, failMessage),
      mockAdminReviewList: (options) => mockAdminReviewApis(page, options),
      mockAdminRulesList: (options) => mockAdminRulesApis(page, options),
      slotsWithGap: mockSlotsWithGap,
      slotsWithUnavailable: mockSlotsWithUnavailable,
    })
  },
})

export { expect }
