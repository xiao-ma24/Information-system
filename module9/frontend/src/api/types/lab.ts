import type { LabSoftware } from './software'

export type LabType = 'shared' | 'research' | 'teaching'
export type LabStatus = 'open' | 'closed' | 'maintenance'

export interface Lab {
  id: number
  labCode?: string
  assetRoomId?: string
  scheduleRoomId?: string
  orgId?: string
  name: string
  department?: string
  location: string
  building: string
  floor: number
  roomNumber: string
  manager: string
  managerId: number
  capacity: number
  openTime: string
  closeTime: string
  description?: string
  softwareFeatures?: string
  image?: string
  labType?: LabType
  status: LabStatus
  equipmentCount: number
  equipmentIds?: number[]
  softwareIds?: number[]
  softwareList?: LabSoftware[]
  createdAt: string
}

export interface LabCreateParams {
  labCode?: string
  assetRoomId?: string
  scheduleRoomId?: string
  orgId?: string
  name: string
  department?: string
  location: string
  building: string
  floor: number
  roomNumber: string
  managerId: number
  capacity: number
  openTime: string
  closeTime: string
  description?: string
  softwareFeatures?: string
  labType?: LabType
  status?: LabStatus
  softwareIds?: number[]
  equipmentIds?: number[]
}

export interface LabSearchQuery {
  labType?: LabType
  capacityMin?: number
  status?: LabStatus
  keyword?: string
  configKeyword?: string
  page: number
  size: number
}

export interface LabAvailability {
  available: boolean
  reasonCode: string
  reason: string
}

export interface LabClosure {
  id: number
  labId: number
  startAt: string
  endAt: string
  reason: string
  status: 'active' | 'cancelled'
  createdBy: number
  cancelledBy?: number
  cancelledAt?: string
  createdAt?: string
}

export interface LabClosureCreateParams {
  startAt: string
  endAt: string
  reason: string
}

export interface LabCalendarItem {
  type: 'reservation' | 'closure'
  sourceType?: string
  startAt: string
  endAt: string
}
