package com.campus.club.controller;

import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campus.club.common.ApiResponse;
import com.campus.club.service.DemoResetService;

@RestController
@Profile("standalone")
@RequestMapping("/api/demo")
public class DemoController {

    private final DemoResetService demoResetService;

    public DemoController(DemoResetService demoResetService) {
        this.demoResetService = demoResetService;
    }

    @PostMapping("/reset")
    public ApiResponse<Map<String, Object>> reset() {
        demoResetService.reset();
        return ApiResponse.ok(Map.of("success", true));
    }
}
