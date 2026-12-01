package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.dto.NotificationSubscriptionDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.NotificationSubscriptionService;
import com.lab.reservation.vo.NotificationSubscriptionVO;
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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationSubscriptionController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("NotificationSubscriptionController integration tests")
class NotificationSubscriptionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private NotificationSubscriptionService notificationSubscriptionService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(USER_ID);
        user.setUsername("admin");
        user.setRole("admin");
        user.setStatus("active");
        LoginUser loginUser = new LoginUser(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /notification-subscriptions - returns current user subscriptions")
    void getSubscriptions_success() throws Exception {
        NotificationSubscriptionVO item1 = new NotificationSubscriptionVO();
        item1.setEventType("submit");
        item1.setEnabled(true);
        NotificationSubscriptionVO item2 = new NotificationSubscriptionVO();
        item2.setEventType("approve");
        item2.setEnabled(false);

        when(notificationSubscriptionService.getSubscriptions(eq(USER_ID)))
                .thenReturn(Arrays.asList(item1, item2));

        mockMvc.perform(get("/notification-subscriptions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].eventType").value("submit"))
                .andExpect(jsonPath("$.data[0].enabled").value(true))
                .andExpect(jsonPath("$.data[1].eventType").value("approve"))
                .andExpect(jsonPath("$.data[1].enabled").value(false));
    }

    @Test
    @DisplayName("PUT /notification-subscriptions - updates and returns subscriptions")
    void updateSubscriptions_success() throws Exception {
        NotificationSubscriptionDTO.Item update = new NotificationSubscriptionDTO.Item();
        update.setEventType("approve");
        update.setEnabled(true);
        List<NotificationSubscriptionDTO.Item> payload = Collections.singletonList(update);

        NotificationSubscriptionVO responseItem = new NotificationSubscriptionVO();
        responseItem.setEventType("approve");
        responseItem.setEnabled(true);

        when(notificationSubscriptionService.updateSubscriptions(eq(USER_ID), eq(payload)))
                .thenReturn(Collections.singletonList(responseItem));

        mockMvc.perform(put("/notification-subscriptions")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].eventType").value("approve"))
                .andExpect(jsonPath("$.data[0].enabled").value(true));

        verify(notificationSubscriptionService).updateSubscriptions(eq(USER_ID), eq(payload));
    }
}
