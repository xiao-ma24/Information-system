package com.ustb.logistics.module.auth;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("standalone")
@RequestMapping("/api/auth")
class StandaloneAuthController {
    private static final String DEMO_PASSWORD = "123456";

    private final PersonIdentityService identities;
    private final SessionCurrentUserService session;

    StandaloneAuthController(PersonIdentityService identities, SessionCurrentUserService session) {
        this.identities = identities;
        this.session = session;
    }

    @PostMapping("/login")
    public ApiResult<CurrentUser> login(@RequestBody LoginRequest request) {
        if (request.personCode() == null || request.personCode().isBlank()) {
            throw new BizException("请输入工号或学号");
        }
        if (!DEMO_PASSWORD.equals(request.password())) {
            throw new BizException(401, "工号或密码错误");
        }

        CurrentUser user = identities.findActive(request.personCode().trim());
        if (user == null) {
            throw new BizException(401, "工号或密码错误");
        }
        session.login(user);
        return ApiResult.ok(user);
    }

    @PostMapping("/logout")
    public ApiResult<Void> logout() {
        session.logout();
        return ApiResult.ok();
    }

    record LoginRequest(String personCode, String password) {}
}
