import { defineStore } from 'pinia'
import { ref } from 'vue'
import { ROLE_ADMIN, ROLE_STUDENT, ROLE_TEACHER } from '@/constants/roles'

interface DictItem {
  label: string
  value: string | number
}

type DictMap = Record<string, DictItem[]>

export const useDictStore = defineStore('dict', () => {
  const dicts = ref<DictMap>({
    equipmentCategory: [
      { label: '光学仪器', value: 'optical' },
      { label: '电子设备', value: 'electronic' },
      { label: '化学仪器', value: 'chemical' },
      { label: '机械设备', value: 'mechanical' },
      { label: '计算设备', value: 'computing' },
      { label: '其他', value: 'other' },
    ],
    equipmentStatus: [
      { label: '可用', value: 'available' },
      { label: '使用中', value: 'in-use' },
      { label: '维修中', value: 'maintenance' },
      { label: '已报废', value: 'scrapped' },
    ],
    reservationStatus: [
      { label: '待审核', value: 'pending' },
      { label: '已通过', value: 'approved' },
      { label: '已拒绝', value: 'rejected' },
      { label: '已取消', value: 'cancelled' },
      { label: '已完成', value: 'completed' },
      { label: '使用中', value: 'in-use' },
    ],
    userRole: [
      { label: '管理员', value: ROLE_ADMIN },
      { label: '教师', value: ROLE_TEACHER },
      { label: '学生', value: ROLE_STUDENT },
    ],
  })

  function getDict(key: string): DictItem[] {
    return dicts.value[key] ?? []
  }

  function getDictLabel(key: string, value: string | number): string {
    const items = dicts.value[key]
    if (!items) return String(value)
    const item = items.find((i) => i.value === value)
    return item?.label ?? String(value)
  }

  return { dicts, getDict, getDictLabel }
})
