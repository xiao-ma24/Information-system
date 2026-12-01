import { test } from './fixtures/e2e.fixture'

test('S1 smoke: 页面可打开', async ({ loginPage }) => {
  await loginPage.goto()
  await loginPage.expectLoaded()
})
