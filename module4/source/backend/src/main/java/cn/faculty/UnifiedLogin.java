package cn.faculty;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * DBA 统一登录适配：浏览器已有统一登录 Cookie 时，自动映射成本组工号会话。
 *
 * <p>只做“认证主体”映射：把统一身份的工号写入 Spring Security。
 * 角色、机构范围、审批限制仍由本组 t_user_scope 与 Core.access 计算，不受统一登录影响。</p>
 *
 * <p>开关与参数（默认关闭）：</p>
 * <pre>
 * FACULTY_SSO_ENABLED=true
 * FACULTY_SSO_URL=http://127.0.0.1:18080
 * FACULTY_SSO_SECRET=与认证服务一致的内部密钥
 * FACULTY_SSO_COOKIE=CAMPUS_SESSION
 * </pre>
 */
@Component
@ConditionalOnProperty(name = "faculty.sso.enabled", havingValue = "true")
class UnifiedLogin extends OncePerRequestFilter implements Ordered {

    private static final String VERSION_ATTRIBUTE = "facultyAuthVersion";

    private final Core db;
    private final ObjectMapper json;
    private final String endpoint;
    private final String secret;
    private final String cookieName;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final HttpSessionSecurityContextRepository contexts = new HttpSessionSecurityContextRepository();
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    UnifiedLogin(Core db, ObjectMapper json,
                 @Value("${faculty.sso.service-url:http://127.0.0.1:18080}") String serviceUrl,
                 @Value("${faculty.sso.internal-secret:${FACULTY_SSO_SECRET:}}") String secret,
                 @Value("${faculty.sso.cookie-name:CAMPUS_SESSION}") String cookieName) {
        this.db = db;
        this.json = json;
        this.endpoint = serviceUrl.replaceAll("/+$", "") + "/api/auth/internal/verify";
        this.secret = secret;
        this.cookieName = cookieName;
        System.out.println("[UnifiedLogin] enabled, endpoint=" + endpoint + ", cookie=" + cookieName);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/")
                || path.startsWith("/api/v1/auth/login")
                || path.startsWith("/api/v1/auth/logout")
                || path.startsWith("/api/v1/auth/csrf")
                || path.equals("/api/v1/health")) {
            chain.doFilter(request, response);
            return;
        }

        var current = SecurityContextHolder.getContext().getAuthentication();
        if (current != null && current.isAuthenticated()) {
            chain.doFilter(request, response);
            return;
        }

        String token = cookieValue(request, cookieName);
        if (token == null) {
            chain.doFilter(request, response);
            return;
        }

        String employeeId = null;
        boolean tokenRejected = false;
        try {
            employeeId = verify(token);
            tokenRejected = employeeId == null;
        } catch (Exception e) {
            // 认证服务不可用时不销毁本组会话，保留组内登录回退
            System.out.println("[UnifiedLogin] verify unavailable: " + e.getClass().getSimpleName());
        }
        if (employeeId == null) {
            if (tokenRejected && request.getSession(false) != null) {
                // 统一会话已失效：同步销毁本组会话，避免旧会话继续可用
                try {
                    request.getSession(false).invalidate();
                } catch (IllegalStateException ignored) {
                }
                SecurityContextHolder.clearContext();
            }
            chain.doFilter(request, response);
            return;
        }

        var rows = db.rows("SELECT user_id,user_status,lock_version FROM t_user WHERE user_id=? AND login_name=user_id", employeeId);
        if (rows.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }
        var user = rows.getFirst();
        if (!"00".equals(String.valueOf(user.get("user_status")))) {
            chain.doFilter(request, response);
            return;
        }

        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                employeeId, null, List.of(new SimpleGrantedAuthority("SESSION")));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        // 统一身份优先：存在旧本组会话时轮换会话号，避免会话固定
        if (request.getSession(false) != null) {
            try {
                request.changeSessionId();
            } catch (IllegalStateException ignored) {
            }
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(VERSION_ATTRIBUTE, user.get("lock_version"));
        contexts.saveContext(context, request, response);

        chain.doFilter(request, response);
    }

    private String cookieValue(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String verify(String token) throws Exception {
        long now = System.currentTimeMillis();
        var hit = cache.get(token);
        if (hit != null && hit.expires() > now) {
            return hit.employeeId();
        }
        String body = json.writeValueAsString(Map.of("token", token));
        var request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(3))
                .header("Content-Type", "application/json")
                .header("X-Internal-Secret", secret)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            System.out.println("[UnifiedLogin] verify http=" + response.statusCode());
            return null;
        }
        JsonNode node = json.readTree(response.body());
        String employeeId = node.path("user_id").asText("").strip().toUpperCase();
        if (!employeeId.matches("E[0-9]{9}")) {
            return null;
        }
        if (cache.size() > 2000) {
            cache.clear();
        }
        cache.put(token, new Cached(employeeId, now + 5000));
        return employeeId;
    }

    private record Cached(String employeeId, long expires) {
    }
}
