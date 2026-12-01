package com.ustb.asset.common.auth;

import com.ustb.asset.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 认证接口
 * <p>
 * 登录、登出、查询当前用户、修改密码。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** 登录 */
    /** 登出 */
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "X-Token", required = false) String token) {
        authService.logout(token);
        return Result.success("已退出登录", null);
    }

    /** 当前登录用户 */
    @GetMapping("/me")
    public Result<LoginUserInfo> me() {
        return Result.success(LoginContext.get());
    }

    /** 修改密码 */
    @PostMapping("/change-password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        authService.changePassword(LoginContext.currentEmpId(),
                body.get("oldPassword"), body.get("newPassword"));
        return Result.success("密码修改成功", null);
    }

    /** 健康检查 */
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("system", "固定资产管理系统");
        m.put("status", "UP");
        return Result.success(m);
    }
}
