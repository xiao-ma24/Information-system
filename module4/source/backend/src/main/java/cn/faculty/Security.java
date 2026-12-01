package cn.faculty;

import static cn.faculty.Core.*;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class Security {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    UserDetailsService users(Core db) {
        return login -> {
            String employeeId = login.strip().toUpperCase(Locale.ROOT);
            if (!employeeId.matches("E[0-9]{9}")) throw new UsernameNotFoundException("Employee ID required");
            var rows = db.rows("SELECT user_id,pwd_hash,user_status FROM t_user WHERE user_id=? AND login_name=user_id", employeeId);
            if (rows.isEmpty() || rows.getFirst().get("pwd_hash") == null) throw new UsernameNotFoundException("Credentials required");
            var user = rows.getFirst();
            return User.withUsername(string(user, "user_id"))
                .password(string(user, "pwd_hash"))
                .disabled(!"00".equals(user.get("user_status")))
                .authorities("SESSION").build();
        };
    }

    @Bean
    SecurityFilterChain chain(HttpSecurity http, Core db, Clock clock, ObjectMapper json) throws Exception {
        var attempts = new LoginAttempts(clock);
        return http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/index.html", "/assets/**", "/favicon.svg", "/api/v1/health", "/api/v1/auth/csrf",
                    "/api/v1/auth/login", "/error").permitAll()
                .anyRequest().authenticated())
            .formLogin(form -> form.loginProcessingUrl("/api/v1/auth/login")
                .successHandler((request, response, authentication) -> {
                    String id = authentication.getName();
                    request.getSession().setAttribute("facultyAuthVersion",
                        integer(db.one("SELECT lock_version FROM t_user WHERE user_id=?", id), "lock_version"));
                    write(json, response, 200, Map.of("authenticated", true));
                })
                .failureHandler((request, response, error) ->
                    write(json, response, 401, Map.of("message", "账号或密码错误，或账号当前不可用。"))))
            .logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
                .deleteCookies("FACULTY_SESSION")
                .logoutSuccessHandler((request, response, auth) -> {
                    response.addHeader("Set-Cookie", "CAMPUS_SESSION=; Max-Age=0; Path=/; HttpOnly; SameSite=Lax");
                    response.setStatus(204);
                }))
            .requestCache(cache -> cache.disable())
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, error) ->
                    write(json, response, 401, Map.of("message", "请先登录。")))
                .accessDeniedHandler((request, response, error) ->
                    write(json, response, 403, Map.of("message", "操作未授权或会话校验已失效，请刷新后重试。"))))
            .addFilterBefore(new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
                        throws ServletException, IOException {
                    if (request.getMethod().equals("POST") && request.getServletPath().equals("/api/v1/auth/login")
                            && !attempts.allow(request.getRemoteAddr())) {
                        write(json, response, 429, Map.of("message", "登录尝试过于频繁，请稍后重试。"));
                        return;
                    }
                    next.doFilter(request, response);
                }
            }, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new OncePerRequestFilter() {
                private final List<String> resetPaths = List.of("/api/v1/auth/me", "/api/v1/auth/password");

                @Override
                protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
                        throws ServletException, IOException {
                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    String path = request.getServletPath();
                    if (auth != null && !(auth instanceof AnonymousAuthenticationToken) && path.startsWith("/api/v1/")
                            && !path.equals("/api/v1/health") && !path.equals("/api/v1/auth/csrf")) {
                        var account = db.one("SELECT user_status,role_code,lock_version FROM t_user WHERE user_id=?", auth.getName());
                        var session = request.getSession(false);
                        if (!"00".equals(account.get("user_status")) || session == null
                                || !java.util.Objects.equals(session.getAttribute("facultyAuthVersion"), integer(account, "lock_version"))) {
                            if (session != null) session.invalidate();
                            SecurityContextHolder.clearContext();
                            write(json, response, 401, Map.of("message", "账号状态已更新，请重新登录。"));
                            return;
                        }
                        if ("NEW".equals(account.get("role_code")) && !resetPaths.contains(path)) {
                            write(json, response, 403, Map.of("message", "请先修改临时密码。"));
                            return;
                        }
                    }
                    next.doFilter(request, response);
                }
            }, AnonymousAuthenticationFilter.class)
            .build();
    }

    private static void write(ObjectMapper json, HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        json.writeValue(response.getOutputStream(), body);
    }

    private static class LoginAttempts {
        private final Clock clock;
        private final Map<String, Window> windows = new ConcurrentHashMap<>();

        LoginAttempts(Clock clock) {
            this.clock = clock;
        }

        boolean allow(String address) {
            long now = clock.millis();
            if (windows.size() > 512) windows.entrySet().removeIf(entry -> now - entry.getValue().started() >= 60000);
            return windows.compute(address, (key, old) ->
                old == null || now - old.started() >= 60000 ? new Window(now, 1) : new Window(old.started(), old.count() + 1)
            ).count() <= 36;
        }

        private record Window(long started, int count) {}
    }
}

@RestController
@RequestMapping("/api/v1")
class SessionApi {
    private final Core db;
    private final PasswordEncoder passwords;
    private final org.springframework.boot.availability.ApplicationAvailability availability;

    SessionApi(Core db, PasswordEncoder passwords, org.springframework.boot.availability.ApplicationAvailability availability) {
        this.db = db;
        this.passwords = passwords;
        this.availability = availability;
    }

    @GetMapping("/health")
    Map<String, Object> health() {
        if (availability.getReadinessState() != org.springframework.boot.availability.ReadinessState.ACCEPTING_TRAFFIC) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
        db.count("SELECT 1");
        return Map.of("status", "UP", "mode", "DEMO");
    }

    @GetMapping("/auth/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "header", token.getHeaderName());
    }

    @GetMapping("/auth/me")
    Map<String, Object> me(Authentication auth) {
        var actor = auth.getName();
        var me = db.one("""
            SELECT e.emp_id, e.emp_name, e.org_id, o.org_name, e.post_type, u.role_code
            FROM t_user u JOIN t_employee e ON e.emp_id=u.user_id
            JOIN t_org o ON o.org_id=e.org_id WHERE u.user_id=?
            """, actor);
        me.put("roles", db.access(actor).roles());
        me.put("must_reset_password", "NEW".equals(me.remove("role_code")));
        return me;
    }

    record Change(String currentPassword, String password) {}

    @PostMapping("/auth/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @org.springframework.transaction.annotation.Transactional
    void password(Authentication auth, HttpServletRequest request, @RequestBody Change input) {
        require(input.currentPassword() != null && input.currentPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72,
            "请填写有效的当前密码。");
        require(input.password() != null && input.password().length() >= 12
            && input.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72, "新密码须至少 12 个字符且不超过 72 字节。");
        require(!input.password().equals(input.currentPassword()), "新密码须与当前密码不同。");
        String actor = auth.getName();
        var account = db.one("SELECT pwd_hash FROM t_user WHERE user_id=? FOR UPDATE", actor);
        require(passwords.matches(input.currentPassword(), string(account, "pwd_hash")), "当前密码无效。");
        db.sql.update("""
            UPDATE t_user SET pwd_hash=?,role_code=IF(role_code='NEW','EMP',role_code),lock_version=lock_version+1 WHERE user_id=?
            """, passwords.encode(input.password()), actor);
        db.audit(actor, "CHANGE_PASSWORD", "USER", actor, null);
        var session = request.getSession(false);
        if (session != null) session.invalidate();
    }
}

