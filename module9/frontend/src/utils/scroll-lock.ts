const activeSources = new Set<unknown>()

let savedBodyOverflow = ''
let hasSavedBodyOverflow = false

function canUseDOM(): boolean {
  return typeof window !== 'undefined' && typeof document !== 'undefined' && document.body !== null
}

function clearState(): void {
  activeSources.clear()
  savedBodyOverflow = ''
  hasSavedBodyOverflow = false
}

function restoreOverflowSafely(): void {
  if (!canUseDOM() || !hasSavedBodyOverflow) {
    return
  }

  document.body.style.overflow = savedBodyOverflow
  savedBodyOverflow = ''
  hasSavedBodyOverflow = false
}

function recoverFromDomError(): void {
  try {
    restoreOverflowSafely()
  } catch {
    // no-op: best-effort recovery
  } finally {
    clearState()
  }
}

export function lockScroll(source: unknown): void {
  if (!canUseDOM()) {
    return
  }

  if (activeSources.has(source)) {
    return
  }

  activeSources.add(source)

  if (activeSources.size > 1) {
    return
  }

  try {
    if (!hasSavedBodyOverflow) {
      savedBodyOverflow = document.body.style.overflow
      hasSavedBodyOverflow = true
    }

    document.body.style.overflow = 'hidden'
  } catch {
    recoverFromDomError()
  }
}

export function unlockScroll(source: unknown): void {
  if (!canUseDOM()) {
    return
  }

  if (!activeSources.has(source)) {
    return
  }

  activeSources.delete(source)

  if (activeSources.size > 0) {
    return
  }

  try {
    restoreOverflowSafely()
  } catch {
    recoverFromDomError()
  }
}

export function forceResetScrollLocks(): void {
  if (!canUseDOM()) {
    clearState()
    return
  }

  try {
    restoreOverflowSafely()
  } catch {
    recoverFromDomError()
    return
  }

  clearState()
}
