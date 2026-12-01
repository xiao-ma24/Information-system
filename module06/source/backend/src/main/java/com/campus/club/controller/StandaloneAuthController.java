package com.campus.club.controller;

import com.campus.club.auth.UserService;
import com.campus.club.common.ApiResponse;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("standalone")
@RequestMapping("/api/auth")
class StandaloneAuthController {
    private final UserService userService;

    StandaloneAuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/select")
    public ApiResponse<Map<String, Object>> select(@RequestBody Map<String, Object> body) {
        String studentId = String.valueOf(body.getOrDefault("student_id", "")).trim();
        return ApiResponse.ok(userService.select(studentId));
    }
}
