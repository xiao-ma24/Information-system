import { expect, test } from '@playwright/test'
import {
  REAL_BACKEND_ENABLED,
  REAL_BACKEND_SKIP_MESSAGE,
  expectProtectedRouteRedirect,
  loginThroughUi,
} from './real-backend'

test('RB1 route guard redirects guests to login and preserves redirect query', async ({ page }) => {
  await expectProtectedRouteRedirect(page, '/my-reservations')
})

test.describe('RB1 real backend auth', () => {
  test.skip(!REAL_BACKEND_ENABLED, REAL_BACKEND_SKIP_MESSAGE)

  test('student login honors protected-route redirect and lands on my reservations', async ({ page }) => {
    await loginThroughUi(page, 'student', {
      startPath: '/my-reservations',
      expectedPath: /\/my-reservations$/,
    })

    await expect(page.getByRole('heading', { name: '我的预约' })).toBeVisible()
    await expect(page.getByText(/共\s+\d+\s+条记录/)).toBeVisible()
  })

  test('admin login lands on admin dashboard', async ({ page }) => {
    await loginThroughUi(page, 'admin')

    await expect(page.getByText('欢迎回到管理控制台，以下是今日概览')).toBeVisible()
    await expect(page.getByText('预约审核')).toBeVisible()
  })
})
