package com.lab.reservation.controller;

import com.lab.reservation.common.Result;
import com.lab.reservation.dto.AuthDTO;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.AuthService;
import com.lab.reservation.vo.LoginVO;
import com.lab.reservation.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.Map;

@Tag(name = "认证管理", description = "用户登录、注册、Token刷新、登出等认证相关接口")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "用户登录", description = "通过用户名和密码进行登录，返回 Access Token 和 Refresh Token")
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody @Valid AuthDTO.LoginRequest request) {
        return Result.success(authService.login(request));
    }

    @Operation(summary = "用户注册", description = "注册新用户账号后状态为待审核，需管理员审核通过后方可登录")
    @PostMapping("/register")
    public Result<Void> register(@RequestBody @Valid AuthDTO.RegisterRequest request) {
        authService.register(request);
        return Result.success();
    }

    @Operation(summary = "刷新Token", description = "使用 Refresh Token 获取新的 Access Token")
    @PostMapping("/refresh")
    public Result<Map<String, String>> refresh(@RequestBody @Valid AuthDTO.RefreshRequest request) {
        return Result.success(authService.refreshToken(request.getRefreshToken()));
    }

    @Operation(summary = "获取当前用户信息", description = "根据当前登录用户的 Token 获取用户详细信息")
    @GetMapping("/me")
    public Result<UserVO> me() {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(authService.getCurrentUser(userId));
    }

    @Operation(summary = "用户登出", description = "登出当前用户，使其 Token 失效")
    @PostMapping("/logout")
    public Result<Void> logout() {
        Long userId = SecurityUtil.getCurrentUserId();
        authService.logout(userId);
        return Result.success();
    }
}
