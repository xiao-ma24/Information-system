import { expect, type Page } from '@playwright/test'
import { LoginPage } from './pages/login-page'

export const REAL_BACKEND_ENABLED = process.env.E2E_REAL_BACKEND === 'true'
export const REAL_BACKEND_WRITE_ENABLED =
  REAL_BACKEND_ENABLED && process.env.E2E_REAL_BACKEND_WRITE === 'true'

export const REAL_BACKEND_SKIP_MESSAGE =
  'Requires externally started frontend/backend and E2E_REAL_BACKEND=true'

export const REAL_BACKEND_WRITE_SKIP_MESSAGE =
  'Requires a writable real backend and E2E_REAL_BACKEND_WRITE=true'

export const REAL_BACKEND_USERS = {
  admin: {
    username: 'admin',
    password: 'admin123',
    defaultPath: '/admin/dashboard',
  },
  teacher: {
    username: 'teacher1',
    password: 'admin123',
    defaultPath: '/dashboard',
  },
  student: {
    username: 'student1',
    password: 'admin123',
    defaultPath: '/dashboard',
  },
} as const

export type RealBackendUser = keyof typeof REAL_BACKEND_USERS

export async function loginThroughUi(
  page: Page,
  user: RealBackendUser,
  options: { startPath?: string; expectedPath?: RegExp } = {},
) {
  const credentials = REAL_BACKEND_USERS[user]
  const loginPage = new LoginPage(page)

  if (options.startPath) {
    await page.goto(options.startPath)
  } else {
    await loginPage.goto()
  }

  await loginPage.loginAs(credentials.username, credentials.password)
  await expect(page).toHaveURL(options.expectedPath ?? new RegExp(`${credentials.defaultPath}$`))
}

export async function expectProtectedRouteRedirect(page: Page, path: string) {
  const loginPage = new LoginPage(page)
  await page.goto(path)
  await expect(page).toHaveURL(new RegExp(`/login\\?redirect=${path.replace('/', '\\/')}`))
  await loginPage.expectLoaded()
}
