import { expect, test } from './fixtures/e2e.fixture'
import { mockMyReservationsApis, mockStudentEquipmentApis } from './mock-api'

test('S8 smoke: 设备列表预约按钮可点击，关键不可用态保持禁用', async ({ page, api, calendarPage }) => {
  await api.setupAuthenticatedSession()
  await mockStudentEquipmentApis(page)
  await api.mockReservationCalendar({ equipmentId: 1, slots: api.slotsWithUnavailable })

  await page.goto('/equipment')
  await expect(page.getByText('实验设备')).toBeVisible()
  await expect(page.getByText('暂不可预约')).toBeVisible()

  const bookButton = page.getByRole('button', { name: '立即预约' })
  await expect(bookButton).toHaveCount(1)
  await expect(bookButton).toBeEnabled()

  await bookButton.click()
  await expect(page).toHaveURL(/\/reservation\/1(?:\?.*)?$/)
  await calendarPage.expectLoaded()

  await expect(calendarPage.slot('10:00-11:00')).toBeDisabled()
})

test('R8 regression: 我的预约仅可取消状态显示取消按钮且可点击', async ({ page, api }) => {
  let cancelCount = 0

  await api.setupAuthenticatedSession()
  await mockMyReservationsApis(page, {
    onCancel: () => {
      cancelCount += 1
    },
  })

  await page.goto('/my-reservations')

  await expect(page.getByRole('heading', { name: '我的预约' })).toBeVisible()
  await expect(page.getByRole('button', { name: '详情' })).toHaveCount(2)

  const cancelButton = page.getByRole('button', { name: '取消' })
  await expect(cancelButton).toHaveCount(1)
  await expect(cancelButton).toBeEnabled()

  await cancelButton.click()

  await expect.poll(() => cancelCount).toBe(1)
  await expect(page).toHaveURL(/\/my-reservations(?:\?.*)?$/)
})
