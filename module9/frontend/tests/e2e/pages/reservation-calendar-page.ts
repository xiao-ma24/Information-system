import { expect, type Locator, type Page } from '@playwright/test'

const PAGE_TITLE_TEXT = '选择预约日期与时段'
const GAP_HINT_TEXT = '请仅选择连续时段，避免跨空档提交。'
const NEXT_STEP_TEXT = '下一步：填写用途'

export class ReservationCalendarPage {
  constructor(private readonly page: Page) {}

  async goto(equipmentId = 1) {
    await this.page.goto(`/reservation/${equipmentId}`)
  }

  async expectLoaded() {
    await expect(this.page.getByText(PAGE_TITLE_TEXT)).toBeVisible()
  }

  slot(range: string): Locator {
    return this.page.getByTestId(`slot-${range}`)
  }

  availableSlots(): Locator {
    return this.page.locator('[data-testid^="slot-"]:not([disabled])')
  }

  gapHint(): Locator {
    return this.page.getByText(GAP_HINT_TEXT)
  }

  selectedRange(range: string | RegExp): Locator {
    return this.page.getByText(range)
  }

  nextStepButtons(): Locator {
    return this.page.locator('button:visible', { hasText: NEXT_STEP_TEXT })
  }

  datePickerTrigger(): Locator {
    return this.page.locator('.n-date-picker .n-input').first()
  }

  dateInput(): Locator {
    return this.page.getByRole('textbox', { name: 'Select Date' })
  }

  nextAvailableDate(): Locator {
    return this.page
      .locator('.n-date-panel-date:not(.n-date-panel-date--selected):not(.n-date-panel-date--disabled)')
      .first()
  }

  disabledDate(): Locator {
    return this.page
      .locator('.n-date-panel-date.n-date-panel-date--disabled:not(.n-date-panel-date--other-month)')
      .first()
  }

  async selectSlot(range: string) {
    await this.slot(range).click()
  }

  async selectFirstAvailableSlot() {
    await expect(this.availableSlots().first()).toBeVisible()
    await this.availableSlots().first().click()
  }

  async clickNextStep(position: 'first' | 'last' = 'first') {
    const nextStepButton = position === 'last' ? this.nextStepButtons().last() : this.nextStepButtons().first()
    await nextStepButton.click()
  }

  async openDatePicker() {
    await this.datePickerTrigger().click()
  }

  async switchToAnotherDate() {
    await this.openDatePicker()
    await expect(this.nextAvailableDate()).toBeVisible()
    await this.nextAvailableDate().click()
  }
}
