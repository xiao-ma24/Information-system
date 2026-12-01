package com.campus.club.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campus.club.common.ApiResponse;
import com.campus.club.service.HobbyService;

@RestController
@RequestMapping("/api/hobbies")
public class HobbyController {

    private final HobbyService hobbyService;

    public HobbyController(HobbyService hobbyService) {
        this.hobbyService = hobbyService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> profile() {
        return ApiResponse.ok(hobbyService.profile());
    }

    @PutMapping
    public ApiResponse<Map<String, Object>> save(
            @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(hobbyService.save(body));
    }
}
