import { mount } from '@vue/test-utils'
import SearchBar from '../SearchBar.vue'

// Mock naive-ui components
vi.mock('naive-ui', () => ({
  NModal: {
    name: 'NModal',
    template: '<div v-if="show" class="n-modal"><slot /></div>',
    props: ['show', 'autoFocus', 'transformOrigin'],
  },
  NInput: {
    name: 'NInput',
    template: '<input class="n-input" :value="value" :placeholder="placeholder" @input="$emit(\'update:value\', $event.target.value)" @keydown="$emit(\'keydown\', $event)" />',
    props: ['value', 'placeholder', 'size', 'clearable', 'bordered'],
    methods: {
      focus() {},
    },
  },
  NIcon: {
    name: 'NIcon',
    template: '<i><slot /></i>',
    props: ['size'],
  },
  NSpin: {
    name: 'NSpin',
    template: '<div class="n-spin"><slot /></div>',
  },
  NEmpty: {
    name: 'NEmpty',
    template: '<div class="n-empty">{{ description }}</div>',
    props: ['description'],
  },
  NTag: {
    name: 'NTag',
    template: '<span class="n-tag"><slot /></span>',
    props: ['size', 'type'],
  },
}))

vi.mock('@vicons/ionicons5', () => ({
  SearchOutline: { name: 'SearchOutline', template: '<svg />' },
  HardwareChipOutline: { name: 'HardwareChipOutline', template: '<svg />' },
  FlaskOutline: { name: 'FlaskOutline', template: '<svg />' },
}))

vi.mock('vue-router', () => ({
  useRouter: () => ({
    push: vi.fn(),
  }),
}))

vi.mock('@tanstack/vue-query', () => ({
  useQuery: () => ({
    data: { value: null },
    isLoading: { value: false },
  }),
}))

vi.mock('@/api/modules/equipment', () => ({
  getEquipmentList: vi.fn(),
}))

vi.mock('@/api/modules/lab', () => ({
  getLabList: vi.fn(),
}))

function createWrapper() {
  return mount(SearchBar)
}

describe('SearchBar', () => {
  describe('rendering', () => {
    it('renders the search trigger element', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('Cmd+K')
    })

    it('renders the search placeholder text', () => {
      const wrapper = createWrapper()
      expect(wrapper.text()).toContain('搜索实验室或设备')
    })

    it('does not show modal initially', () => {
      const wrapper = createWrapper()
      const modal = wrapper.find('.n-modal')
      expect(modal.exists()).toBe(false)
    })
  })

  describe('modal interaction', () => {
    it('opens modal when trigger is clicked', async () => {
      const wrapper = createWrapper()
      const trigger = wrapper.find('.cursor-pointer')
      await trigger.trigger('click')
      const modal = wrapper.find('.n-modal')
      expect(modal.exists()).toBe(true)
    })

    it('shows search input inside modal', async () => {
      const wrapper = createWrapper()
      await wrapper.find('.cursor-pointer').trigger('click')
      const input = wrapper.find('.n-input')
      expect(input.exists()).toBe(true)
    })

    it('shows initial guidance text when no search keyword', async () => {
      const wrapper = createWrapper()
      await wrapper.find('.cursor-pointer').trigger('click')
      expect(wrapper.text()).toContain('输入关键词开始搜索')
    })

    it('shows ESC hint in modal footer', async () => {
      const wrapper = createWrapper()
      await wrapper.find('.cursor-pointer').trigger('click')
      expect(wrapper.text()).toContain('ESC')
      expect(wrapper.text()).toContain('关闭')
    })
  })

  describe('keyboard shortcut', () => {
    it('opens modal on Ctrl+K keydown', async () => {
      const wrapper = createWrapper()
      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'k', ctrlKey: true }))
      await wrapper.vm.$nextTick()
      const modal = wrapper.find('.n-modal')
      expect(modal.exists()).toBe(true)
    })
  })

  describe('cleanup', () => {
    it('removes keydown listener on unmount', () => {
      const spy = vi.spyOn(document, 'removeEventListener')
      const wrapper = createWrapper()
      wrapper.unmount()
      expect(spy).toHaveBeenCalledWith('keydown', expect.any(Function))
      spy.mockRestore()
    })
  })
})
