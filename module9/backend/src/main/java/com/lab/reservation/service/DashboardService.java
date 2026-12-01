package com.lab.reservation.service;

import com.lab.reservation.vo.DashboardVO;

public interface DashboardService {

    /**
     * Get dashboard statistics for admin overview.
     */
    DashboardVO getStatistics();
}
