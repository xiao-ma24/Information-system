package com.lab.reservation.controller;

import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.config.SecurityConfig;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.JwtUtil;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.NotificationService;
import com.lab.reservation.vo.NotificationVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security integration tests for NotificationController.
 * Unlike NotificationControllerTest which disables filters (addFilters=false),
 * these tests exercise the full Spring Security filter chain including
 * JwtAuthenticationFilter, SecurityConfig authentication entry point,
 * and user status validation.
 */
@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@DisplayName("NotificationController security integration tests")
class NotificationSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NotificationService notificationService;

    @MockBean
    private com.lab.reservation.service.NotificationSseService notificationSseService;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private UserDetailsService userDetailsService;

    private static final String VALID_TOKEN = "valid.jwt.token";
    private static final String INVALID_TOKEN = "invalid.jwt.token";

    private LoginUser buildLoginUser(String username, String role, String status) {
        User user = new User();
        user.setId(1L);
        user.setUsername(username);
        user.setRole(role);
        user.setStatus(status);
        return new LoginUser(user);
    }

    // ---- No Token: 401 ----

    @Test
    @DisplayName("GET /notifications without token returns 401")
    void noToken_returns401() throws Exception {
        mockMvc.perform(get("/notifications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("GET /notifications/unread-count without token returns 401")
    void noToken_unreadCount_returns401() throws Exception {
        mockMvc.perform(get("/notifications/unread-count"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    // ---- Invalid Token: 401 ----

    @Test
    @DisplayName("GET /notifications with invalid token returns 401")
    void invalidToken_returns401() throws Exception {
        when(jwtUtil.validateToken(INVALID_TOKEN)).thenThrow(new RuntimeException("bad token"));

        mockMvc.perform(get("/notifications")
                        .header("Authorization", "Bearer " + INVALID_TOKEN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("GET /notifications with expired token returns 401")
    void expiredToken_returns401() throws Exception {
        when(jwtUtil.validateToken("expired.token")).thenReturn(false);

        mockMvc.perform(get("/notifications")
                        .header("Authorization", "Bearer expired.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    // ---- Valid Token, Pending User: 403 with error code 1005 ----

    @Test
    @DisplayName("GET /notifications with valid token but pending user returns 403 with code 1005")
    void validToken_pendingUser_returns403WithCode1005() throws Exception {
        when(jwtUtil.validateToken(VALID_TOKEN)).thenReturn(true);
        when(jwtUtil.getTokenType(VALID_TOKEN)).thenReturn("access");
        when(jwtUtil.getUsernameFromToken(VALID_TOKEN)).thenReturn("pending_user");

        LoginUser pendingUser = buildLoginUser("pending_user", "student", "pending");
        when(userDetailsService.loadUserByUsername("pending_user")).thenReturn(pendingUser);

        mockMvc.perform(get("/notifications")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.USER_PENDING_APPROVAL.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.USER_PENDING_APPROVAL.getMessage()));
    }

    // ---- Valid Token, Disabled User: 403 with code 1002 ----

    @Test
    @DisplayName("GET /notifications with valid token but disabled user returns 403 with code 1002")
    void validToken_disabledUser_returns403WithCode1002() throws Exception {
        when(jwtUtil.validateToken(VALID_TOKEN)).thenReturn(true);
        when(jwtUtil.getTokenType(VALID_TOKEN)).thenReturn("access");
        when(jwtUtil.getUsernameFromToken(VALID_TOKEN)).thenReturn("disabled_user");

        LoginUser disabledUser = buildLoginUser("disabled_user", "student", "disabled");
        when(userDetailsService.loadUserByUsername("disabled_user")).thenReturn(disabledUser);

        mockMvc.perform(get("/notifications")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.USER_DISABLED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.USER_DISABLED.getMessage()));
    }

    // ---- Valid Token, Active User: 200 ----

    @Test
    @DisplayName("GET /notifications with valid token and active user returns 200")
    void validToken_activeUser_returns200() throws Exception {
        when(jwtUtil.validateToken(VALID_TOKEN)).thenReturn(true);
        when(jwtUtil.getTokenType(VALID_TOKEN)).thenReturn("access");
        when(jwtUtil.getUsernameFromToken(VALID_TOKEN)).thenReturn("student01");

        LoginUser activeUser = buildLoginUser("student01", "student", "active");
        when(userDetailsService.loadUserByUsername("student01")).thenReturn(activeUser);

        NotificationVO vo = new NotificationVO();
        vo.setId(1L);
        vo.setTitle("Test notification");
        vo.setContent("Content");
        vo.setType("reservation");
        vo.setRead(false);
        vo.setCreatedAt(LocalDateTime.of(2026, 2, 25, 10, 0));

        PageResult<NotificationVO> pageResult = new PageResult<>(
                Collections.singletonList(vo), 1, 1, 10, 1);

        when(notificationService.getNotifications(eq(1L), eq(1), eq(10), isNull(), isNull()))
                .thenReturn(pageResult);

        mockMvc.perform(get("/notifications")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].title").value("Test notification"));
    }

    @Test
    @DisplayName("GET /notifications/unread-count with valid token and active user returns 200")
    void validToken_activeUser_unreadCount_returns200() throws Exception {
        when(jwtUtil.validateToken(VALID_TOKEN)).thenReturn(true);
        when(jwtUtil.getTokenType(VALID_TOKEN)).thenReturn("access");
        when(jwtUtil.getUsernameFromToken(VALID_TOKEN)).thenReturn("student01");

        LoginUser activeUser = buildLoginUser("student01", "student", "active");
        when(userDetailsService.loadUserByUsername("student01")).thenReturn(activeUser);

        when(notificationService.getUnreadCount(eq(1L))).thenReturn(3L);

        mockMvc.perform(get("/notifications/unread-count")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(3));
    }

    // ---- Refresh Token should not grant access ----

    @Test
    @DisplayName("GET /notifications with refresh token (not access token) returns 401")
    void refreshToken_returns401() throws Exception {
        when(jwtUtil.validateToken(VALID_TOKEN)).thenReturn(true);
        when(jwtUtil.getTokenType(VALID_TOKEN)).thenReturn("refresh");

        mockMvc.perform(get("/notifications")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }
}
