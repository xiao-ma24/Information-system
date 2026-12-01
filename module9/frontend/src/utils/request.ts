let counter = 0

export function generateIdempotencyKey(): string {
  counter += 1
  return `${Date.now()}-${counter}-${Math.random().toString(36).substring(2, 8)}`
}
