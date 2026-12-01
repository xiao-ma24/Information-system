import { formatDate, formatDateTime, isToday, getRelativeTime } from '../date'

describe('formatDate', () => {
  it('formats Date object with default YYYY-MM-DD format', () => {
    const date = new Date(2026, 0, 15) // Jan 15, 2026
    expect(formatDate(date)).toBe('2026-01-15')
  })

  it('formats date string with default format', () => {
    expect(formatDate('2026-03-05T10:30:00')).toBe('2026-03-05')
  })

  it('formats with custom YYYY-MM-DD HH:mm:ss format', () => {
    const date = new Date(2026, 5, 10, 14, 30, 45) // Jun 10, 2026 14:30:45
    expect(formatDate(date, 'YYYY-MM-DD HH:mm:ss')).toBe('2026-06-10 14:30:45')
  })

  it('pads single-digit month and day with zeros', () => {
    const date = new Date(2026, 0, 5) // Jan 5, 2026
    expect(formatDate(date)).toBe('2026-01-05')
  })

  it('formats with HH:mm format', () => {
    const date = new Date(2026, 0, 1, 9, 5, 0)
    expect(formatDate(date, 'HH:mm')).toBe('09:05')
  })

  it('formats leap day and midnight boundary correctly', () => {
    const date = new Date(2024, 1, 29, 0, 0, 0) // Feb 29, 2024 00:00:00
    expect(formatDate(date, 'YYYY-MM-DD HH:mm:ss')).toBe('2024-02-29 00:00:00')
  })

  it('formats end-of-day boundary correctly', () => {
    const date = new Date(2026, 11, 31, 23, 59, 59) // Dec 31, 2026 23:59:59
    expect(formatDate(date, 'YYYY-MM-DD HH:mm:ss')).toBe('2026-12-31 23:59:59')
  })

  it('formats date-picker timestamp to local YYYY-MM-DD', () => {
    const pickerTimestamp = new Date(2026, 2, 1, 0, 0, 0).getTime()
    expect(formatDate(new Date(pickerTimestamp))).toBe('2026-03-01')
  })
})

describe('formatDateTime', () => {
  it('formats with YYYY-MM-DD HH:mm', () => {
    const date = new Date(2026, 11, 25, 8, 30, 0) // Dec 25, 2026 08:30
    expect(formatDateTime(date)).toBe('2026-12-25 08:30')
  })

  it('accepts string input', () => {
    expect(formatDateTime('2026-06-01T15:45:00')).toBe('2026-06-01 15:45')
  })

  it('truncates seconds on minute boundary', () => {
    const date = new Date(2026, 0, 1, 23, 59, 59)
    expect(formatDateTime(date)).toBe('2026-01-01 23:59')
  })
})

describe('isToday', () => {
  it('returns true for today', () => {
    expect(isToday(new Date())).toBe(true)
  })

  it('returns false for yesterday', () => {
    const yesterday = new Date()
    yesterday.setDate(yesterday.getDate() - 1)
    expect(isToday(yesterday)).toBe(false)
  })

  it('returns false for a past date', () => {
    expect(isToday('2020-01-01')).toBe(false)
  })

  it('accepts string input for today', () => {
    const todayStr = new Date().toISOString()
    expect(isToday(todayStr)).toBe(true)
  })
})

describe('getRelativeTime', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date(2026, 0, 15, 12, 0, 0))
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('returns "just now" for less than 1 minute ago', () => {
    const now = new Date(2026, 0, 15, 12, 0, 0)
    expect(getRelativeTime(now)).toBe('\u521a\u521a')
  })

  it('returns minutes ago for less than 60 minutes', () => {
    const date = new Date(2026, 0, 15, 11, 55, 0)
    expect(getRelativeTime(date)).toBe('5\u5206\u949f\u524d')
  })

  it('returns 1 minute ago at exactly 1 minute boundary', () => {
    const date = new Date(2026, 0, 15, 11, 59, 0)
    expect(getRelativeTime(date)).toBe('1\u5206\u949f\u524d')
  })

  it('returns hours ago for less than 24 hours', () => {
    const date = new Date(2026, 0, 15, 9, 0, 0)
    expect(getRelativeTime(date)).toBe('3\u5c0f\u65f6\u524d')
  })

  it('returns 1 hour ago at exactly 60 minutes boundary', () => {
    const date = new Date(2026, 0, 15, 11, 0, 0)
    expect(getRelativeTime(date)).toBe('1\u5c0f\u65f6\u524d')
  })

  it('returns days ago for less than 30 days', () => {
    const date = new Date(2026, 0, 8, 12, 0, 0)
    expect(getRelativeTime(date)).toBe('7\u5929\u524d')
  })

  it('returns 1 day ago at exactly 24 hours boundary', () => {
    const date = new Date(2026, 0, 14, 12, 0, 0)
    expect(getRelativeTime(date)).toBe('1\u5929\u524d')
  })

  it('returns formatted date for 30+ days ago', () => {
    const date = new Date(2025, 10, 16, 12, 0, 0)
    const result = getRelativeTime(date)
    // Should be formatted as YYYY-MM-DD
    expect(result).toMatch(/^\d{4}-\d{2}-\d{2}$/)
  })

  it('returns formatted date at exactly 30 days boundary', () => {
    const date = new Date(2025, 11, 16, 12, 0, 0)
    expect(getRelativeTime(date)).toBe('2025-12-16')
  })
})
