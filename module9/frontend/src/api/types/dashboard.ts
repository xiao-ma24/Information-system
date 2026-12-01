export interface TrendItem {
  date: string
  count: number
}

export interface CategoryItem {
  category: string
  count: number
}

export interface DashboardStatistics {
  totalEquipment: number
  availableEquipment: number
  todayReservations: number
  totalReservations: number
  pendingReviews: number
  totalUsers: number
  reservationTrend: TrendItem[]
  equipmentByCategory: CategoryItem[]
  equipmentByStatus: Record<string, number>
}
