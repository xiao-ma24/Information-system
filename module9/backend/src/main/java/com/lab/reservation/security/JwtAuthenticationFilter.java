package com.lab.reservation.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;
    private final RestTemplate portalClient = new RestTemplateBuilder()
            .setConnectTimeout(Duration.ofSeconds(2)).setReadTimeout(Duration.ofSeconds(4)).build();

    @Value("${campus.auth.url:}")
    private String portalUrl;

    @Value("${campus.auth.secret:}")
    private String portalSecret;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (StringUtils.hasText(portalUrl)) {
            if (authenticatePortal(request, response)) filterChain.doFilter(request, response);
            return;
        }
        String token = resolveToken(request);

        if (token != null) {
            try {
                if (jwtUtil.validateToken(token)) {
                    String tokenType = jwtUtil.getTokenType(token);
                    if (!"access".equals(tokenType)) {
                        filterChain.doFilter(request, response);
                        return;
                    }

                    String username = jwtUtil.getUsernameFromToken(token);
                    UserDetails userDetails = userDetailsService.loadUserByUsername(username);

                    if (!userDetails.isEnabled()) {
                        sendNonActiveError(response, userDetails);
                        return;
                    }

                    setAuthentication(request, userDetails);
                }
            } catch (Exception e) {
                // Token invalid or expired, continue without authentication
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean authenticatePortal(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getServletPath();
        if (path.equals("/auth/login") || path.equals("/auth/register") || path.equals("/auth/refresh")) {
            sendError(response, 403, "请通过统一门户登录");
            return false;
        }
        if ("OPTIONS".equals(request.getMethod()) || path.startsWith("/uploads/")) return true;
        String method = request.getMethod();
        if (!"GET".equals(method) && !"HEAD".equals(method)
                && !"1".equals(request.getHeader("X-Lab-Request"))) {
            sendError(response, 403, "实验室操作需从门户页面发起");
            return false;
        }
        String token = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("CAMPUS_SESSION".equals(cookie.getName())) {
                    token = cookie.getValue();
                    break;
                }
            }
        }
        if (!StringUtils.hasText(token)) {
            sendResponse(response, 401, 401, "请先登录统一门户");
            return false;
        }
        if (!StringUtils.hasText(portalSecret)) {
            sendResponse(response, 503, 503, "统一认证未配置");
            return false;
        }
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Internal-Secret", portalSecret);
        PortalIdentity identity;
        try {
            identity = portalClient.postForObject(portalUrl + "/api/auth/internal/verify",
                    new HttpEntity<>(Map.of("token", token), headers), PortalIdentity.class);
        } catch (HttpClientErrorException.Unauthorized e) {
            sendResponse(response, 401, 401, "统一登录已失效");
            return false;
        } catch (RestClientException e) {
            sendResponse(response, 503, 503, "统一认证服务暂不可用");
            return false;
        }
        if (identity == null || !StringUtils.hasText(identity.user_id())) {
            sendResponse(response, 503, 503, "统一认证返回异常");
            return false;
        }
        try {
            UserDetails user = userDetailsService.loadUserByUsername(identity.user_id());
            if (!user.isEnabled()) {
                sendNonActiveError(response, user);
                return false;
            }
            setAuthentication(request, user);
            return true;
        } catch (UsernameNotFoundException e) {
            sendError(response, 403, "该门户账号尚未分配实验室系统身份");
            return false;
        }
    }

    private record PortalIdentity(String user_id) {}

    private void setAuthentication(HttpServletRequest request, UserDetails user) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private String resolveToken(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (StringUtils.hasText(bearer) && bearer.startsWith("Bearer ")) {
            return bearer.substring(7);
        }
        // SSE/EventSource and browser WS handshake cannot reliably carry Authorization headers.
        // Allow token via query param for notification realtime endpoints.
        String requestUri = request.getRequestURI();
        if (requestUri.endsWith("/notifications/stream") || requestUri.endsWith("/notifications/ws")) {
            String queryToken = request.getParameter("token");
            if (StringUtils.hasText(queryToken)) {
                return queryToken;
            }
        }
        return null;
    }

    private void sendError(HttpServletResponse response, int code, String message) throws IOException {
        sendResponse(response, HttpServletResponse.SC_FORBIDDEN, code, message);
    }

    private void sendResponse(HttpServletResponse response, int status, int code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(code, message)));
    }

    private void sendNonActiveError(HttpServletResponse response, UserDetails userDetails) throws IOException {
        if (userDetails instanceof LoginUser) {
            String status = ((LoginUser) userDetails).getUser().getStatus();
            if ("pending".equals(status)) {
                sendError(response, ErrorCode.USER_PENDING_APPROVAL.getCode(),
                        ErrorCode.USER_PENDING_APPROVAL.getMessage());
                return;
            }
        }
        sendError(response, ErrorCode.USER_DISABLED.getCode(), ErrorCode.USER_DISABLED.getMessage());
    }
}
