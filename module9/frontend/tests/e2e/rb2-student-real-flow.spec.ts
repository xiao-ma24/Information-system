import { expect, test } from '@playwright/test'
import {
  REAL_BACKEND_ENABLED,
  REAL_BACKEND_SKIP_MESSAGE,
  loginThroughUi,
} from './real-backend'

test.describe('RB2 real backend student flows', () => {
  test.skip(!REAL_BACKEND_ENABLED, REAL_BACKEND_SKIP_MESSAGE)

  test('student can browse notifications and jump into reservation detail', async ({ page }) => {
    await loginThroughUi(page, 'student')

    await page.goto('/notifications')
    await expect(page.getByRole('heading', { name: '消息通知' })).toBeVisible()
    await expect(page.getByText('预约已提交').first()).toBeVisible()

    await page.getByText('预约已提交').first().click()

    await expect(page).toHaveURL(/\/my-reservations\/\d+$/)
    await expect(page.getByText('申请人')).toBeVisible()
    await expect(page.getByText('预约时段')).toBeVisible()
  })

  test('student can browse equipment, open detail, and enter the reservation calendar', async ({ page }) => {
    await loginThroughUi(page, 'student')

    await page.goto('/equipment')
    await expect(page.getByRole('heading', { name: '实验设备' })).toBeVisible()
    await expect(page.getByText('激光干涉仪').first()).toBeVisible()

    await page.getByText('激光干涉仪').first().click()

    await expect(page).toHaveURL(/\/equipment\/\d+$/)
    await expect(page.getByRole('button', { name: '预约此设备' })).toBeVisible()

    await page.getByRole('button', { name: '预约此设备' }).click()

    await expect(page).toHaveURL(/\/reservation\/\d+$/)
    await expect(page.getByText('选择预约日期与时段')).toBeVisible()
  })

  test('student can browse labs and inspect lab equipment inventory', async ({ page }) => {
    await loginThroughUi(page, 'student')

    await page.goto('/labs')
    await expect(page.getByRole('heading', { name: '实验室管理' })).toBeVisible()
    await expect(page.getByText('光学实验室').first()).toBeVisible()

    await page.getByText('光学实验室').first().click()

    await expect(page).toHaveURL(/\/labs\/\d+$/)
    await expect(page.getByText('实验室设备')).toBeVisible()
    await expect(page.getByText('可用设备')).toBeVisible()
  })
})
