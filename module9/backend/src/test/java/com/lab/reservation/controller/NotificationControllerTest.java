package com.lab.reservation.controller;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.NotificationService;
import com.lab.reservation.vo.NotificationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("NotificationController integration tests")
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NotificationService notificationService;

    @MockBean
    private com.lab.reservation.service.NotificationSseService notificationSseService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setUp() {
        authenticateAs(USER_ID, "student01");
    }

    @org.junit.jupiter.api.AfterEach
    void clearContext() { SecurityContextHolder.clearContext(); }

    private void authenticateAs(Long userId, String username) {
        User user = new User();
        user.setId(userId);
        user.setUsername(username);
        user.setRole("student");
        user.setStatus("active");
        LoginUser loginUser = new LoginUser(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private NotificationVO createNotificationVO(Long id, String title, String type, boolean read) {
        NotificationVO vo = new NotificationVO();
        vo.setId(id);
        vo.setTitle(title);
        vo.setContent("Notification content for " + title);
        vo.setType(type);
        vo.setRead(read);
        vo.setReservationId(100L);
        vo.setCreatedAt(LocalDateTime.of(2026, 2, 24, 10, 0));
        return vo;
    }

    // ---- GET /notifications ----

    @Test
    @DisplayName("GET /notifications - returns paginated notification list")
    void getNotifications_success() throws Exception {
        NotificationVO vo1 = createNotificationVO(1L, "Approved", "review", true);
        NotificationVO vo2 = createNotificationVO(2L, "Submitted", "reservation", false);

        PageResult<NotificationVO> pageResult = new PageResult<>(
                Arrays.asList(vo1, vo2), 2, 1, 10, 1);

        when(notificationService.getNotifications(eq(USER_ID), eq(1), eq(10), isNull(), isNull()))
                .thenReturn(pageResult);

        mockMvc.perform(get("/notifications")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.records.length()").value(2))
                .andExpect(jsonPath("$.data.records[0].id").value(1))
                .andExpect(jsonPath("$.data.records[0].title").value("Approved"))
                .andExpect(jsonPath("$.data.records[0].type").value("review"))
                .andExpect(jsonPath("$.data.records[0].read").value(true))
                .andExpect(jsonPath("$.data.records[1].id").value(2))
                .andExpect(jsonPath("$.data.records[1].read").value(false));
    }

    @Test
    @DisplayName("GET /notifications - uses default pagination parameters")
    void getNotifications_defaultParams() throws Exception {
        PageResult<NotificationVO> pageResult = new PageResult<>(
                Collections.emptyList(), 0, 1, 10, 0);

        when(notificationService.getNotifications(eq(USER_ID), eq(1), eq(10), isNull(), isNull()))
                .thenReturn(pageResult);

        mockMvc.perform(get("/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.records.length()").value(0));
    }

    @Test
    @DisplayName("GET /notifications - custom page and size parameters")
    void getNotifications_customPagination() throws Exception {
        PageResult<NotificationVO> pageResult = new PageResult<>(
                Collections.emptyList(), 15, 2, 5, 3);

        when(notificationService.getNotifications(eq(USER_ID), eq(2), eq(5), isNull(), isNull()))
                .thenReturn(pageResult);

        mockMvc.perform(get("/notifications")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(15))
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.size").value(5))
                .andExpect(jsonPath("$.data.pages").value(3));
    }

    @Test
    @DisplayName("GET /notifications - passes type/read filters to service")
    void getNotifications_withFilters() throws Exception {
        PageResult<NotificationVO> pageResult = new PageResult<>(
                Collections.emptyList(), 0, 1, 10, 0);

        when(notificationService.getNotifications(eq(USER_ID), eq(1), eq(10), eq("review"), eq(false)))
                .thenReturn(pageResult);

        mockMvc.perform(get("/notifications")
                        .param("type", "review")
                        .param("read", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(notificationService).getNotifications(eq(USER_ID), eq(1), eq(10), eq("review"), eq(false));
    }

    @Test
    @DisplayName("GET /notifications - query is isolated by current authenticated user")
    void getNotifications_userIsolation() throws Exception {
        PageResult<NotificationVO> emptyPage = new PageResult<>(
                Collections.emptyList(), 0, 1, 10, 0);
        when(notificationService.getNotifications(eq(1L), eq(1), eq(10), isNull(), isNull())).thenReturn(emptyPage);
        when(notificationService.getNotifications(eq(2L), eq(1), eq(10), isNull(), isNull())).thenReturn(emptyPage);

        authenticateAs(1L, "student01");
        mockMvc.perform(get("/notifications"))
                .andExpect(status().isOk());

        authenticateAs(2L, "student02");
        mockMvc.perform(get("/notifications"))
                .andExpect(status().isOk());

        verify(notificationService).getNotifications(eq(1L), eq(1), eq(10), isNull(), isNull());
        verify(notificationService).getNotifications(eq(2L), eq(1), eq(10), isNull(), isNull());
    }

    // ---- GET /notifications/unread-count ----

    @Test
    @DisplayName("GET /notifications/unread-count - returns unread count")
    void getUnreadCount_success() throws Exception {
        when(notificationService.getUnreadCount(eq(USER_ID))).thenReturn(5L);

        mockMvc.perform(get("/notifications/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(5));
    }

    @Test
    @DisplayName("GET /notifications/unread-count - returns zero when no unread")
    void getUnreadCount_zero() throws Exception {
        when(notificationService.getUnreadCount(eq(USER_ID))).thenReturn(0L);

        mockMvc.perform(get("/notifications/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(0));
    }

    // ---- PUT /notifications/{id}/read ----

    @Test
    @DisplayName("PUT /notifications/{id}/read - marks single notification as read")
    void markAsRead_success() throws Exception {
        mockMvc.perform(put("/notifications/10/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(notificationService).markAsRead(eq(USER_ID), eq(10L));
    }

    // ---- PUT /notifications/read-all ----

    @Test
    @DisplayName("PUT /notifications/read-all - marks all notifications as read")
    void markAllAsRead_success() throws Exception {
        mockMvc.perform(put("/notifications/read-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(notificationService).markAllAsRead(eq(USER_ID));
    }

    @Test
    @DisplayName("PUT /notifications/read-all - operation is isolated by current authenticated user")
    void markAllAsRead_userIsolation() throws Exception {
        authenticateAs(1L, "student01");
        mockMvc.perform(put("/notifications/read-all"))
                .andExpect(status().isOk());

        authenticateAs(2L, "student02");
        mockMvc.perform(put("/notifications/read-all"))
                .andExpect(status().isOk());

        verify(notificationService).markAllAsRead(eq(1L));
        verify(notificationService).markAllAsRead(eq(2L));
    }
}
