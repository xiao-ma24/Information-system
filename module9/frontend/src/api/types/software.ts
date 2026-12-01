export type SoftwareUpdateStatus = 'normal' | 'due_soon' | 'overdue'

export interface DeployedLabItem {
  id: number
  name: string
  location: string
  labType?: string
}

export interface LabSoftware {
  id: number
  name: string
  version: string
  category: string
  features?: string
  publisher: string
  vendorContact?: string
  vendorPhone?: string
  licenseType?: string
  lastUpdatedDate?: string
  nextUpdateDate?: string
  status: SoftwareUpdateStatus
  daysUntilUpdate?: number
  updateAlert?: boolean
  remark?: string
  createdAt?: string
  updatedAt?: string
  labIds?: number[]
  deployedLabs?: DeployedLabItem[]
}

export interface SoftwareCreateParams {
  name: string
  version: string
  category?: string
  features?: string
  publisher?: string
  vendorContact?: string
  vendorPhone?: string
  licenseType?: string
  lastUpdatedDate?: string | null
  nextUpdateDate?: string | null
  remark?: string
  labIds?: number[]
}

export interface SoftwareCompleteUpdateParams {
  version: string
  nextUpdateDate?: string | null
  remark?: string
}
