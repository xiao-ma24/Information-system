export type EquipmentStatus = 'available' | 'in-use' | 'maintenance' | 'scrapped'

export interface Equipment {
  id: number
  assetId?: string
  name: string
  model: string
  serialNumber: string
  category: string
  department?: string
  labId?: number | null
  labName?: string
  status: EquipmentStatus
  description?: string
  image?: string
  manufacturer?: string
  vendorContact?: string
  vendorPhone?: string
  purchaseDate?: string
  serviceLifeYears?: number
  replacementDueDate?: string
  daysUntilReplacement?: number
  replacementAlert?: boolean
  value?: number
  manualUrl?: string
  createdAt: string
}

export interface EquipmentCreateParams {
  name: string
  model: string
  serialNumber: string
  category: string
  department?: string
  labId?: number | null
  description?: string
  manufacturer?: string
  vendorContact?: string
  vendorPhone?: string
  purchaseDate?: string
  serviceLifeYears?: number
  value?: number
  status?: EquipmentStatus
}

export interface EquipmentQuery {
  keyword?: string
  category?: string
  labId?: number
  status?: EquipmentStatus
  page: number
  size: number
}

export interface EquipmentConfig {
  id?: number
  equipmentId: number
  os?: string
  software?: string
  spec?: string
  remark?: string
  updatedBy?: number
  createdAt?: string
  updatedAt?: string
}

export interface EquipmentConfigParams {
  os?: string
  software?: string
  spec?: string
  remark?: string
}

export interface EquipmentStateParams {
  status: 'maintenance' | 'available' | 'scrapped'
  reason: string
}
