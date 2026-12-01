package com.group13.postgraduate.common.auth;

import com.group13.postgraduate.common.api.ApiResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfLogoutHandler;
import com.group13.postgraduate.common.auth.account.AccountStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

@RestController
public class IdentityController {
    private final CurrentUserService users;
    private final AccountStore accounts;
    private final MenuPolicy menus;
    private final AuthenticationManager authentication;
    private final SecurityContextRepository contexts;
    private final SessionAuthenticationStrategy sessions;
    private final CsrfTokenRepository csrfTokens;
    private final boolean demoSwitchEnabled;

    public IdentityController(CurrentUserService users, AccountStore accounts, MenuPolicy menus,
            AuthenticationManager authentication, SecurityContextRepository contexts,
            SessionAuthenticationStrategy sessions, CsrfTokenRepository csrfTokens, Environment environment,
            @Value("${scaffold.auth.demo-switch:false}") boolean demoSwitchEnabled) {
        this.users = users;
        this.accounts = accounts;
        this.menus = menus;
        this.authentication = authentication;
        this.contexts = contexts;
        this.sessions = sessions;
        this.csrfTokens = csrfTokens;
        this.demoSwitchEnabled = demoSwitchEnabled && !environment.acceptsProfiles(Profiles.of("campus"));
    }

    @GetMapping("/api/auth/me")
    public ApiResponse<SessionUserView> me() {
        return ApiResponse.ok(view(users.current()));
    }

    @PostMapping("/api/auth/login")
    public ApiResponse<SessionUserView> login(@Valid @RequestBody LoginRequest input,
            HttpServletRequest request, HttpServletResponse response) {
        var auth = authentication.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                input.username().strip(), input.password()));
        sessions.onAuthentication(auth, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return ApiResponse.ok(view((CurrentUser) auth.getPrincipal()));
    }

    @PostMapping("/api/auth/logout")
    public ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        new CsrfLogoutHandler(csrfTokens).logout(request, response, auth);
        var handler = new SecurityContextLogoutHandler();
        handler.setSecurityContextRepository(contexts);
        handler.logout(request, response, auth);
        return ApiResponse.ok(null);
    }

    private SessionUserView view(CurrentUser user) {
        var profile = accounts.findByUserId(user.userId()).map(a -> a.profile()).orElse(null);
        return SessionUserView.of(user, profile, menus, demoSwitchEnabled);
    }

    @GetMapping("/api/auth/csrf")
    public ApiResponse<CsrfDetails> csrf(CsrfToken token) {
        return ApiResponse.ok(new CsrfDetails(token.getHeaderName(), token.getToken()));
    }

    public record CsrfDetails(String headerName, String token) {}
}
