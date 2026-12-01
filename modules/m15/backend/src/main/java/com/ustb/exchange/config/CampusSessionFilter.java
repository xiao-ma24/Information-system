package com.ustb.exchange.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Verify the campus session before a module API request reaches business code. */
@Component
public class CampusSessionFilter extends OncePerRequestFilter {
    private static final java.util.Set<String> MODULE_ROLES = java.util.Set.of(
            "STUDENT", "TEACHER", "M15_JIAOWU", "M15_APPROVER", "M15_ARCHIVIST", "M15_INTL");
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper json;
    private final URI verifyUrl;
    private final String secret;

    public CampusSessionFilter(ObjectMapper json,
            @Value("${campus.auth.verify-url:http://127.0.0.1:18080/api/auth/internal/verify}") String url,
            @Value("${campus.auth.internal-secret:}") String secret) {
        this.json = json;
        this.verifyUrl = URI.create(url);
        this.secret = secret;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        String path = req.getRequestURI();
        if (!path.startsWith("/api/v1/")) return true;
        if ("GET".equals(req.getMethod()) && "/api/v1/base/announcements".equals(path)) return true;
        return "POST".equals(req.getMethod()) &&
                ("/api/v1/exchange/applications".equals(path) || "/api/v1/intl/applications".equals(path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (secret.isBlank()) { res.sendError(503, "Campus auth secret is missing"); return; }
        String token = null;
        if (req.getCookies() != null) {
            for (Cookie c : req.getCookies()) if ("CAMPUS_SESSION".equals(c.getName())) token = c.getValue();
        }
        if (token == null || token.isBlank()) { res.sendError(401, "Campus session required"); return; }
        try {
            String body = json.writeValueAsString(java.util.Map.of("token", token));
            HttpRequest verify = HttpRequest.newBuilder(verifyUrl)
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Secret", secret)
                    .timeout(Duration.ofSeconds(4))
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> result = client.send(verify, HttpResponse.BodyHandlers.ofString());
            if (result.statusCode() != 200) { res.sendError(401, "Campus session invalid"); return; }
            JsonNode identity = json.readTree(result.body());
            if (!MODULE_ROLES.contains(identity.path("role").asText())) {
                res.sendError(403, "Module role required"); return;
            }
            req.setAttribute("campus.identity", identity);
            chain.doFilter(req, res);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            res.sendError(503, "Campus auth unavailable");
        } catch (Exception e) {
            res.sendError(503, "Campus auth unavailable");
        }
    }
}
