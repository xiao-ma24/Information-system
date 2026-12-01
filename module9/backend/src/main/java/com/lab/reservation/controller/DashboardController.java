package com.lab.reservation.controller;

import com.lab.reservation.common.Result;
import com.lab.reservation.service.DashboardService;
import com.lab.reservation.vo.DashboardVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "仪表盘", description = "管理员仪表盘统计数据接口")
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "获取仪表盘统计数据", description = "返回设备统计、预约统计、用户统计、近7天趋势等数据，需要 ADMIN 角色")
    @GetMapping("/statistics")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<DashboardVO> getStatistics() {
        return Result.success(dashboardService.getStatistics());
    }
}
