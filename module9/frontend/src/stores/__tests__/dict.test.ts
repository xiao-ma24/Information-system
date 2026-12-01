import { setActivePinia, createPinia } from 'pinia'
import { useDictStore } from '../dict'

describe('useDictStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('initial state', () => {
    it('has built-in dictionaries', () => {
      const store = useDictStore()
      expect(Object.keys(store.dicts)).toContain('equipmentCategory')
      expect(Object.keys(store.dicts)).toContain('equipmentStatus')
      expect(Object.keys(store.dicts)).toContain('reservationStatus')
      expect(Object.keys(store.dicts)).toContain('userRole')
    })
  })

  describe('getDict', () => {
    it('returns items for existing key', () => {
      const store = useDictStore()
      const categories = store.getDict('equipmentCategory')
      expect(categories.length).toBe(6)
      expect(categories[0]).toEqual({ label: '\u5149\u5b66\u4eea\u5668', value: 'optical' })
    })

    it('returns empty array for non-existing key', () => {
      const store = useDictStore()
      expect(store.getDict('nonExistent')).toEqual([])
    })

    it('returns equipmentStatus items', () => {
      const store = useDictStore()
      const statuses = store.getDict('equipmentStatus')
      expect(statuses.length).toBe(4)
      const values = statuses.map((s) => s.value)
      expect(values).toEqual(['available', 'in-use', 'maintenance', 'scrapped'])
    })

    it('returns reservationStatus items', () => {
      const store = useDictStore()
      const statuses = store.getDict('reservationStatus')
      expect(statuses.length).toBe(6)
    })

    it('returns userRole items', () => {
      const store = useDictStore()
      const roles = store.getDict('userRole')
      expect(roles.length).toBe(3)
    })
  })

  describe('getDictLabel', () => {
    it('returns label for existing key and value', () => {
      const store = useDictStore()
      expect(store.getDictLabel('equipmentCategory', 'optical')).toBe('\u5149\u5b66\u4eea\u5668')
      expect(store.getDictLabel('equipmentCategory', 'electronic')).toBe('\u7535\u5b50\u8bbe\u5907')
    })

    it('returns stringified value for non-existing key', () => {
      const store = useDictStore()
      expect(store.getDictLabel('nonExistent', 'test')).toBe('test')
    })

    it('returns stringified value when value not found in dict', () => {
      const store = useDictStore()
      expect(store.getDictLabel('equipmentCategory', 'unknown')).toBe('unknown')
    })

    it('returns label for equipmentStatus', () => {
      const store = useDictStore()
      expect(store.getDictLabel('equipmentStatus', 'available')).toBe('\u53ef\u7528')
      expect(store.getDictLabel('equipmentStatus', 'in-use')).toBe('\u4f7f\u7528\u4e2d')
      expect(store.getDictLabel('equipmentStatus', 'maintenance')).toBe('\u7ef4\u4fee\u4e2d')
      expect(store.getDictLabel('equipmentStatus', 'scrapped')).toBe('\u5df2\u62a5\u5e9f')
    })

    it('returns label for userRole', () => {
      const store = useDictStore()
      expect(store.getDictLabel('userRole', 'admin')).toBe('\u7ba1\u7406\u5458')
      expect(store.getDictLabel('userRole', 'teacher')).toBe('\u6559\u5e08')
      expect(store.getDictLabel('userRole', 'student')).toBe('\u5b66\u751f')
    })
  })
})
