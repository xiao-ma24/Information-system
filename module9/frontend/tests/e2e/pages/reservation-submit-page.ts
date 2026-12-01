import { expect, type Locator, type Page } from '@playwright/test'

interface ReservationSubmitQuery {
  equipmentId?: number
  date?: string
  startTime?: string
  endTime?: string
}

export class ReservationSubmitPage {
  constructor(private readonly page: Page) {}

  async goto(query: ReservationSubmitQuery) {
    const searchParams = new URLSearchParams()

    if (query.equipmentId !== undefined) {
      searchParams.set('equipmentId', String(query.equipmentId))
    }
    if (query.date) {
      searchParams.set('date', query.date)
    }
    if (query.startTime) {
      searchParams.set('startTime', query.startTime)
    }
    if (query.endTime) {
      searchParams.set('endTime', query.endTime)
    }

    await this.page.goto(`/reservation/submit?${searchParams.toString()}`)
  }

  header(): Locator {
    return this.page.getByRole('heading', { name: '提交预约' })
  }

  summary(range: string | RegExp): Locator {
    return this.page.getByText(range)
  }

  submitButton(): Locator {
    return this.page.locator('button:visible', { hasText: '提交预约' })
  }

  purposeInput(): Locator {
    return this.page.getByPlaceholder('请描述预约用途')
  }

  participantsItem(): Locator {
    return this.page.locator('.n-form-item', { hasText: '参与人数' })
  }

  participantsInput(): Locator {
    return this.participantsItem().getByRole('textbox')
  }

  participantsMinusButton(): Locator {
    return this.participantsItem().locator('button').first()
  }

  cancelButton(): Locator {
    return this.page.getByRole('button', { name: '取消' })
  }

  backButton(): Locator {
    return this.page.getByRole('button', { name: '返回' }).first()
  }

  async expectLoaded() {
    await expect(this.header()).toBeVisible()
  }

  async fillPurpose(value: string) {
    await this.purposeInput().fill(value)
  }

  async submit() {
    await this.submitButton().click()
  }

  async doubleSubmit() {
    await this.submitButton().dblclick()
  }
}
