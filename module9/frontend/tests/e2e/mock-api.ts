import type { Page, Route } from '@playwright/test'

interface MockTimeSlot {
  startTime: string
  endTime: string
  available: boolean
}

interface CalendarMockOptions {
  equipmentId?: number
  slots?: MockTimeSlot[]
}

interface CalendarFailureMockOptions {
  equipmentId?: number
  failEquipment?: boolean
  failSlots?: boolean
  failMessage?: string
}

interface MockEquipmentRecord {
  id: number
  name: string
  model: string
  serialNumber: string
  category: string
  labId: number
  labName: string
  status: 'available' | 'in-use' | 'maintenance' | 'scrapped'
  description?: string
  image?: string
  manufacturer?: string
  purchaseDate?: string
  value?: number
  manualUrl?: string
  createdAt: string
}

interface StudentEquipmentMockOptions {
  equipmentList?: MockEquipmentRecord[]
}

interface MyReservationsMockOptions {
  records?: MockReservationRecord[]
  onCancel?: (id: number) => void
}

type MockUserRole = 'student' | 'teacher' | 'admin'

interface AuthSessionOptions {
  role?: MockUserRole
  permissions?: string[]
}

interface MockReservationRecord {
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
  remark?: string
  status: 'pending' | 'approved' | 'rejected' | 'cancelled' | 'completed' | 'in-use'
  reviewerId?: number
  reviewerName?: string
  reviewComment?: string
  createdAt: string
  updatedAt: string
}

interface ReviewMockOptions {
  pendingRecords?: MockReservationRecord[]
  reviewedRecords?: MockReservationRecord[]
  onSubmitReview?: () => void
}

interface MockRuleRecord {
  id: number
  name: string
  equipmentId?: number
  labId?: number
  targetRole: 'all' | 'teacher' | 'student'
  maxDuration: number
  maxAdvanceDays: number
  minCancelHours: number
  maxActiveReservations: number
  priority: number
  minCreditScore: number
  enabled: boolean
  createdAt: string
}

interface RulesMockOptions {
  rules?: MockRuleRecord[]
}

const defaultEquipmentId = 1

const baseMockUser = {
  id: 1001,
  username: 'e2e-user',
  realName: 'E2E User',
  email: 'e2e.user@example.com',
  phone: '13800000000',
  department: 'Computer Science',
  creditScore: 100,
  status: 'active',
  createdAt: '2026-01-01T00:00:00.000Z',
}

function createMockUser(role: MockUserRole, permissions: string[]) {
  return {
    ...baseMockUser,
    role,
    permissions,
  }
}

const mockUserByRole: Record<MockUserRole, ReturnType<typeof createMockUser>> = {
  student: createMockUser('student', ['reservation:create']),
  teacher: createMockUser('teacher', ['reservation:create', 'reservation:review']),
  admin: createMockUser('admin', ['*']),
}

const mockEquipment = {
  id: defaultEquipmentId,
  name: '示波器',
  model: 'TBS2000',
  serialNumber: 'E2E-SN-001',
  category: 'electronic',
  labId: 1,
  labName: '电子实验室',
  status: 'available',
  createdAt: '2026-01-01T00:00:00.000Z',
}

const mockUnavailableEquipment: MockEquipmentRecord = {
  id: 2,
  name: '离心机',
  model: 'CF-3000',
  serialNumber: 'E2E-SN-002',
  category: 'mechanical',
  labId: 1,
  labName: '电子实验室',
  status: 'maintenance',
  createdAt: '2026-01-01T00:00:00.000Z',
}

const defaultStudentEquipmentList: MockEquipmentRecord[] = [mockEquipment, mockUnavailableEquipment]

const defaultMyReservationRecords: MockReservationRecord[] = [
  {
    id: 501,
    userId: baseMockUser.id,
    userName: baseMockUser.realName,
    equipmentId: defaultEquipmentId,
    equipmentName: mockEquipment.name,
    labName: mockEquipment.labName,
    date: '2026-03-01',
    startTime: '09:00',
    endTime: '10:00',
    purpose: '课程实验',
    participants: 3,
    status: 'pending',
    createdAt: '2026-02-20T09:00:00.000Z',
    updatedAt: '2026-02-20T09:00:00.000Z',
  },
  {
    id: 502,
    userId: baseMockUser.id,
    userName: baseMockUser.realName,
    equipmentId: 2,
    equipmentName: mockUnavailableEquipment.name,
    labName: mockUnavailableEquipment.labName,
    date: '2026-02-25',
    startTime: '14:00',
    endTime: '15:00',
    purpose: '实验复盘',
    participants: 2,
    status: 'completed',
    createdAt: '2026-02-18T10:00:00.000Z',
    updatedAt: '2026-02-18T10:00:00.000Z',
  },
]

export const mockSlotsWithGap: MockTimeSlot[] = [
  { startTime: '09:00', endTime: '10:00', available: true },
  { startTime: '10:00', endTime: '11:00', available: true },
  { startTime: '11:00', endTime: '12:00', available: true },
  { startTime: '13:00', endTime: '14:00', available: true },
]

export const mockSlotsWithUnavailable: MockTimeSlot[] = [
  { startTime: '09:00', endTime: '10:00', available: true },
  { startTime: '10:00', endTime: '11:00', available: false },
  { startTime: '11:00', endTime: '12:00', available: true },
  { startTime: '13:00', endTime: '14:00', available: true },
]

const mockPendingReviews: MockReservationRecord[] = [
  {
    id: 2001,
    userId: 3001,
    userName: '李同学',
    equipmentId: 1,
    equipmentName: '示波器',
    labName: '电子实验室',
    date: '2026-03-01',
    startTime: '09:00',
    endTime: '10:00',
    purpose: '课程实验',
    participants: 2,
    status: 'pending',
    createdAt: '2026-02-20T08:30:00.000Z',
    updatedAt: '2026-02-20T08:30:00.000Z',
  },
]

const mockReviewedReviews: MockReservationRecord[] = [
  {
    id: 2002,
    userId: 3002,
    userName: '王老师',
    equipmentId: 1,
    equipmentName: '示波器',
    labName: '电子实验室',
    date: '2026-02-28',
    startTime: '14:00',
    endTime: '16:00',
    purpose: '科研测试',
    participants: 1,
    status: 'approved',
    reviewerId: 9001,
    reviewerName: '管理员A',
    reviewComment: '时段合理',
    createdAt: '2026-02-18T09:00:00.000Z',
    updatedAt: '2026-02-18T10:00:00.000Z',
  },
]

const mockRules: MockRuleRecord[] = [
  {
    id: 501,
    name: '通用预约规则',
    targetRole: 'all',
    maxDuration: 4,
    maxAdvanceDays: 7,
    minCancelHours: 2,
    maxActiveReservations: 2,
    priority: 10,
    minCreditScore: 60,
    enabled: true,
    createdAt: '2026-01-01T00:00:00.000Z',
  },
  {
    id: 502,
    name: '学生晚间预约限制',
    targetRole: 'student',
    maxDuration: 2,
    maxAdvanceDays: 3,
    minCancelHours: 6,
    maxActiveReservations: 1,
    priority: 20,
    minCreditScore: 80,
    enabled: false,
    createdAt: '2026-01-02T00:00:00.000Z',
  },
]

function success<T>(data: T) {
  return { code: 200, message: 'ok', data }
}

function pageResult<T>(records: T[], page = 1, size = 10) {
  const total = records.length
  const pages = total === 0 ? 0 : Math.ceil(total / Math.max(size, 1))
  return { records, total, page, size, pages }
}

function fulfillJson(route: Route, body: unknown) {
  return route.fulfill({
    status: 200,
    contentType: 'application/json; charset=utf-8',
    body: JSON.stringify(body),
  })
}

function fail(route: Route, message = 'mock failed') {
  return route.fulfill({
    status: 200,
    contentType: 'application/json; charset=utf-8',
    body: JSON.stringify({ code: 500, message, data: null }),
  })
}

function parsePositiveInteger(value: string | null, fallback: number) {
  const parsed = Number(value)
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback
}

function buildPagedData<T>(records: T[], requestUrl: string) {
  const url = new URL(requestUrl)
  const page = parsePositiveInteger(url.searchParams.get('page'), 1)
  const size = parsePositiveInteger(url.searchParams.get('size'), 12)
  const startIndex = (page - 1) * size

  return {
    records: records.slice(startIndex, startIndex + size),
    total: records.length,
    page,
    size,
    pages: Math.ceil(records.length / size),
  }
}

function resolveMockUser(options: AuthSessionOptions = {}) {
  const role = options.role ?? 'student'
  const user = mockUserByRole[role]
  return {
    ...user,
    permissions: options.permissions ?? user.permissions,
  }
}

export async function setupAuthenticatedSession(page: Page, options: AuthSessionOptions = {}) {
  await page.addInitScript(() => {
    sessionStorage.setItem('access_token', 'e2e-access-token')
    sessionStorage.setItem('refresh_token', 'e2e-refresh-token')
  })

  const user = resolveMockUser(options)
  await page.route('**/api/auth/me', (route) => fulfillJson(route, success(user)))

  let notificationSubscriptions = [
    { eventType: 'submit', enabled: true },
    { eventType: 'approve', enabled: true },
    { eventType: 'reject', enabled: true },
    { eventType: 'modify', enabled: true },
    { eventType: 'cancel', enabled: true },
    { eventType: 'check-in', enabled: true },
    { eventType: 'check-out', enabled: true },
    { eventType: 'lock', enabled: true },
    { eventType: 'unlock', enabled: true },
  ]

  await page.route(new RegExp('/api/notification-subscriptions(?:\\?.*)?$'), (route) => {
    const method = route.request().method()
    if (method === 'GET') {
      return fulfillJson(route, success(notificationSubscriptions))
    }

    if (method === 'PUT') {
      const payload = route.request().postDataJSON() as
        | Array<{ eventType?: string; enabled?: boolean }>
        | null
      if (Array.isArray(payload)) {
        notificationSubscriptions = payload
          .filter(
            (
              item,
            ): item is {
              eventType:
                | 'submit'
                | 'approve'
                | 'reject'
                | 'modify'
                | 'cancel'
                | 'check-in'
                | 'check-out'
                | 'lock'
                | 'unlock'
              enabled: boolean
            } =>
              [
                'submit',
                'approve',
                'reject',
                'modify',
                'cancel',
                'check-in',
                'check-out',
                'lock',
                'unlock',
              ].includes(item?.eventType ?? '') &&
              typeof item?.enabled === 'boolean',
          )
          .map((item) => ({ eventType: item.eventType, enabled: item.enabled }))
      }
      return fulfillJson(route, success(notificationSubscriptions))
    }

    return route.continue()
  })
}

export async function mockReservationCalendarApis(page: Page, options: CalendarMockOptions = {}) {
  const equipmentId = options.equipmentId ?? defaultEquipmentId
  const slots = options.slots ?? mockSlotsWithGap

  await page.route(new RegExp(`/api/equipment/${equipmentId}$`), (route) =>
    fulfillJson(route, success({ ...mockEquipment, id: equipmentId })),
  )
  await page.route(new RegExp(`/api/equipment/${equipmentId}/slots(?:\\?.*)?$`), (route) =>
    fulfillJson(route, success(slots)),
  )
}

export async function mockReservationCalendarFailureApis(page: Page, options: CalendarFailureMockOptions = {}) {
  const equipmentId = options.equipmentId ?? defaultEquipmentId
  const failEquipment = options.failEquipment ?? false
  const failSlots = options.failSlots ?? true
  const failMessage = options.failMessage ?? '预约信息加载失败'

  await page.route(new RegExp(`/api/equipment/${equipmentId}$`), (route) =>
    failEquipment ? fail(route, failMessage) : fulfillJson(route, success({ ...mockEquipment, id: equipmentId })),
  )
  await page.route(new RegExp(`/api/equipment/${equipmentId}/slots(?:\\?.*)?$`), (route) =>
    failSlots ? fail(route, failMessage) : fulfillJson(route, success(mockSlotsWithGap)),
  )
}

export async function mockStudentEquipmentApis(page: Page, options: StudentEquipmentMockOptions = {}) {
  const equipmentList = options.equipmentList ?? defaultStudentEquipmentList
  const equipmentById = new Map<number, MockEquipmentRecord>(equipmentList.map((item) => [item.id, item]))

  await page.route(/\/api\/equipment(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }

    const requestUrl = new URL(route.request().url())
    const status = requestUrl.searchParams.get('status')
    const category = requestUrl.searchParams.get('category')
    const labId = requestUrl.searchParams.get('labId')
    const keyword = requestUrl.searchParams.get('keyword')?.trim().toLowerCase()

    let records = equipmentList
    if (status) {
      records = records.filter((item) => item.status === status)
    }
    if (category) {
      records = records.filter((item) => item.category === category)
    }
    if (labId) {
      records = records.filter((item) => String(item.labId) === labId)
    }
    if (keyword) {
      records = records.filter((item) =>
        [item.name, item.model, item.labName].some((text) => text.toLowerCase().includes(keyword)),
      )
    }

    return fulfillJson(route, success(buildPagedData(records, route.request().url())))
  })

  await page.route(/\/api\/equipment\/\d+(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }

    const matched = route.request().url().match(/\/api\/equipment\/(\d+)(?:\?.*)?$/)
    const equipmentId = matched ? Number(matched[1]) : NaN
    const equipment = equipmentById.get(equipmentId)

    if (!equipment) {
      return fail(route, '设备不存在')
    }
    return fulfillJson(route, success(equipment))
  })
}

export async function mockMyReservationsApis(page: Page, options: MyReservationsMockOptions = {}) {
  const records = options.records ?? defaultMyReservationRecords

  await page.route(/\/api\/reservations(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }

    const requestUrl = new URL(route.request().url())
    const status = requestUrl.searchParams.get('status')
    const userId = requestUrl.searchParams.get('userId')

    let filteredRecords = records
    if (status) {
      filteredRecords = filteredRecords.filter((item) => item.status === status)
    }
    if (userId) {
      filteredRecords = filteredRecords.filter((item) => String(item.userId) === userId)
    }

    return fulfillJson(route, success(buildPagedData(filteredRecords, route.request().url())))
  })

  await page.route(/\/api\/reservations\/\d+\/cancel(?:\?.*)?$/, (route) => {
    if (route.request().method() !== 'POST') {
      return route.continue()
    }

    const matched = route.request().url().match(/\/api\/reservations\/(\d+)\/cancel(?:\?.*)?$/)
    const reservationId = matched ? Number(matched[1]) : NaN
    if (Number.isFinite(reservationId)) {
      options.onCancel?.(reservationId)
    }

    return fulfillJson(route, success(null))
  })
}

export async function mockReservationSubmitApis(page: Page, onCreateReservation: () => void) {
  await page.route('**/api/reservations', (route) => {
    const method = route.request().method()
    if (method === 'POST') {
      onCreateReservation()
      return fulfillJson(
        route,
        success({
          id: 9527,
          equipmentId: defaultEquipmentId,
        }),
      )
    }

    if (method === 'GET') {
      return fulfillJson(
        route,
        success({
          records: [],
          total: 0,
          page: 1,
          size: 12,
          pages: 0,
        }),
      )
    }

    return route.continue()
  })
}

export async function mockReservationSubmitDelayedApis(
  page: Page,
  delayMs: number,
  onCreateReservation: () => void,
) {
  await page.route('**/api/reservations', async (route) => {
    const method = route.request().method()
    if (method === 'POST') {
      onCreateReservation()
      await new Promise((resolve) => setTimeout(resolve, delayMs))
      return fulfillJson(
        route,
        success({
          id: 9527,
          equipmentId: defaultEquipmentId,
        }),
      )
    }

    if (method === 'GET') {
      return fulfillJson(
        route,
        success({
          records: [],
          total: 0,
          page: 1,
          size: 12,
          pages: 0,
        }),
      )
    }

    return route.continue()
  })
}

export async function mockReservationSubmitFailureApis(
  page: Page,
  onCreateReservation: () => void,
  failMessage = '预约失败模拟',
) {
  await page.route('**/api/reservations', (route) => {
    const method = route.request().method()
    if (method === 'POST') {
      onCreateReservation()
      return fail(route, failMessage)
    }

    if (method === 'GET') {
      return fulfillJson(
        route,
        success({
          records: [],
          total: 0,
          page: 1,
          size: 12,
          pages: 0,
        }),
      )
    }

    return route.continue()
  })
}

export async function mockAdminReviewApis(page: Page, options: ReviewMockOptions = {}) {
  const pendingRecords = options.pendingRecords ?? mockPendingReviews
  const reviewedRecords = options.reviewedRecords ?? mockReviewedReviews

  await page.route(new RegExp('/api/reviews/pending(?:\\?.*)?$'), (route) =>
    fulfillJson(route, success(pageResult(pendingRecords, 1, 50))),
  )
  await page.route(new RegExp('/api/reviews/completed(?:\\?.*)?$'), (route) =>
    fulfillJson(route, success(pageResult(reviewedRecords, 1, 50))),
  )
  await page.route(new RegExp('/api/reservations/(\\d+)$'), (route) => {
    const id = Number(route.request().url().split('/').pop())
    const found = [...pendingRecords, ...reviewedRecords].find((item) => item.id === id) ?? pendingRecords[0]
    return fulfillJson(route, success(found))
  })
  await page.route(new RegExp('/api/orders/by-reservation/(\\d+)$'), (route) =>
    fulfillJson(route, success({ timeline: [] })),
  )
  await page.route('**/api/reviews', (route) => {
    if (route.request().method() === 'POST') {
      options.onSubmitReview?.()
      return fulfillJson(route, success(null))
    }
    return route.continue()
  })
}

export async function mockAdminRulesApis(page: Page, options: RulesMockOptions = {}) {
  let records = (options.rules ?? mockRules).map((rule) => ({ ...rule }))

  await page.route(new RegExp('/api/rules(?:\\?.*)?$'), (route) => {
    const method = route.request().method()
    if (method === 'GET') {
      return fulfillJson(route, success(pageResult(records, 1, 100)))
    }
    return route.continue()
  })

  await page.route(new RegExp('/api/rules/\\d+/toggle$'), (route) => {
    if (route.request().method() !== 'PATCH') {
      return route.continue()
    }
    const id = Number(route.request().url().match(/\/rules\/(\d+)\/toggle$/)?.[1])
    const payload = route.request().postDataJSON() as { enabled?: boolean } | null
    const nextEnabled = payload?.enabled
    if (Number.isFinite(id) && typeof nextEnabled === 'boolean') {
      records = records.map((rule) => (rule.id === id ? { ...rule, enabled: nextEnabled } : rule))
    }
    return fulfillJson(route, success(null))
  })

  await page.route(new RegExp('/api/rules/\\d+$'), (route) => {
    const method = route.request().method()
    if (method === 'DELETE') {
      const id = Number(route.request().url().match(/\/rules\/(\d+)$/)?.[1])
      if (Number.isFinite(id)) {
        records = records.filter((rule) => rule.id !== id)
      }
      return fulfillJson(route, success(null))
    }

    if (method === 'PUT') {
      const id = Number(route.request().url().match(/\/rules\/(\d+)$/)?.[1])
      const payload = route.request().postDataJSON() as Partial<MockRuleRecord> | null
      if (Number.isFinite(id) && payload) {
        records = records.map((rule) => (rule.id === id ? { ...rule, ...payload } : rule))
      }
      return fulfillJson(route, success(null))
    }

    return route.continue()
  })
}

export async function mockAdminHoverJitterApis(page: Page) {
  const labs = [
    {
      id: 11,
      name: '回归实验室A',
      location: '工程楼 A 区',
      building: '工程楼',
      floor: 3,
      roomNumber: '301',
      manager: '张教授',
      managerId: 3001,
      capacity: 30,
      openTime: '08:00',
      closeTime: '22:00',
      status: 'open' as const,
      equipmentCount: 5,
      createdAt: '2026-01-01T00:00:00.000Z',
    },
    {
      id: 12,
      name: '回归实验室B',
      location: '信息楼 B 区',
      building: '信息楼',
      floor: 4,
      roomNumber: '402',
      manager: '李老师',
      managerId: 3002,
      capacity: 24,
      openTime: '09:00',
      closeTime: '20:00',
      status: 'maintenance' as const,
      equipmentCount: 3,
      createdAt: '2026-01-01T00:00:00.000Z',
    },
  ]

  const equipmentRecords: MockEquipmentRecord[] = [
    {
      id: 101,
      name: '回归设备A',
      model: 'REG-100',
      serialNumber: 'REG-SN-101',
      category: 'electronic',
      labId: 11,
      labName: '回归实验室A',
      status: 'available',
      createdAt: '2026-01-01T00:00:00.000Z',
    },
    {
      id: 102,
      name: '回归设备B',
      model: 'REG-200',
      serialNumber: 'REG-SN-102',
      category: 'optical',
      labId: 12,
      labName: '回归实验室B',
      status: 'maintenance',
      createdAt: '2026-01-01T00:00:00.000Z',
    },
  ]

  const realtimeStatus = [
    {
      equipmentId: 501,
      equipmentName: '回归状态设备A',
      status: 'available',
      currentUser: '系统管理员',
      estimatedEndTime: '18:00',
    },
    {
      equipmentId: 502,
      equipmentName: '回归状态设备B',
      status: 'in-use',
      currentUser: '测试用户',
      estimatedEndTime: '20:30',
    },
  ]

  const adminUsers = [
    {
      id: 9001,
      username: 'admin-regression',
      realName: '回归用户A',
      email: 'admin.regression@example.com',
      phone: '13800000001',
      role: 'admin',
      department: '系统管理部',
      creditScore: 98,
      status: 'active',
      createdAt: '2026-01-01T00:00:00.000Z',
    },
    {
      id: 9002,
      username: 'teacher-regression',
      realName: '回归用户B',
      email: 'teacher.regression@example.com',
      phone: '13800000002',
      role: 'teacher',
      department: '计算机学院',
      creditScore: 92,
      status: 'active',
      createdAt: '2026-01-01T00:00:00.000Z',
    },
    {
      id: 9003,
      username: 'student-regression',
      realName: '回归用户C',
      email: 'student.regression@example.com',
      phone: '13800000003',
      role: 'student',
      department: '软件学院',
      creditScore: 88,
      status: 'active',
      createdAt: '2026-01-01T00:00:00.000Z',
    },
  ]

  await mockAdminRulesApis(page)

  await page.route(new RegExp('/api/labs(?:\\?.*)?$'), (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    return fulfillJson(route, success(buildPagedData(labs, route.request().url())))
  })

  await page.route(new RegExp('/api/equipment(?:\\?.*)?$'), (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    return fulfillJson(route, success(buildPagedData(equipmentRecords, route.request().url())))
  })

  await page.route(new RegExp('/api/usage/realtime(?:\\?.*)?$'), (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    return fulfillJson(route, success(realtimeStatus))
  })

  await page.route(new RegExp('/api/users(?:\\?.*)?$'), (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }

    const requestUrl = new URL(route.request().url())
    const role = requestUrl.searchParams.get('role')
    const keyword = requestUrl.searchParams.get('keyword')?.trim().toLowerCase()

    let records = adminUsers
    if (role) {
      records = records.filter((item) => item.role === role)
    }
    if (keyword) {
      records = records.filter((item) =>
        [item.username, item.realName, item.email].some((value) => value.toLowerCase().includes(keyword)),
      )
    }

    return fulfillJson(route, success(buildPagedData(records, route.request().url())))
  })

  await page.route(new RegExp('/api/notifications/unread-count(?:\\?.*)?$'), (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    return fulfillJson(route, success(0))
  })

  await page.route(new RegExp('/api/notifications/read-all(?:\\?.*)?$'), (route) => {
    if (route.request().method() !== 'PUT') {
      return route.continue()
    }
    return fulfillJson(route, success(null))
  })

  await page.route(new RegExp('/api/notifications(?:\\?.*)?$'), (route) => {
    if (route.request().method() !== 'GET') {
      return route.continue()
    }
    return fulfillJson(route, success(pageResult([], 1, 10)))
  })
}
