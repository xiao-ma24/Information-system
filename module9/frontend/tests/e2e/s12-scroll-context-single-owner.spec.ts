import type { Page } from '@playwright/test'
import { expect, test } from './fixtures/e2e.fixture'
import { mockAdminHoverJitterApis, mockStudentEquipmentApis } from './mock-api'

function success<T>(data: T) {
  return { code: 200, message: 'ok', data }
}

async function mockAdminDashboardApis(page: Page) {
  await page.route(/\/api\/dashboard\/statistics(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }

    return route.fulfill({
      status: 200,
      contentType: 'application/json; charset=utf-8',
      body: JSON.stringify(
        success({
          pendingReviews: 1,
          totalEquipment: 12,
          todayReservations: 2,
          totalUsers: 18,
          equipmentByStatus: {
            available: 7,
            'in-use': 2,
            maintenance: 2,
            scrapped: 1,
          },
        }),
      ),
    })
  })

  await page.route(/\/api\/reservations(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }

    return route.fulfill({
      status: 200,
      contentType: 'application/json; charset=utf-8',
      body: JSON.stringify(
        success({
          records: [],
          total: 0,
          page: 1,
          size: 20,
          pages: 0,
        }),
      ),
    })
  })
}

async function ensureAdminSingleOwnerScroll(page: Page) {
  const metrics = await page.evaluate(() => {
    const containers = Array.from(document.querySelectorAll('.n-layout-scroll-container')) as HTMLElement[]
    let target: HTMLElement | null = null
    let maxScrollable = Number.NEGATIVE_INFINITY

    for (const item of containers) {
      const currentScrollable = item.scrollHeight - item.clientHeight
      if (currentScrollable > maxScrollable) {
        target = item
        maxScrollable = currentScrollable
      }
    }

    if (target && target.scrollHeight <= target.clientHeight + 20) {
      const spacer = document.createElement('div')
      spacer.setAttribute('data-e2e-layout-spacer', 'true')
      spacer.style.height = '1600px'
      spacer.style.width = '1px'
      target.appendChild(spacer)
    }

    const containerBefore = target?.scrollTop ?? 0
    if (target) {
      target.scrollTop = containerBefore + 500
    }
    const containerAfter = target?.scrollTop ?? 0

    const windowBefore = window.scrollY
    window.scrollTo(0, windowBefore + 500)
    const windowAfter = window.scrollY
    window.scrollTo(0, windowBefore)

    const bodyOverflowY = getComputedStyle(document.body).overflowY
    const htmlOverflowY = getComputedStyle(document.documentElement).overflowY
    const bodyScrollable = document.body.scrollHeight > document.body.clientHeight + 2
    const htmlScrollable = document.documentElement.scrollHeight > document.documentElement.clientHeight + 2
    const bodyActsAsHost = bodyScrollable && bodyOverflowY !== 'hidden' && bodyOverflowY !== 'clip'
    const htmlActsAsHost = htmlScrollable && htmlOverflowY !== 'hidden' && htmlOverflowY !== 'clip'

    return {
      hasLayoutContainer: Boolean(target),
      layoutScrollable: containerAfter > containerBefore,
      windowScrollDelta: windowAfter - windowBefore,
      bodyActsAsHost,
      htmlActsAsHost,
    }
  })

  expect(metrics.hasLayoutContainer).toBe(true)
  expect(metrics.layoutScrollable).toBe(true)
  expect(Math.abs(metrics.windowScrollDelta)).toBeLessThanOrEqual(1)
  expect(metrics.bodyActsAsHost).toBe(false)
  expect(metrics.htmlActsAsHost).toBe(false)
}

async function ensureWindowScroll(page: Page) {
  const canScrollWindow = await page.evaluate(() => {
    const existing = document.querySelector('[data-e2e-body-spacer="true"]')
    if (!existing) {
      const spacer = document.createElement('div')
      spacer.setAttribute('data-e2e-body-spacer', 'true')
      spacer.style.height = '1800px'
      spacer.style.width = '1px'
      document.body.appendChild(spacer)
    }

    const before = window.scrollY
    window.scrollTo(0, before + 500)
    const after = window.scrollY

    const bodyOverflow = getComputedStyle(document.body).overflowY
    return after > before && bodyOverflow !== 'hidden' && bodyOverflow !== 'clip'
  })

  expect(canScrollWindow).toBe(true)
}

test('S12 regression: admin 页面仅保留布局主滚动宿主', async ({ page, api }) => {
  await api.setupAuthenticatedSession({ role: 'admin' })
  await mockAdminHoverJitterApis(page)
  await api.mockAdminReviewList()
  await mockAdminDashboardApis(page)

  await page.goto('/admin/dashboard')
  await expect(page.getByText('欢迎回到管理控制台，以下是今日概览')).toBeVisible()

  await ensureAdminSingleOwnerScroll(page)
})

test('S12 regression: student 页面保持 window 滚动语义', async ({ page, api }) => {
  await api.setupAuthenticatedSession({ role: 'student' })
  await mockStudentEquipmentApis(page)

  await page.goto('/equipment/1')
  await expect(page.getByRole('heading', { name: '示波器' })).toBeVisible()

  await ensureWindowScroll(page)
})
