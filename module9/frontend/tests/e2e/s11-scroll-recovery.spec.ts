import { expect, test } from './fixtures/e2e.fixture'
import { mockAdminHoverJitterApis, mockStudentEquipmentApis } from './mock-api'

async function ensureContainerCanScroll(page: Parameters<typeof test>[0]['page']) {
  const canScroll = await page.evaluate(() => {
    const containers = Array.from(document.querySelectorAll('.n-layout-scroll-container')) as HTMLElement[]
    if (containers.length === 0) {
      return false
    }

    let target = containers[0]
    let maxScrollable = target.scrollHeight - target.clientHeight

    for (const item of containers.slice(1)) {
      const currentScrollable = item.scrollHeight - item.clientHeight
      if (currentScrollable > maxScrollable) {
        target = item
        maxScrollable = currentScrollable
      }
    }

    if (target.scrollHeight <= target.clientHeight + 20) {
      const spacer = document.createElement('div')
      spacer.setAttribute('data-e2e-spacer', 'true')
      spacer.style.height = '1600px'
      spacer.style.width = '1px'
      target.appendChild(spacer)
    }

    const before = target.scrollTop
    target.scrollTop = before + 500
    const after = target.scrollTop
    return after > before
  })

  expect(canScroll).toBe(true)
}

async function ensureWindowCanScroll(page: Parameters<typeof test>[0]['page']) {
  const canScroll = await page.evaluate(() => {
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
    return after > before && bodyOverflow !== 'hidden'
  })

  expect(canScroll).toBe(true)
}

test('R11 regression: 后台弹层与路由切换后仍可滚动', async ({ page, api }) => {
  await api.setupAuthenticatedSession({ role: 'admin' })
  await mockAdminHoverJitterApis(page)
  await api.mockAdminReviewList()

  await page.goto('/admin/rules')
  await expect(page.getByRole('heading', { name: '预约规则管理' })).toBeVisible()
  await ensureContainerCanScroll(page)

  await page.getByRole('button', { name: '新增规则' }).click()
  await expect(page.getByRole('button', { name: '保存' })).toBeVisible()
  await page.getByRole('button', { name: '取消' }).click()
  await ensureContainerCanScroll(page)

  await page.goto('/admin/reviews')
  await expect(page.getByRole('heading', { name: '预约审核' })).toBeVisible()
  await page.getByRole('button', { name: '通过' }).first().click()
  await expect(page.getByRole('button', { name: '确认' })).toBeVisible()
  await page.getByRole('button', { name: '取消' }).click()
  await ensureContainerCanScroll(page)

  await page.goto('/admin/rules')
  await expect(page.getByRole('heading', { name: '预约规则管理' })).toBeVisible()
  await ensureContainerCanScroll(page)
})

test('R11 regression: 学生端搜索弹层关闭与路由切换后仍可滚动', async ({ page, api }) => {
  await api.setupAuthenticatedSession({ role: 'student' })
  await mockStudentEquipmentApis(page)

  await page.goto('/equipment')
  await expect(page.getByRole('heading', { name: '实验设备' })).toBeVisible()
  await ensureWindowCanScroll(page)

  await page.getByText('搜索设备 (Cmd+K)').click()
  await expect(page.getByPlaceholder('搜索设备或实验室...')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page.getByPlaceholder('搜索设备或实验室...')).toHaveCount(0)
  await ensureWindowCanScroll(page)

  await page.goto('/labs')
  await expect(page.getByRole('heading', { name: '实验室管理' })).toBeVisible()
  await ensureWindowCanScroll(page)
})

test('R11 regression: 后台移动端抽屉关闭后仍可滚动', async ({ page, api }) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await api.setupAuthenticatedSession({ role: 'admin' })
  await mockAdminHoverJitterApis(page)

  await page.goto('/admin/rules')
  await expect(page.getByRole('heading', { name: '预约规则管理' })).toBeVisible()
  await ensureContainerCanScroll(page)

  const drawerTrigger = page.locator('.n-layout-header button').first()
  await drawerTrigger.click()
  const drawer = page.locator('.n-drawer').first()
  await expect(drawer).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(drawer).toBeHidden()
  await ensureContainerCanScroll(page)
})
