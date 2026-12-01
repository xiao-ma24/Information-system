import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref, unref } from 'vue'
import AdminMaintenanceView from '../AdminMaintenanceView.vue'

vi.mock('vue-router', async () => {
  const actual = await vi.importActual<typeof import('vue-router')>('vue-router')
  return {
    ...actual,
    useRouter: () => ({ push: vi.fn() }),
    useRoute: () => ({ path: '/admin/maintenance/faults', meta: { section: 'faults' } }),
  }
})

vi.mock('@/api/modules/lab', () => ({
  createLabClosure: vi.fn(),
}))

vi.mock('@/api/modules/equipment', () => ({
  getEquipmentList: vi.fn(),
  getDueReplacementEquipments: vi.fn(),
  getEquipmentConfig: vi.fn(),
  saveEquipmentConfig: vi.fn(),
}))

vi.mock('@/api/modules/software', () => ({
  getDueUpdateSoftware: vi.fn(),
  getSoftwareList: vi.fn(),
  completeSoftwareUpdate: vi.fn(),
}))

vi.mock('@/api/modules/maintenance', () => ({
  acceptFault: vi.fn(),
  completeFault: vi.fn(),
  completeMaterialRequest: vi.fn(),
  createConsumable: vi.fn(),
  createEquipmentScrap: vi.fn(),
  createFaultClosure: vi.fn(),
  getAllMaterialRequests: vi.fn(),
  getConsumableList: vi.fn(),
  getConsumableMovements: vi.fn(),
  getFaultList: vi.fn(),
  getFaultLogs: vi.fn(),
  getLowStockConsumables: vi.fn(),
  getScrapList: vi.fn(),
  linkMaterialRequest: vi.fn(),
  repairFault: vi.fn(),
  stockInConsumable: vi.fn(),
  stockOutConsumable: vi.fn(),
  submitFault: vi.fn(),
  submitMaterialRequest: vi.fn(),
  triageFault: vi.fn(),
  updateConsumable: vi.fn(),
}))

vi.mock('@tanstack/vue-query', async () => {
  const actual = await vi.importActual<typeof import('@tanstack/vue-query')>('@tanstack/vue-query')
  return {
    ...actual,
    useQueryClient: () => ({ invalidateQueries: vi.fn() }),
    useQuery: (opts: { queryKey: unknown }) => {
      const rawKey = unref(opts.queryKey) as unknown[]
      const keyStr = Array.isArray(rawKey) ? rawKey.map((k) => (typeof k === 'string' ? k : '')).join(':') : ''
      if (keyStr.includes('faults')) {
        return {
          data: ref({
            records: [
              {
                id: 10,
                ticketNo: 'FLT-20261125-001',
                equipmentId: 6,
                equipmentName: 'HP服务器',
                labName: '计算机网络共享机房',
                reporterName: '李同学',
                severity: 'high',
                status: 'submitted',
                description: '阵列卡告警无法挂载磁盘',
                createdAt: '2026-11-25 10:00:00',
              },
            ],
            total: 1,
          }),
          isLoading: ref(false),
          isError: ref(false),
        }
      }
      return {
        data: ref({ records: [], total: 0 }),
        isLoading: ref(false),
        isError: ref(false),
      }
    },
    useMutation: () => ({
      mutate: vi.fn(),
      isPending: ref(false),
    }),
  }
})

vi.mock('naive-ui', () => ({
  NAlert: { name: 'NAlert', template: '<div><slot /></div>', props: ['type', 'showIcon'] },
  NButton: { name: 'NButton', template: '<button @click="$emit(\'click\')"><slot /></button>', props: ['type', 'size', 'loading', 'disabled'], emits: ['click'] },
  NDatePicker: { name: 'NDatePicker', template: '<input />', props: ['formattedValue', 'type'] },
  NForm: { name: 'NForm', template: '<form><slot /></form>', props: ['model', 'rules'] },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>', props: ['label', 'path'] },
  NIcon: { name: 'NIcon', template: '<i><slot /></i>', props: ['size'] },
  NInput: { name: 'NInput', template: '<input />', props: ['value', 'placeholder', 'clearable', 'type'] },
  NInputNumber: { name: 'NInputNumber', template: '<input type="number" />', props: ['value', 'min', 'max'] },
  NModal: { name: 'NModal', template: '<div v-if="show"><slot /><slot name="footer" /></div>', props: ['show', 'preset', 'title'] },
  NPagination: { name: 'NPagination', template: '<div />', props: ['page', 'pageCount'] },
  NResult: { name: 'NResult', template: '<div />', props: ['status', 'title', 'description'] },
  NSelect: { name: 'NSelect', template: '<select />', props: ['value', 'options', 'placeholder', 'clearable'] },
  NSpin: { name: 'NSpin', template: '<div><slot /></div>', props: ['show'] },
  NSwitch: { name: 'NSwitch', template: '<input type="checkbox" />', props: ['value'] },
  NTabPane: { name: 'NTabPane', template: '<div><slot /></div>', props: ['name', 'tab'] },
  NTabs: { name: 'NTabs', template: '<div><slot /></div>', props: ['value', 'type'] },
  NTag: { name: 'NTag', template: '<span><slot /></span>', props: ['type', 'size', 'bordered'] },
  useMessage: () => ({ success: vi.fn(), error: vi.fn(), warning: vi.fn() }),
  useDialog: () => ({ warning: vi.fn() }),
}))

describe('AdminMaintenanceView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('renders dedicated 故障报修 section cleanly', () => {
    const wrapper = mount(AdminMaintenanceView)
    expect(wrapper.text()).toContain('故障报修')
    expect(wrapper.text()).toContain('HP服务器')
    expect(wrapper.text()).toContain('待维修')
    expect(wrapper.text()).toContain('查看详情')
  })
})
