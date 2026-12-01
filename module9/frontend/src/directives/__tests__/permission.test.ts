import { mount } from '@vue/test-utils'
import { defineComponent } from 'vue'
import { setActivePinia, createPinia } from 'pinia'
import { permissionDirective } from '../permission'
import { useAuthStore } from '@/stores/auth'
import type { UserInfo } from '@/api/types/user'

// Mock the auth API module (required by auth store)
vi.mock('@/api/modules/auth', () => ({
  getCurrentUser: vi.fn(),
  refreshToken: vi.fn(),
  logout: vi.fn().mockResolvedValue({}),
}))

// Mock the router (required by auth store)
vi.mock('@/router', () => ({
  default: { push: vi.fn() },
}))

const mockStudent: UserInfo = {
  id: 1,
  username: 'student1',
  realName: 'Student One',
  email: 'student@example.com',
  phone: '13800138000',
  role: 'student',
  department: 'Physics',
  creditScore: 90,
  status: 'active',
  createdAt: '2026-01-01T00:00:00',
  permissions: ['reservation:create', 'reservation:cancel', 'equipment:view'],
}

const mockAdmin: UserInfo = {
  ...mockStudent,
  id: 2,
  username: 'admin1',
  role: 'admin',
  permissions: [],
}

function createTestComponent(permissionValue: string | string[]) {
  return defineComponent({
    directives: { permission: permissionDirective },
    template: `<div v-permission="permission" data-testid="target">Content</div>`,
    setup() {
      return { permission: permissionValue }
    },
  })
}

function mountWithPermission(permissionValue: string | string[]) {
  const TestComp = createTestComponent(permissionValue)
  return mount(TestComp)
}

describe('v-permission directive', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('with single permission string', () => {
    it('shows element when user has the permission', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const wrapper = mountWithPermission('reservation:create')
      const target = wrapper.find('[data-testid="target"]')
      expect(target.element.hidden).toBe(false)
    })

    it('hides element when user does not have the permission', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const wrapper = mountWithPermission('user:delete')
      const target = wrapper.find('[data-testid="target"]')
      expect(target.element.hidden).toBe(true)
    })
  })

  describe('with permission array', () => {
    it('shows element when user has at least one of the permissions', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const wrapper = mountWithPermission(['reservation:create', 'user:delete'])
      const target = wrapper.find('[data-testid="target"]')
      expect(target.element.hidden).toBe(false)
    })

    it('hides element when user has none of the permissions', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const wrapper = mountWithPermission(['user:delete', 'admin:settings'])
      const target = wrapper.find('[data-testid="target"]')
      expect(target.element.hidden).toBe(true)
    })
  })

  describe('admin role', () => {
    it('always shows element for admin regardless of permission', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockAdmin)

      const wrapper = mountWithPermission('any:permission')
      const target = wrapper.find('[data-testid="target"]')
      expect(target.element.hidden).toBe(false)
    })

    it('always shows element for admin with permission array', () => {
      const authStore = useAuthStore()
      authStore.setUser(mockAdmin)

      const wrapper = mountWithPermission(['unknown:perm1', 'unknown:perm2'])
      const target = wrapper.find('[data-testid="target"]')
      expect(target.element.hidden).toBe(false)
    })
  })

  describe('reactive updates', () => {
    it('updates visibility when permission binding changes', async () => {
      const authStore = useAuthStore()
      authStore.setUser(mockStudent)

      const TestComp = defineComponent({
        directives: { permission: permissionDirective },
        template: `<div v-permission="perm" data-testid="target">Content</div>`,
        data() {
          return { perm: 'reservation:create' as string }
        },
      })

      const wrapper = mount(TestComp)
      const target = wrapper.find('[data-testid="target"]')
      expect(target.element.hidden).toBe(false)

      await wrapper.setData({ perm: 'user:delete' })
      expect(target.element.hidden).toBe(true)
    })
  })

  describe('no user set', () => {
    it('hides element when no user is authenticated', () => {
      // No user set in auth store
      const wrapper = mountWithPermission('reservation:create')
      const target = wrapper.find('[data-testid="target"]')
      expect(target.element.hidden).toBe(true)
    })
  })
})
