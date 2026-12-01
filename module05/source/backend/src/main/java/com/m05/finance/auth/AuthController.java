package com.m05.finance.auth;

import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 组内登录入口：仅用于本地开发、考核演示和自测。
 * 正式对外由 DBA 统一登录，组内 /login 页面与 /api/auth/login 不作为对外入口。
 */
@RestController
@Profile("!campus")
@RequestMapping("/api/auth")
public class AuthController {

    private final FinanceRepository repository;

    public AuthController(FinanceRepository repository) {
        this.repository = repository;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Dtos.LoginReq req, HttpServletRequest request) {
        if (req == null || req.username() == null || req.username().isBlank() || req.password() == null) {
            throw ApiException.bad("请输入账号和密码");
        }
        Dtos.User user = repository.authenticate(req.username().trim(), PasswordHasher.sha256(req.password()));
        if (user == null) {
            throw new ApiException(401, "账号或密码不正确");
        }
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(SessionCurrentUserService.SESSION_KEY, user.username());
        return Map.of("token", PasswordHasher.dummyToken(user.username()), "user", user);
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return Map.of("ok", true);
    }

}
