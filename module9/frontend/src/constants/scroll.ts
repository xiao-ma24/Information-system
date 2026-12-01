export const SCROLL_MODE = {
  ADMIN_CONTAINER_SCROLL: 'admin-container-scroll',
  WINDOW_SCROLL: 'window-scroll',
} as const

export type ScrollMode = (typeof SCROLL_MODE)[keyof typeof SCROLL_MODE]

export const DEFAULT_SCROLL_MODE: ScrollMode = SCROLL_MODE.WINDOW_SCROLL

export const SCROLL_MODE_DATASET_KEY = 'scrollMode'

export const SCROLL_MODE_CLASS_BY_VALUE: Readonly<Record<ScrollMode, string>> = {
  [SCROLL_MODE.ADMIN_CONTAINER_SCROLL]: 'scroll-mode-admin-container-scroll',
  [SCROLL_MODE.WINDOW_SCROLL]: 'scroll-mode-window-scroll',
}

export const ALL_SCROLL_MODE_CLASSES: readonly string[] = [
  SCROLL_MODE_CLASS_BY_VALUE[SCROLL_MODE.ADMIN_CONTAINER_SCROLL],
  SCROLL_MODE_CLASS_BY_VALUE[SCROLL_MODE.WINDOW_SCROLL],
]
