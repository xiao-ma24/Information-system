import { generateIdempotencyKey } from '../request'

describe('generateIdempotencyKey', () => {
  it('returns a string', () => {
    const key = generateIdempotencyKey()
    expect(typeof key).toBe('string')
  })

  it('contains timestamp, counter, and random parts separated by hyphens', () => {
    const key = generateIdempotencyKey()
    const parts = key.split('-')
    // Format: timestamp-counter-random
    expect(parts.length).toBe(3)
    // First part should be a numeric timestamp
    expect(Number(parts[0])).toBeGreaterThan(0)
    // Second part should be a numeric counter
    expect(Number(parts[1])).toBeGreaterThan(0)
    // Third part should be a non-empty alphanumeric string
    expect(parts[2].length).toBeGreaterThan(0)
  })

  it('generates unique keys on consecutive calls', () => {
    const key1 = generateIdempotencyKey()
    const key2 = generateIdempotencyKey()
    expect(key1).not.toBe(key2)
  })

  it('increments counter across calls', () => {
    const key1 = generateIdempotencyKey()
    const key2 = generateIdempotencyKey()
    const counter1 = Number(key1.split('-')[1])
    const counter2 = Number(key2.split('-')[1])
    expect(counter2).toBe(counter1 + 1)
  })
})
