import type { ReservationCalendarPage } from './pages/reservation-calendar-page'
import { expect, test } from './fixtures/e2e.fixture'

const GAP_HINT_TEXT = '请仅选择连续时段，避免跨空档提交。'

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

function visibleNextStepButton(calendarPage: ReservationCalendarPage) {
  return calendarPage.nextStepButtons()
}

async function switchToAnotherDate(calendarPage: ReservationCalendarPage) {
  await calendarPage.switchToAnotherDate()
}

test('R3 regression: 非连续时段应显示 gap 提示且不可进入下一步', async ({ api, calendarPage }) => {
  await openCalendar(api.setupAuthenticatedSession, () => api.mockReservationCalendar(), calendarPage)

  await calendarPage.selectSlot('09:00-10:00')
  await calendarPage.selectSlot('11:00-12:00')

  await expect(calendarPage.selectedRange(GAP_HINT_TEXT)).toBeVisible()
  await expect(visibleNextStepButton(calendarPage)).toHaveCount(0)
  await expect(calendarPage.selectedRange(/09:00 - 12:00/)).toHaveCount(0)
})

test('E1 edge: 补选中间时段后 gap 提示消失且摘要恢复', async ({ api, calendarPage }) => {
  await openCalendar(api.setupAuthenticatedSession, () => api.mockReservationCalendar(), calendarPage)

  await calendarPage.selectSlot('09:00-10:00')
  await calendarPage.selectSlot('11:00-12:00')
  await expect(calendarPage.selectedRange(GAP_HINT_TEXT)).toBeVisible()

  await calendarPage.selectSlot('10:00-11:00')
  await expect(calendarPage.selectedRange(GAP_HINT_TEXT)).toHaveCount(0)
  await expect(calendarPage.selectedRange(/09:00 - 12:00/)).toBeVisible()
  await expect(visibleNextStepButton(calendarPage)).toHaveCount(1)
})

test.describe('R4/E3 mobile', () => {
  test.use({ viewport: { width: 390, height: 844 } })

  test('R4 regression: 移动端底部下一步按钮行为与桌面一致', async ({ page, api, calendarPage }) => {
    await openCalendar(api.setupAuthenticatedSession, () => api.mockReservationCalendar(), calendarPage)

    await calendarPage.selectSlot('09:00-10:00')
    await calendarPage.selectSlot('10:00-11:00')

    const nextButtons = visibleNextStepButton(calendarPage)
    await expect(nextButtons).toHaveCount(1)
    await calendarPage.clickNextStep()
    await expect(page).toHaveURL(/\/reservation\/submit\?/)
  })

  test('E3 edge: 移动端已显示底部按钮时切换日期应隐藏按钮', async ({ api, calendarPage }) => {
    await openCalendar(api.setupAuthenticatedSession, () => api.mockReservationCalendar(), calendarPage)

    await calendarPage.selectSlot('09:00-10:00')
    await calendarPage.selectSlot('10:00-11:00')
    await expect(visibleNextStepButton(calendarPage)).toHaveCount(1)

    await switchToAnotherDate(calendarPage)
    await expect(visibleNextStepButton(calendarPage)).toHaveCount(0)
  })
})

test('R1 regression: 切换日期应清空已选时段', async ({ api, calendarPage }) => {
  await openCalendar(api.setupAuthenticatedSession, () => api.mockReservationCalendar(), calendarPage)

  await calendarPage.selectSlot('09:00-10:00')
  await calendarPage.selectSlot('10:00-11:00')
  await expect(calendarPage.selectedRange(/09:00 - 11:00/)).toBeVisible()
  await expect(visibleNextStepButton(calendarPage)).toHaveCount(1)

  await switchToAnotherDate(calendarPage)
  await expect(visibleNextStepButton(calendarPage)).toHaveCount(0)
  await expect(calendarPage.selectedRange(/09:00 - 11:00/)).toHaveCount(0)
})
