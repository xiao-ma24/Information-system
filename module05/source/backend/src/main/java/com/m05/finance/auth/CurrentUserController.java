package com.m05.finance.auth;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class CurrentUserController {
    private final AuthSupport auth;

    public CurrentUserController(AuthSupport auth) {
        this.auth = auth;
    }

    @GetMapping("/me")
    public Map<String, Object> me() {
        return Map.of("user", auth.require().toDto());
    }
}
