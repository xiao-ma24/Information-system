import type { Page, Route } from '@playwright/test'
import { expect, test } from './fixtures/e2e.fixture'
import { setupAuthenticatedSession } from './mock-api'

type SessionRole = 'student' | 'admin'

type SessionUser = {
  id: number
  username: string
  realName: string
  role: SessionRole
}

type ReviewAction = 'approve' | 'reject' | 'modify'

type MockNotification = {
  id: number
  title: string
  content: string
  type: 'reservation' | 'review' | 'system' | 'usage'
  read: boolean
  reservationId: number | null
  createdAt: string
}

type MockReviewRecord = {
  id: number
  userId: number
  userName: string
  equipmentId: number
  equipmentName: string
  labName: string
  date: string
  startTime: string
  endTime: string
  purpose: string
  participants: number
  status: 'pending' | 'approved' | 'rejected' | 'cancelled' | 'completed' | 'in-use'
  reviewerId?: number
  reviewerName?: string
  reviewComment?: string
  createdAt: string
  updatedAt: string
}

type NotificationState = {
  pendingReviews: MockReviewRecord[]
  reviewedReviews: MockReviewRecord[]
  notificationsByUser: Map<number, MockNotification[]>
  nextNotificationId: number
}

const E2E_BASE_URL = process.env.E2E_BASE_URL ?? 'http://127.0.0.1:4173'

const ADMIN_USER: SessionUser = {
  id: 9001,
  username: 'admin-isolation',
  realName: '管理员隔离',
  role: 'admin',
}

const STUDENT_A_USER: SessionUser = {
  id: 3001,
  username: 'student-a',
  realName: '学生甲',
  role: 'student',
}

const STUDENT_B_USER: SessionUser = {
  id: 3002,
  username: 'student-b',
  realName: '学生乙',
  role: 'student',
}

function success<T>(data: T) {
  return { code: 200, message: 'ok', data }
}

function fulfillJson(route: Route, body: unknown) {
  return route.fulfill({
    status: 200,
    contentType: 'application/json; charset=utf-8',
    body: JSON.stringify(body),
  })
}

function parsePositiveInteger(value: string | null, fallback: number) {
  const parsed = Number(value)
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback
}

function buildPagedData<T>(records: T[], requestUrl: string) {
  const url = new URL(requestUrl)
  const page = parsePositiveInteger(url.searchParams.get('page'), 1)
  const size = parsePositiveInteger(url.searchParams.get('size'), 10)
  const startIndex = (page - 1) * size

  return {
    records: records.slice(startIndex, startIndex + size),
    total: records.length,
    page,
    size,
    pages: Math.ceil(records.length / size),
  }
}

function rolePermissions(role: SessionRole) {
  return role === 'admin' ? ['*'] : ['reservation:create']
}

function cloneNotification(notification: MockNotification): MockNotification {
  return { ...notification }
}

function createNotificationState(options: {
  pendingReviews?: MockReviewRecord[]
  reviewedReviews?: MockReviewRecord[]
  initialNotifications?: Array<{ userId: number; notifications: MockNotification[] }>
} = {}): NotificationState {
  const notificationsByUser = new Map<number, MockNotification[]>()
  let maxNotificationId = 0

  for (const entry of options.initialNotifications ?? []) {
    const cloned = entry.notifications.map(cloneNotification)
    notificationsByUser.set(entry.userId, cloned)
    for (const item of cloned) {
      maxNotificationId = Math.max(maxNotificationId, item.id)
    }
  }

  return {
    pendingReviews: (options.pendingReviews ?? []).map((item) => ({ ...item })),
    reviewedReviews: (options.reviewedReviews ?? []).map((item) => ({ ...item })),
    notificationsByUser,
    nextNotificationId: maxNotificationId + 1,
  }
}

function getNotificationsForUser(state: NotificationState, userId: number) {
  const current = state.notificationsByUser.get(userId)
  if (current) {
    return current
  }
  const created: MockNotification[] = []
  state.notificationsByUser.set(userId, created)
  return created
}

function unreadCountForUser(state: NotificationState, userId: number) {
  return getNotificationsForUser(state, userId).filter((item) => !item.read).length
}

function appendNotificationForUser(
  state: NotificationState,
  userId: number,
  payload: Omit<MockNotification, 'id'>,
) {
  const notifications = getNotificationsForUser(state, userId)
  notifications.unshift({
    ...payload,
    id: state.nextNotificationId,
  })
  state.nextNotificationId += 1
}

async function overrideAuthMe(page: Page, user: SessionUser) {
  await page.route('**/api/auth/me', (route) =>
    fulfillJson(
      route,
      success({
        id: user.id,
        username: user.username,
        realName: user.realName,
        email: `${user.username}@example.com`,
        phone: '13800000000',
        role: user.role,
        department: 'Computer Science',
        creditScore: 100,
        status: 'active',
        permissions: rolePermissions(user.role),
        createdAt: '2026-01-01T00:00:00.000Z',
      }),
    ),
  )
}

function applyNotificationFilters(notifications: MockNotification[], requestUrl: string) {
  const request = new URL(requestUrl)
  const type = request.searchParams.get('type')
  const read = request.searchParams.get('read')

  let filtered = [...notifications].sort(
    (a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt),
  )
  if (type) {
    filtered = filtered.filter((item) => item.type === type)
  }
  if (read === 'true' || read === 'false') {
    const readStatus = read === 'true'
    filtered = filtered.filter((item) => item.read === readStatus)
  }

  return filtered
}

function parseReviewPayload(route: Route): {
  reservationId?: number
  action?: ReviewAction
  comment?: string
} | null {
  try {
    return route.request().postDataJSON() as {
      reservationId?: number
      action?: ReviewAction
      comment?: string
    }
  } catch {
    return null
  }
}

function pageResult<T>(records: T[], page = 1, size = 50) {
  const total = records.length
  const pages = total === 0 ? 0 : Math.ceil(total / Math.max(size, 1))
  return { records, total, page, size, pages }
}

async function bindIsolationMockApis(page: Page, state: NotificationState, sessionUser: SessionUser) {
  await setupAuthenticatedSession(page, { role: sessionUser.role })
  await overrideAuthMe(page, sessionUser)

  await page.route(/\/api\/reviews\/pending(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    return fulfillJson(route, success(pageResult(state.pendingReviews, 1, 50)))
  })

  await page.route(/\/api\/reviews\/completed(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    return fulfillJson(route, success(pageResult(state.reviewedReviews, 1, 50)))
  })

  await page.route('**/api/reviews', (route) => {
    if (route.request().method() !== 'POST') {
      return route.continue()
    }

    const payload = parseReviewPayload(route)
    const reservationId = payload?.reservationId
    const action = payload?.action
    if (typeof reservationId !== 'number' || !action) {
      return fulfillJson(route, success(null))
    }

    const recordIndex = state.pendingReviews.findIndex((item) => item.id === reservationId)
    if (recordIndex >= 0) {
      const record = state.pendingReviews[recordIndex]
      state.pendingReviews.splice(recordIndex, 1)

      const nextStatus =
        action === 'approve' ? 'approved' : action === 'reject' ? 'rejected' : record.status
      const now = new Date().toISOString()
      state.reviewedReviews.unshift({
        ...record,
        status: nextStatus,
        reviewerId: sessionUser.id,
        reviewerName: sessionUser.realName,
        reviewComment: payload?.comment,
        updatedAt: now,
      })

      if (action === 'reject') {
        const rejectReason = payload?.comment ? `原因：${payload.comment}` : '请联系管理员查看详情'
        appendNotificationForUser(state, record.userId, {
          title: '预约审核未通过',
          content: `${record.equipmentName} 预约已被拒绝，${rejectReason}`,
          type: 'review',
          read: false,
          reservationId: record.id,
          createdAt: now,
        })
      }
    }

    return fulfillJson(route, success(null))
  })

  await page.route(/\/api\/notifications\/unread-count(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    return fulfillJson(route, success(unreadCountForUser(state, sessionUser.id)))
  })

  await page.route(/\/api\/notifications\/read-all(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'PUT') {
      return route.continue()
    }
    const notifications = getNotificationsForUser(state, sessionUser.id)
    notifications.forEach((item) => {
      item.read = true
    })
    return fulfillJson(route, success(null))
  })

  await page.route(/\/api\/notifications\/\d+\/read(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'PUT') {
      return route.continue()
    }
    const matched = route.request().url().match(/\/api\/notifications\/(\d+)\/read(?:\?.*)?$/)
    const notificationId = matched ? Number(matched[1]) : NaN
    if (Number.isFinite(notificationId)) {
      const notifications = getNotificationsForUser(state, sessionUser.id)
      notifications.forEach((item) => {
        if (item.id === notificationId) {
          item.read = true
        }
      })
    }
    return fulfillJson(route, success(null))
  })

  await page.route(/\/api\/notifications(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    const notifications = getNotificationsForUser(state, sessionUser.id)
    const filtered = applyNotificationFilters(notifications, route.request().url())
    return fulfillJson(route, success(buildPagedData(filtered, route.request().url())))
  })
}

test('S13 regression: 管理员拒绝学生预约后，学生可见对应通知', async ({ page, browser }) => {
  const state = createNotificationState({
    pendingReviews: [
      {
        id: 2201,
        userId: STUDENT_A_USER.id,
        userName: STUDENT_A_USER.realName,
        equipmentId: 1,
        equipmentName: '示波器',
        labName: '电子实验室',
        date: '2026-03-03',
        startTime: '09:00',
        endTime: '10:00',
        purpose: '课程实验',
        participants: 2,
        status: 'pending',
        createdAt: '2026-02-25T08:00:00.000Z',
        updatedAt: '2026-02-25T08:00:00.000Z',
      },
    ],
  })

  await bindIsolationMockApis(page, state, ADMIN_USER)
  await page.goto('/admin/reviews')
  await expect(page.getByRole('heading', { name: '预约审核' })).toBeVisible()
  await expect(page.getByText(STUDENT_A_USER.realName)).toBeVisible()

  await page.getByRole('button', { name: '拒绝' }).first().click()
  await page.getByPlaceholder('审核备注（可选）').fill('时段冲突')
  await page.getByRole('button', { name: '确认' }).click()

  await expect.poll(() => unreadCountForUser(state, STUDENT_A_USER.id)).toBe(1)

  const studentContext = await browser.newContext({ baseURL: E2E_BASE_URL })
  try {
    const studentPage = await studentContext.newPage()
    await bindIsolationMockApis(studentPage, state, STUDENT_A_USER)

    await studentPage.goto('/notifications')
    await expect(studentPage.getByRole('heading', { name: '消息通知' })).toBeVisible()
    await expect(studentPage.getByText('预约审核未通过')).toBeVisible()
    await expect(studentPage.getByText('时段冲突')).toBeVisible()
    await expect(studentPage.getByText('1 条未读')).toBeVisible()
  } finally {
    await studentContext.close()
  }
})

test('S13 regression: 管理员执行“全部已读”后，学生未读不被清空', async ({ page, browser }) => {
  const state = createNotificationState({
    initialNotifications: [
      {
        userId: ADMIN_USER.id,
        notifications: [
          {
            id: 7001,
            title: '管理员待处理通知 A',
            content: '管理员通知 A',
            type: 'system',
            read: false,
            reservationId: null,
            createdAt: '2026-02-25T09:00:00.000Z',
          },
          {
            id: 7002,
            title: '管理员待处理通知 B',
            content: '管理员通知 B',
            type: 'system',
            read: false,
            reservationId: null,
            createdAt: '2026-02-25T09:05:00.000Z',
          },
        ],
      },
      {
        userId: STUDENT_A_USER.id,
        notifications: [
          {
            id: 7101,
            title: '学生专属未读通知',
            content: '仅学生会话可见',
            type: 'review',
            read: false,
            reservationId: 3301,
            createdAt: '2026-02-25T09:10:00.000Z',
          },
        ],
      },
    ],
  })

  await bindIsolationMockApis(page, state, ADMIN_USER)
  await page.goto('/admin/notifications')
  await expect(page.getByRole('heading', { name: '消息通知' })).toBeVisible()
  await expect(page.getByText('2 条未读')).toBeVisible()

  await page.getByRole('button', { name: '全部已读' }).first().click()
  await expect.poll(() => unreadCountForUser(state, ADMIN_USER.id)).toBe(0)
  await expect.poll(() => unreadCountForUser(state, STUDENT_A_USER.id)).toBe(1)

  const studentContext = await browser.newContext({ baseURL: E2E_BASE_URL })
  try {
    const studentPage = await studentContext.newPage()
    await bindIsolationMockApis(studentPage, state, STUDENT_A_USER)

    await studentPage.goto('/notifications')
    await expect(studentPage.getByRole('heading', { name: '消息通知' })).toBeVisible()
    await expect(studentPage.getByText('学生专属未读通知')).toBeVisible()
    await expect(studentPage.getByText('1 条未读')).toBeVisible()
  } finally {
    await studentContext.close()
  }
})

test('S13 regression: 不同用户会话通知内容不同', async ({ page, browser }) => {
  const state = createNotificationState({
    initialNotifications: [
      {
        userId: STUDENT_A_USER.id,
        notifications: [
          {
            id: 8001,
            title: '学生甲通知',
            content: '仅学生甲会话可见',
            type: 'system',
            read: false,
            reservationId: null,
            createdAt: '2026-02-25T10:00:00.000Z',
          },
        ],
      },
      {
        userId: STUDENT_B_USER.id,
        notifications: [
          {
            id: 8002,
            title: '学生乙通知',
            content: '仅学生乙会话可见',
            type: 'system',
            read: false,
            reservationId: null,
            createdAt: '2026-02-25T10:02:00.000Z',
          },
        ],
      },
    ],
  })

  await bindIsolationMockApis(page, state, STUDENT_A_USER)
  await page.goto('/notifications')
  await expect(page.getByRole('heading', { name: '消息通知' })).toBeVisible()
  await expect(page.getByText('学生甲通知')).toBeVisible()
  await expect(page.getByText('学生乙通知')).toHaveCount(0)

  const studentBContext = await browser.newContext({ baseURL: E2E_BASE_URL })
  try {
    const studentBPage = await studentBContext.newPage()
    await bindIsolationMockApis(studentBPage, state, STUDENT_B_USER)

    await studentBPage.goto('/notifications')
    await expect(studentBPage.getByRole('heading', { name: '消息通知' })).toBeVisible()
    await expect(studentBPage.getByText('学生乙通知')).toBeVisible()
    await expect(studentBPage.getByText('学生甲通知')).toHaveCount(0)
  } finally {
    await studentBContext.close()
  }
})

test('S13 regression: WS 场景下学生通知推送不会污染管理员会话', async ({ page, browser }) => {
  const state = createNotificationState({
    initialNotifications: [
      {
        userId: ADMIN_USER.id,
        notifications: [
          {
            id: 8201,
            title: '管理员初始通知',
            content: '仅管理员会话可见',
            type: 'system',
            read: false,
            reservationId: null,
            createdAt: '2026-03-07T07:50:00.000Z',
          },
        ],
      },
    ],
  })

  await bindIsolationMockApis(page, state, ADMIN_USER)
  await page.goto('/admin/notifications')
  await expect(page.getByRole('heading', { name: '消息通知' })).toBeVisible()
  await expect(page.getByText('管理员初始通知')).toBeVisible()
  await expect(page.getByText('学生 WS 推送通知')).toHaveCount(0)

  appendNotificationForUser(state, STUDENT_A_USER.id, {
    title: '学生 WS 推送通知',
    content: '仅学生会话应接收',
    type: 'review',
    read: false,
    reservationId: 4501,
    createdAt: '2026-03-07T08:00:00.000Z',
  })
  await expect.poll(() => unreadCountForUser(state, STUDENT_A_USER.id)).toBe(1)

  await page.reload()
  await expect(page.getByRole('heading', { name: '消息通知' })).toBeVisible()
  await expect(page.getByText('管理员初始通知')).toBeVisible()
  await expect(page.getByText('学生 WS 推送通知')).toHaveCount(0)

  const studentContext = await browser.newContext({ baseURL: E2E_BASE_URL })
  try {
    const studentPage = await studentContext.newPage()
    await bindIsolationMockApis(studentPage, state, STUDENT_A_USER)

    await studentPage.goto('/notifications')
    await expect(studentPage.getByRole('heading', { name: '消息通知' })).toBeVisible()
    await expect(studentPage.getByText('学生 WS 推送通知')).toBeVisible()
    await expect(studentPage.getByText('仅学生会话应接收')).toBeVisible()
    await expect(studentPage.getByText('管理员初始通知')).toHaveCount(0)
  } finally {
    await studentContext.close()
  }
})
