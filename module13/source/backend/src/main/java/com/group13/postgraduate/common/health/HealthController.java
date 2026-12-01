package com.group13.postgraduate.common.health;

import java.util.Map;

import com.group13.postgraduate.common.api.ApiResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    // 只检查后端是否能响应请求，数据库连接由后续步骤单独检查。
    @GetMapping("/api/health")
    public ApiResponse<Map<String, String>> health() {
        return ApiResponse.ok(Map.of("status", "UP"));
    }
}
