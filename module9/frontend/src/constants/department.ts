export const DEPARTMENT_OPTIONS = [
  { label: '计算机与通信工程学院', value: '计算机与通信工程学院' },
  { label: '数理学院', value: '数理学院' },
  { label: '材料科学与工程学院', value: '材料科学与工程学院' },
  { label: '机械工程学院', value: '机械工程学院' },
  { label: '化学与生物工程学院', value: '化学与生物工程学院' },
] as const

export const EQUIPMENT_CATEGORY_CODE_MAP: Record<string, string> = {
  optical: 'OPT',
  光学仪器: 'OPT',
  electronic: 'ELE',
  电子设备: 'ELE',
  chemical: 'CHM',
  化学仪器: 'CHM',
  mechanical: 'MCH',
  机械设备: 'MCH',
  computing: 'CMP',
  计算设备: 'CMP',
  other: 'OTH',
  其他: 'OTH',
}

export const DEPARTMENT_CODE_MAP: Record<string, string> = {
  计算机与通信工程学院: 'CS',
  数理学院: 'PHY',
  材料科学与工程学院: 'MAT',
  机械工程学院: 'ME',
  化学与生物工程学院: 'CHM',
  经济管理学院: 'FIN',
}

export function buildLabCode(department: string | null | undefined, roomNumber: string | null | undefined): string {
  const deptCode = (department && DEPARTMENT_CODE_MAP[department.trim()]) || 'GEN'
  const room = (roomNumber || '101').trim().replace(/[^a-zA-Z0-9]/g, '').toUpperCase() || '101'
  return `LAB-${deptCode}-${room}`
}

export function buildEquipmentSerialNumber(category: string | null | undefined, year: number, seq: number): string {
  const code = (category && EQUIPMENT_CATEGORY_CODE_MAP[category]) || 'OTH'
  const y = Number.isFinite(year) && year >= 2000 ? year : new Date().getFullYear()
  return `SN-${code}-${y}-${String(Math.max(1, seq)).padStart(3, '0')}`
}
