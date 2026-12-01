package com.campus.clinic.web;

import com.campus.clinic.common.ApiResponse;
import com.campus.clinic.service.AuthService;
import com.campus.clinic.service.PortalService;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("!campus")
@RequestMapping("/api/portal")
public class NativePortalAuthController {
    private final AuthService auth;
    private final PortalService portal;

    public NativePortalAuthController(AuthService auth, PortalService portal) {
        this.auth = auth;
        this.portal = portal;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(portal.login(body));
    }

    @PostMapping("/signup")
    public Map<String, Object> signup(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(portal.signup(body));
    }

    @PostMapping("/recovery")
    public Map<String, Object> recovery(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(portal.recovery(body));
    }

    @PostMapping("/reset")
    public Map<String, Object> reset(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(portal.reset(body));
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(@RequestHeader(value = "Authorization", required = false) String header) {
        return ApiResponse.ok(portal.logout(auth.bearer(header)));
    }
}
