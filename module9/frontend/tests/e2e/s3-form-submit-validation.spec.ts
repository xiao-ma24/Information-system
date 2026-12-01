import { expect, test } from './fixtures/e2e.fixture'

test('S3 smoke: 预约表单提交按钮与提交前校验', async ({ page, api, submitPage }) => {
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

  await submitPage.expectLoaded()
  await expect(submitPage.summary('2026-03-01 09:00 - 10:00')).toBeVisible()

  const submitButton = submitPage.submitButton()
  await expect(submitButton).toBeEnabled()
  await submitPage.submit()

  await expect(submitPage.summary('请输入使用目的')).toBeVisible()
  expect(submitCount).toBe(0)

  await submitPage.fillPurpose('课程实验验证')
  await submitPage.submit()

  await expect.poll(() => submitCount).toBe(1)
  await expect(page).toHaveURL(/\/my-reservations/)
})
