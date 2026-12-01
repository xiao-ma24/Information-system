package com.ustb.exchange.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import java.util.HashMap;
import java.util.Map;

/** Verify the campus session before a module API request reaches business code. */
@Component
public class CampusSessionFilter extends OncePerRequestFilter {
    private static final java.util.Set<String> MODULE_ROLES = java.util.Set.of(
            "STUDENT", "TEACHER", "M15_JIAOWU", "M15_APPROVER", "M15_ARCHIVIST", "M15_INTL");
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper json;
    private final URI verifyUrl;
    private final String secret;
    private final Map<String, String> roleMap;

    public CampusSessionFilter(ObjectMapper json,
            @Value("${campus.auth.verify-url:http://127.0.0.1:18080/api/auth/internal/verify}") String url,
            @Value("${campus.auth.internal-secret:}") String secret,
            @Value("${campus.auth.role-map:}") String roleMap) {
        this.json = json;
        this.verifyUrl = URI.create(url);
        this.secret = secret;
        this.roleMap = parseRoleMap(roleMap);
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
            if (!(identity instanceof ObjectNode original)) {
                res.sendError(503, "Campus auth response invalid"); return;
            }
            ObjectNode moduleIdentity = original.deepCopy();
            String campusRole = original.path("role").asText();
            if ("STAFF".equals(campusRole)) {
                String businessId = original.path("business_id").asText();
                String assignedRole = roleMap.getOrDefault(businessId,
                        roleMap.get(original.path("user_id").asText()));
                if (assignedRole != null) moduleIdentity.put("role", assignedRole);
            }
            String role = moduleIdentity.path("role").asText();
            if (!MODULE_ROLES.contains(role)) {
                res.sendError(403, "Module role required"); return;
            }
            String requiredRole = writeRole(req.getMethod(), req.getRequestURI());
            if (requiredRole != null && !requiredRole.equals(role)) {
                res.sendError(403, "Operation role required"); return;
            }
            req.setAttribute("campus.identity", moduleIdentity);
            chain.doFilter(req, res);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            res.sendError(503, "Campus auth unavailable");
        } catch (Exception e) {
            res.sendError(503, "Campus auth unavailable");
        }
    }

    private static Map<String, String> parseRoleMap(String raw) {
        Map<String, String> map = new HashMap<>();
        for (String entry : raw.split(",")) {
            if (entry.isBlank()) continue;
            int separator = entry.indexOf('=');
            if (separator <= 0 || separator == entry.length() - 1) {
                throw new IllegalArgumentException("Invalid M15 role assignment");
            }
            String account = entry.substring(0, separator).trim();
            String role = entry.substring(separator + 1).trim();
            if (account.isBlank() || !MODULE_ROLES.contains(role) || "STUDENT".equals(role)
                    || map.putIfAbsent(account, role) != null) {
                throw new IllegalArgumentException("Invalid M15 role assignment");
            }
        }
        return Map.copyOf(map);
    }

    private static String writeRole(String method, String path) {
        if ("GET".equals(method) || "HEAD".equals(method)) return null;
        if (path.startsWith("/api/v1/exchange/")) {
            if (path.matches(".*/applications/[^/]+/approve")) return "M15_APPROVER";
            if (path.startsWith("/api/v1/exchange/archives") || path.startsWith("/api/v1/exchange/dv-students")) return "M15_ARCHIVIST";
            return "M15_JIAOWU";
        }
        if (path.startsWith("/api/v1/intl/")) {
            if (path.matches(".*/hsk/[^/]+/approve") || path.matches(".*/annual-reviews/[^/]+/approve")
                    || path.matches(".*/applications/[^/]+/approve")) return "M15_APPROVER";
            if (path.equals("/api/v1/intl/hsk")) return "STUDENT";
            if (path.contains("/archives")) return "M15_ARCHIVIST";
            if (path.contains("/visas") || path.contains("/annual-reviews")) return "M15_INTL";
            return "M15_JIAOWU";
        }
        if (path.startsWith("/api/v1/abroad/")) {
            if (path.contains("/review")) return "M15_APPROVER";
            if (path.contains("/archives") || path.contains("/return-filings") || path.contains("/warnings/")) return "M15_ARCHIVIST";
            if (path.contains("/projects")) return "M15_JIAOWU";
            return "STUDENT";
        }
        if (path.startsWith("/api/v1/domestic/")) {
            if (path.contains("/approve")) return "M15_APPROVER";
            if (path.contains("/archives") || path.contains("/warnings/")) return "M15_ARCHIVIST";
            return "STUDENT";
        }
        if (path.startsWith("/api/v1/visit/")) {
            if (path.contains("/approve")) return "M15_APPROVER";
            if (path.contains("/filings") || path.contains("/archives") || path.contains("/warnings/")) return "M15_ARCHIVIST";
            if (path.contains("/csc-projects")) return "M15_JIAOWU";
            return "TEACHER";
        }
        if (path.startsWith("/api/v1/expert/")) return "M15_ARCHIVIST";
        return null;
    }
}
