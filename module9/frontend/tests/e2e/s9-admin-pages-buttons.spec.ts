import { expect, test } from './fixtures/e2e.fixture'

test('S9 smoke: 审核页面操作按钮可点击并触发审核提交', async ({ page, api }) => {
  let submitReviewCount = 0

  await api.setupAuthenticatedSession({ role: 'admin' })
  await api.mockAdminReviewList({
    onSubmitReview: () => {
      submitReviewCount += 1
    },
  })

  await page.goto('/admin/reviews')
  await expect(page.getByRole('heading', { name: '预约审核' })).toBeVisible()
  await expect(page.getByText('申请：电子实验室')).toBeVisible()

  const detailButton = page.getByRole('button', { name: '查看详情' }).first()
  await expect(detailButton).toBeVisible()
  await detailButton.click()

  await expect(page).toHaveURL(/\/admin\/reviews\/\d+$/)
  const confirmButton = page.getByRole('button', { name: '确认提交审核' })
  await expect(confirmButton).toBeVisible()
  await confirmButton.click()

  await expect.poll(() => submitReviewCount).toBe(1)
})

test('S9 smoke: 规则页面操作按钮可点击且可筛选禁用规则', async ({ page, api }) => {
  await api.setupAuthenticatedSession({ role: 'admin' })
  await api.mockAdminRulesList()

  await page.goto('/admin/rules')
  await expect(page.getByRole('heading', { name: '预约规则管理' })).toBeVisible()

  const createButton = page.getByRole('button', { name: '新增规则' })
  await expect(createButton).toBeVisible()
  await createButton.click()
  await expect(page.getByRole('button', { name: '保存' })).toBeVisible()
  await page.getByRole('button', { name: '取消' }).click()

  const firstRuleCard = page.locator('[data-e2e="hover-card"]').first()
  await firstRuleCard.getByRole('button', { name: '编辑' }).click()
  await expect(page.getByText('编辑规则')).toBeVisible()
  await page.getByRole('button', { name: '取消' }).click()

  await firstRuleCard.getByRole('button', { name: '删除' }).click()
  await expect(page.locator('.n-dialog__title', { hasText: '确认删除' })).toBeVisible()
  await page.getByRole('button', { name: '取消' }).click()

  await page.getByRole('button', { name: '已禁用' }).click()
  const disabledRuleCard = page.locator('[data-e2e="hover-card"]', { hasText: '学生晚间预约限制' })
  const enabledRuleCard = page.locator('[data-e2e="hover-card"]', { hasText: '通用预约规则' })

  await expect(disabledRuleCard).toHaveCount(1)
  await expect(disabledRuleCard.getByText('已禁用')).toBeVisible()
  await expect(enabledRuleCard).toHaveCount(0)
})
