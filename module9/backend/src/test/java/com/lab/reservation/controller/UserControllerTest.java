package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.CreditService;
import com.lab.reservation.service.UserService;
import com.lab.reservation.vo.CreditRecordVO;
import com.lab.reservation.vo.UserStatsVO;
import com.lab.reservation.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("UserController tests")
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @MockBean
    private CreditService creditService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private LoginUser loginUser;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setUsername("admin");
        user.setRole("admin");
        user.setStatus("active");
        loginUser = new LoginUser(user);

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /users - 200 with pagination")
    void getUserList_success() throws Exception {
        UserVO vo = new UserVO();
        vo.setId(1L);
        vo.setUsername("testuser");
        PageResult<UserVO> pageResult = new PageResult<>(Collections.singletonList(vo), 1, 1, 10, 1);

        when(userService.getUserList(1, 10, null, null)).thenReturn(pageResult);

        mockMvc.perform(get("/users")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].username").value("testuser"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("GET /users - with keyword and role filters")
    void getUserList_withFilters() throws Exception {
        PageResult<UserVO> pageResult = new PageResult<>(Collections.emptyList(), 0, 1, 10, 0);
        when(userService.getUserList(1, 10, "test", "student")).thenReturn(pageResult);

        mockMvc.perform(get("/users")
                        .param("keyword", "test")
                        .param("role", "student"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("GET /users/my-stats - 200")
    void getMyStats_success() throws Exception {
        UserStatsVO stats = new UserStatsVO();
        stats.setTotalReservations(10);
        stats.setPendingReservations(2);
        stats.setApprovedReservations(3);
        stats.setCompletedReservations(4);
        stats.setRejectedReservations(1);
        stats.setRegisteredDays(30);

        when(userService.getUserStats(1L)).thenReturn(stats);

        mockMvc.perform(get("/users/my-stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalReservations").value(10))
                .andExpect(jsonPath("$.data.completedReservations").value(4))
                .andExpect(jsonPath("$.data.registeredDays").value(30));
    }

    @Test
    @DisplayName("GET /users/{id} - 200")
    void getUser_success() throws Exception {
        UserVO vo = new UserVO();
        vo.setId(1L);
        vo.setUsername("testuser");
        when(userService.getUser(1L)).thenReturn(vo);

        mockMvc.perform(get("/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("testuser"));
    }

    @Test
    @DisplayName("PUT /users/{id} - 200")
    void updateUser_success() throws Exception {
        UserVO params = new UserVO();
        params.setRealName("Updated Name");

        UserVO result = new UserVO();
        result.setId(1L);
        result.setRealName("Updated Name");
        when(userService.updateUser(eq(1L), any(UserVO.class))).thenReturn(result);

        mockMvc.perform(put("/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(params)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.realName").value("Updated Name"));
    }

    @Test
    @DisplayName("PUT /users/profile - 200")
    void updateProfile_success() throws Exception {
        Map<String, String> body = new HashMap<>();
        body.put("realName", "New Name");
        body.put("email", "new@example.com");
        body.put("phone", "13900139000");

        UserVO result = new UserVO();
        result.setId(1L);
        result.setRealName("New Name");
        when(userService.updateProfile(1L, "New Name", "new@example.com", "13900139000")).thenReturn(result);

        mockMvc.perform(put("/users/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.realName").value("New Name"));
    }

    @Test
    @DisplayName("PUT /users/password - 200")
    void changePassword_success() throws Exception {
        Map<String, String> body = new HashMap<>();
        body.put("oldPassword", "old123");
        body.put("newPassword", "new456");

        mockMvc.perform(put("/users/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userService).changePassword(1L, "old123", "new456");
    }

    @Test
    @DisplayName("PUT /users/{id}/password - 200")
    void resetPassword_success() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("newPassword", "temp123456");
        body.put("temporary", true);

        mockMvc.perform(put("/users/2/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userService).resetPassword(1L, 2L, "temp123456", true);
    }

    @Test
    @DisplayName("GET /users/{userId}/credits - 200")
    void getCreditRecords_success() throws Exception {
        CreditRecordVO vo = new CreditRecordVO();
        vo.setId(1L);
        vo.setChange(-10);
        PageResult<CreditRecordVO> pageResult = new PageResult<>(Collections.singletonList(vo), 1, 1, 10, 1);

        when(creditService.getCreditRecords(1L, 1, 10)).thenReturn(pageResult);

        mockMvc.perform(get("/users/1/credits")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].change").value(-10));
    }

    @Test
    @DisplayName("POST /users/{userId}/credits - 200")
    void adjustCredit_success() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("change", 10);
        body.put("reason", "bonus");

        mockMvc.perform(post("/users/1/credits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(creditService).adjustCredit(1L, 10, "bonus");
    }
}