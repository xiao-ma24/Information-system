import { expect, test } from './fixtures/e2e.fixture'
import { mockAdminHoverJitterApis } from './mock-api'

type HoverRegressionCase = {
  pageName: string
  path: string
  heading: string
  cardMarker: string
}

const hoverRegressionCases: HoverRegressionCase[] = [
  {
    pageName: '实验室管理',
    path: '/admin/labs',
    heading: '实验室管理',
    cardMarker: '回归实验室A',
  },
  {
    pageName: '设备管理',
    path: '/admin/equipment',
    heading: '实验设备',
    cardMarker: '回归设备A',
  },
  {
    pageName: '预约规则',
    path: '/admin/rules',
    heading: '预约规则管理',
    cardMarker: '通用预约规则',
  },
  {
    pageName: '设备状态',
    path: '/admin/usage',
    heading: '设备实时状态',
    cardMarker: '回归状态设备A',
  },
  {
    pageName: '用户管理',
    path: '/admin/users',
    heading: '用户管理',
    cardMarker: '回归用户A',
  },
]

test('R10 regression: 后台卡片 hover 不应触发布局横向抖动', async ({ page, api }) => {
  await api.setupAuthenticatedSession({ role: 'admin' })
  await mockAdminHoverJitterApis(page)

  for (const item of hoverRegressionCases) {
    await test.step(`${item.pageName} 页面 hover 不应导致布局容器抖动或横向滚动`, async () => {
      await page.goto(item.path)
      await expect(page.locator('h1', { hasText: item.heading }).first()).toBeVisible()

      const layoutScrollContainer = page.locator('.n-layout-scroll-container').first()
      await expect(layoutScrollContainer).toBeVisible()

      const hoverCard = page.locator('[data-e2e="hover-card"]', { hasText: item.cardMarker }).first()
      await expect(hoverCard).toBeVisible()

      const metricsBeforeHover = await layoutScrollContainer.evaluate((node) => {
        const container = node as HTMLElement
        return {
          clientWidth: container.clientWidth,
        }
      })

      await hoverCard.hover()
      await page.waitForTimeout(400)

      const metricsAfterHover = await layoutScrollContainer.evaluate((node) => {
        const container = node as HTMLElement
        return {
          clientWidth: container.clientWidth,
          scrollWidth: container.scrollWidth,
        }
      })

      expect(Math.abs(metricsAfterHover.clientWidth - metricsBeforeHover.clientWidth)).toBeLessThanOrEqual(1)
      expect(metricsAfterHover.scrollWidth).toBeLessThanOrEqual(metricsAfterHover.clientWidth)
    })
  }
})
