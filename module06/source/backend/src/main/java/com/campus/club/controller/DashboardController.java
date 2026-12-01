package com.campus.club.controller;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campus.club.common.ApiResponse;
import com.campus.club.service.DashboardService;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final DashboardService dashboardService;
    private final JdbcTemplate jdbc;

    public DashboardController(DashboardService dashboardService, JdbcTemplate jdbc) {
        this.dashboardService = dashboardService;
        this.jdbc = jdbc;
    }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(dashboardService.dashboard());
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        Integer value = jdbc.queryForObject("SELECT 1", Integer.class);
        return ApiResponse.ok(Map.of("status", "UP", "database", value));
    }

    @GetMapping("/notifications")
    public ApiResponse<List<Map<String, Object>>> notifications() {
        return ApiResponse.ok(List.of());
    }
}
