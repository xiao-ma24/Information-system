package com.lab.reservation.config;

import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.security.JwtUtil;
import com.lab.reservation.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class NotificationWebSocketInterceptor implements HandshakeInterceptor {

    public static final String ATTR_USER_ID = "userId";

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {
        try {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof LoginUser) {
                LoginUser user = (LoginUser) authentication.getPrincipal();
                attributes.put(ATTR_USER_ID, user.getUser().getId());
                return true;
            }
            String token = extractToken(request);
            if (token == null || token.isBlank()) return false;
            if (!jwtUtil.validateToken(token)) return false;
            if (!"access".equals(jwtUtil.getTokenType(token))) return false;
            Long userId = jwtUtil.getUserIdFromToken(token);
            if (userId == null) return false;
            User user = userMapper.selectById(userId);
            if (user == null || !"active".equals(user.getStatus())) return false;
            attributes.put(ATTR_USER_ID, userId);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception
    ) {
        // no-op
    }

    private String extractToken(ServerHttpRequest request) {
        MultiValueMap<String, String> params =
                UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
        return params.getFirst("token");
    }
}
