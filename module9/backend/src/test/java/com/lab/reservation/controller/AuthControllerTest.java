package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.dto.AuthDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.AuthService;
import com.lab.reservation.vo.LoginVO;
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

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("AuthController integration tests")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setUsername("zhangsan");
        user.setRole("student");
        user.setStatus("active");
        LoginUser loginUser = new LoginUser(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    // ---- POST /auth/login ----

    @Test
    @DisplayName("POST /auth/login - success returns LoginVO")
    void login_success() throws Exception {
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsername("zhangsan");
        request.setPassword("123456");

        UserVO userVO = new UserVO();
        userVO.setId(1L);
        userVO.setUsername("zhangsan");
        userVO.setRealName("Zhang San");
        userVO.setRole("STUDENT");

        LoginVO loginVO = new LoginVO();
        loginVO.setAccessToken("access_token_123");
        loginVO.setRefreshToken("refresh_token_456");
        loginVO.setUser(userVO);

        when(authService.login(any(AuthDTO.LoginRequest.class))).thenReturn(loginVO);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"))
                .andExpect(jsonPath("$.data.accessToken").value("access_token_123"))
                .andExpect(jsonPath("$.data.refreshToken").value("refresh_token_456"))
                .andExpect(jsonPath("$.data.user.username").value("zhangsan"));
    }

    // ---- POST /auth/register ----

    @Test
    @DisplayName("POST /auth/register - success returns empty data")
    void register_success() throws Exception {
        AuthDTO.RegisterRequest request = new AuthDTO.RegisterRequest();
        request.setUsername("newuser");
        request.setPassword("password123");
        request.setRealName("New User");
        request.setEmail("new@example.com");
        request.setPhone("13800138000");
        request.setRole("STUDENT");
        request.setDepartment("CS");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));

        verify(authService).register(any(AuthDTO.RegisterRequest.class));
    }

    // ---- POST /auth/refresh ----

    @Test
    @DisplayName("POST /auth/refresh - success returns new tokens")
    void refresh_success() throws Exception {
        AuthDTO.RefreshRequest request = new AuthDTO.RefreshRequest();
        request.setRefreshToken("valid_refresh_token");

        Map<String, String> tokenMap = new HashMap<>();
        tokenMap.put("accessToken", "new_access_token");

        when(authService.refreshToken("valid_refresh_token")).thenReturn(tokenMap);

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.accessToken").value("new_access_token"));
    }

    // ---- GET /auth/me ----

    @Test
    @DisplayName("GET /auth/me - success returns current user info")
    void me_success() throws Exception {
        UserVO userVO = new UserVO();
        userVO.setId(1L);
        userVO.setUsername("zhangsan");
        userVO.setRealName("Zhang San");
        userVO.setRole("STUDENT");
        userVO.setCreditScore(100);

        when(authService.getCurrentUser(1L)).thenReturn(userVO);

        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("zhangsan"))
                .andExpect(jsonPath("$.data.realName").value("Zhang San"))
                .andExpect(jsonPath("$.data.creditScore").value(100));
    }

    // ---- POST /auth/logout ----

    @Test
    @DisplayName("POST /auth/logout - success")
    void logout_success() throws Exception {
        mockMvc.perform(post("/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));
    }
}
