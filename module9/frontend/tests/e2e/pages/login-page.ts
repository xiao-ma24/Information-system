import { expect, type Locator, type Page } from '@playwright/test'

export class LoginPage {
  constructor(private readonly page: Page) {}

  usernameInput(): Locator {
    return this.page.getByPlaceholder('请输入用户名')
  }

  passwordInput(): Locator {
    return this.page.getByPlaceholder('请输入密码')
  }

  heading(): Locator {
    return this.page.getByRole('heading', { name: 'Login' })
  }

  loginButton(): Locator {
    return this.page.getByRole('button', { name: '登录' })
  }

  async goto() {
    await this.page.goto('/login')
  }

  async expectLoaded() {
    await expect(this.page).toHaveTitle(/校园实验室设备预约系统/)
    await expect(this.heading()).toBeVisible()
    await expect(this.loginButton()).toBeVisible()
  }

  async fillCredentials(username: string, password: string) {
    await this.usernameInput().fill(username)
    await this.passwordInput().fill(password)
  }

  async submit() {
    await this.loginButton().click()
  }

  async loginAs(username: string, password: string) {
    await this.expectLoaded()
    await this.fillCredentials(username, password)
    await this.submit()
  }
}
