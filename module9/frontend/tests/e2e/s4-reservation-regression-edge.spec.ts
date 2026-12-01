import { expect, test } from './fixtures/e2e.fixture'

test('R2 regression: 未选时段时不可进入下一步且不跳转', async ({ page, api, calendarPage }) => {
  await api.setupAuthenticatedSession()
  await api.mockReservationCalendar()

  await calendarPage.goto(1)
  await calendarPage.expectLoaded()
  const nextButton = calendarPage.nextStepButtons()
  await expect(nextButton).toHaveCount(0)

  await expect(calendarPage.selectedRange('请选择预约时段')).toHaveCount(0)
  await expect(page).toHaveURL(/\/reservation\/1(?:\?.*)?$/)
})

test('E2 edge: 已选时段再次点击应取消选中', async ({ api, calendarPage }) => {
  await api.setupAuthenticatedSession()
  await api.mockReservationCalendar()

  await calendarPage.goto(1)
  await calendarPage.expectLoaded()

  const slot = calendarPage.slot('09:00-10:00')
  const nextButton = calendarPage.nextStepButtons()

  await slot.click()
  await expect(calendarPage.selectedRange(/09:00 - 10:00/)).toBeVisible()
  await expect(nextButton).toHaveCount(1)

  await slot.click()
  await expect(nextButton).toHaveCount(0)
  await expect(calendarPage.selectedRange(/09:00 - 10:00/)).toHaveCount(0)
})

test('R5 regression: 提交页缺必要参数时提交按钮禁用且不发创建请求', async ({ page, api, submitPage }) => {
  let submitCount = 0

  await api.setupAuthenticatedSession()
  await api.mockReservationSubmit(() => {
    submitCount += 1
  })

  await submitPage.goto({
    equipmentId: 1,
    date: '2026-03-01',
    startTime: '09:00',
  })
  await submitPage.expectLoaded()

  const submitButton = submitPage.submitButton()
  await expect(submitButton).toBeDisabled()
  await submitPage.fillPurpose('缺参用例校验')
  await expect(submitButton).toBeDisabled()
  await expect.poll(() => submitCount).toBe(0)
  await expect(page).toHaveURL(/\/reservation\/submit/)
})
