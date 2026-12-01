import { expect, test } from './fixtures/e2e.fixture'

test('R6 regression: 提交中双击提交按钮仅发送一次请求', async ({ page, api, submitPage }) => {
  let submitCount = 0

  await api.setupAuthenticatedSession()
  await api.mockReservationSubmitDelayed(700, () => {
    submitCount += 1
  })

  await submitPage.goto({
    equipmentId: 1,
    date: '2026-03-01',
    startTime: '09:00',
    endTime: '10:00',
  })

  const submitButton = submitPage.submitButton()
  await submitPage.fillPurpose('双击提交防重入验证')
  await expect(submitButton).toBeEnabled()

  await submitPage.doubleSubmit()

  await expect.poll(() => submitCount).toBe(1)
  await expect(page).toHaveURL(/\/my-reservations/)
})

test('E4 edge: 创建预约接口失败时停留当前页并显示错误', async ({ page, api, submitPage }) => {
  let submitCount = 0

  await api.setupAuthenticatedSession()
  await api.mockReservationSubmitFailure(() => {
    submitCount += 1
  })

  await submitPage.goto({
    equipmentId: 1,
    date: '2026-03-01',
    startTime: '09:00',
    endTime: '10:00',
  })

  await submitPage.fillPurpose('接口失败回归验证')
  await submitPage.submit()

  await expect(submitPage.summary('预约失败模拟')).toBeVisible()
  await expect.poll(() => submitCount).toBe(1)
  await expect(page).toHaveURL(/\/reservation\/submit/)
})

test('E5 edge: 参与人数不能降低到 1 以下', async ({ api, submitPage }) => {
  let submitCount = 0

  await api.setupAuthenticatedSession()
  await api.mockReservationSubmit(() => {
    submitCount += 1
  })

  await submitPage.goto({
    equipmentId: 1,
    date: '2026-03-01',
    startTime: '09:00',
    endTime: '10:00',
  })

  const participantsInput = submitPage.participantsInput()
  const minusButton = submitPage.participantsMinusButton()
  await expect(minusButton).toBeDisabled()
  await expect(participantsInput).toHaveValue('1')

  await expect(participantsInput).toHaveValue('1')

  await submitPage.fillPurpose('人数下限校验')
  await submitPage.submit()
  await expect.poll(() => submitCount).toBe(1)
})

test('E6 edge: 日历接口失败时显示加载失败结果态', async ({ page, api, calendarPage }) => {
  await api.setupAuthenticatedSession()
  await api.mockReservationCalendarFailure({ failSlots: true, failEquipment: false })

  await calendarPage.goto(1)

  await expect(calendarPage.selectedRange('加载失败')).toBeVisible()
  await expect(calendarPage.selectedRange('无法获取预约信息，请稍后重试')).toBeVisible()
  await expect(page).toHaveURL(/\/reservation\/1/)
})
