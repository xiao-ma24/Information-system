import { expect, test } from '@playwright/test'
import {
  REAL_BACKEND_ENABLED,
  REAL_BACKEND_SKIP_MESSAGE,
  loginThroughUi,
} from './real-backend'

test.describe('RB3 real backend admin flows', () => {
  test.skip(!REAL_BACKEND_ENABLED, REAL_BACKEND_SKIP_MESSAGE)

  test('admin can browse labs, equipment, and rules with seeded data', async ({ page }) => {
    await loginThroughUi(page, 'admin')

    await page.goto('/admin/labs')
    await expect(page.getByRole('heading', { name: '实验室管理' })).toBeVisible()
    await expect(page.getByText('光学实验室').first()).toBeVisible()

    await page.goto('/admin/equipment')
    await expect(page.getByRole('heading', { name: '实验设备' })).toBeVisible()
    await expect(page.getByText('激光干涉仪').first()).toBeVisible()

    await page.goto('/admin/rules')
    await expect(page.getByRole('heading', { name: '预约规则管理' })).toBeVisible()
    await expect(page.getByText('通用预约规则')).toBeVisible()
  })

  test('admin can inspect reviewed reservations, pending-user empty state, and notifications', async ({ page }) => {
    await loginThroughUi(page, 'admin')

    await page.goto('/admin/reviews')
    await expect(page.getByRole('heading', { name: '预约审核' })).toBeVisible()

    await page.getByRole('tab', { name: /已审核/ }).click()
    await expect(page.getByRole('button', { name: '查看' }).first()).toBeVisible()
    await page.getByRole('button', { name: '查看' }).first().click()

    await expect(page).toHaveURL(/\/admin\/reviews\/\d+$/)
    await expect(page.getByText('申请人')).toBeVisible()

    await page.goto('/admin/user-reviews')
    await expect(page.getByRole('heading', { name: '用户审核' })).toBeVisible()
    await expect(page.getByText('暂无待审核用户')).toBeVisible()

    await page.goto('/admin/notifications')
    await expect(page.getByRole('heading', { name: '消息通知' })).toBeVisible()
    await expect(page.getByText('系统管理员 通过了预约').first()).toBeVisible()
  })
})
