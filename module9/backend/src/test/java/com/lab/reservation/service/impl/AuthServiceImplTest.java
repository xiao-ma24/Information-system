package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.dto.AuthDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.security.JwtUtil;
import com.lab.reservation.vo.LoginVO;
import com.lab.reservation.vo.UserVO;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthServiceImpl unit tests")
class AuthServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private AuthServiceImpl authService;

    private User activeUser;

    @BeforeEach
    void setUp() {
        activeUser = new User();
        activeUser.setId(1L);
        activeUser.setUsername("testuser");
        activeUser.setPassword("encoded_password");
        activeUser.setRealName("Test User");
        activeUser.setEmail("test@example.com");
        activeUser.setPhone("13800138000");
        activeUser.setRole("student");
        activeUser.setDepartment("CS");
        activeUser.setCreditScore(100);
        activeUser.setStatus("active");
    }

    // ---- login ----

    @Test
    @DisplayName("login - success")
    void login_success() {
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsername("testuser");
        request.setPassword("password123");

        when(userMapper.selectOne(any())).thenReturn(activeUser);
        when(passwordEncoder.matches("password123", "encoded_password")).thenReturn(true);
        when(jwtUtil.generateAccessToken(1L, "testuser", "student")).thenReturn("access_token");
        when(jwtUtil.generateRefreshToken(1L, "testuser")).thenReturn("refresh_token");

        LoginVO result = authService.login(request);

        assertNotNull(result);
        assertEquals("access_token", result.getAccessToken());
        assertEquals("refresh_token", result.getRefreshToken());
        assertNotNull(result.getUser());
        assertEquals("testuser", result.getUser().getUsername());
    }

    @Test
    @DisplayName("login - user not found throws USER_LOGIN_FAILED")
    void login_userNotFound() {
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsername("nonexistent");
        request.setPassword("password");

        when(userMapper.selectOne(any())).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(request));
        assertEquals(ErrorCode.USER_LOGIN_FAILED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("login - wrong password throws USER_LOGIN_FAILED")
    void login_wrongPassword() {
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsername("testuser");
        request.setPassword("wrong_password");

        when(userMapper.selectOne(any())).thenReturn(activeUser);
        when(passwordEncoder.matches("wrong_password", "encoded_password")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(request));
        assertEquals(ErrorCode.USER_LOGIN_FAILED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("login - disabled user throws USER_DISABLED")
    void login_disabledUser() {
        activeUser.setStatus("disabled");
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsername("testuser");
        request.setPassword("password123");

        when(userMapper.selectOne(any())).thenReturn(activeUser);
        when(passwordEncoder.matches("password123", "encoded_password")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(request));
        assertEquals(ErrorCode.USER_DISABLED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("login - pending user throws USER_PENDING_APPROVAL")
    void login_pendingUser() {
        activeUser.setStatus("pending");
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsername("testuser");
        request.setPassword("password123");

        when(userMapper.selectOne(any())).thenReturn(activeUser);
        when(passwordEncoder.matches("password123", "encoded_password")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(request));
        assertEquals(ErrorCode.USER_PENDING_APPROVAL.getCode(), ex.getCode());
    }

    // ---- register ----

    @Test
    @DisplayName("register - success")
    void register_success() {
        AuthDTO.RegisterRequest request = new AuthDTO.RegisterRequest();
        request.setUsername("newuser");
        request.setPassword("password123");
        request.setRealName("New User");
        request.setEmail("new@example.com");
        request.setPhone("13900139000");
        request.setRole("STUDENT");
        request.setDepartment("CS");
        request.setStudentId("2024001");

        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("password123")).thenReturn("encoded_new");
        when(userMapper.insert(any(User.class))).thenReturn(1);

        assertDoesNotThrow(() -> authService.register(request));
        verify(userMapper).insert(argThat(user ->
                "newuser".equals(user.getUsername()) &&
                "encoded_new".equals(user.getPassword()) &&
                "student".equals(user.getRole()) &&
                "pending".equals(user.getStatus()) &&
                user.getCreditScore() == 100
        ));
    }

    @Test
    @DisplayName("register - duplicate username throws USERNAME_EXISTS")
    void register_duplicateUsername() {
        AuthDTO.RegisterRequest request = new AuthDTO.RegisterRequest();
        request.setUsername("testuser");
        request.setPassword("password123");
        request.setRealName("Dup User");
        request.setEmail("dup@example.com");
        request.setPhone("13800138001");
        request.setRole("student");
        request.setDepartment("CS");

        when(userMapper.selectCount(any())).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.register(request));
        assertEquals(ErrorCode.USERNAME_EXISTS.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("register - admin role is rejected and forced to student")
    void register_adminRoleForcedToStudent() {
        AuthDTO.RegisterRequest request = new AuthDTO.RegisterRequest();
        request.setUsername("attacker");
        request.setPassword("password123");
        request.setRealName("Attacker");
        request.setEmail("attacker@example.com");
        request.setPhone("13900139001");
        request.setRole("admin");
        request.setDepartment("CS");
        request.setStudentId("2024999");

        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("password123")).thenReturn("encoded_pw");
        when(userMapper.insert(any(User.class))).thenReturn(1);

        assertDoesNotThrow(() -> authService.register(request));
        verify(userMapper).insert(argThat(user ->
                "student".equals(user.getRole())
        ));
    }

    @Test
    @DisplayName("register - teacher role is allowed")
    void register_teacherRoleAllowed() {
        AuthDTO.RegisterRequest request = new AuthDTO.RegisterRequest();
        request.setUsername("teacher1");
        request.setPassword("password123");
        request.setRealName("Teacher");
        request.setEmail("teacher@example.com");
        request.setPhone("13900139002");
        request.setRole("TEACHER");
        request.setDepartment("Physics");

        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("password123")).thenReturn("encoded_pw");
        when(userMapper.insert(any(User.class))).thenReturn(1);

        assertDoesNotThrow(() -> authService.register(request));
        verify(userMapper).insert(argThat(user ->
                "teacher".equals(user.getRole())
        ));
    }

    @Test
    @DisplayName("register - unknown role is forced to student")
    void register_unknownRoleForcedToStudent() {
        AuthDTO.RegisterRequest request = new AuthDTO.RegisterRequest();
        request.setUsername("unknown");
        request.setPassword("password123");
        request.setRealName("Unknown");
        request.setEmail("unknown@example.com");
        request.setPhone("13900139003");
        request.setRole("superuser");
        request.setDepartment("CS");

        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("password123")).thenReturn("encoded_pw");
        when(userMapper.insert(any(User.class))).thenReturn(1);

        assertDoesNotThrow(() -> authService.register(request));
        verify(userMapper).insert(argThat(user ->
                "student".equals(user.getRole())
        ));
    }

    // ---- refreshToken ----

    @Test
    @DisplayName("refreshToken - success")
    void refreshToken_success() {
        Claims claims = mock(Claims.class);
        when(claims.get("type", String.class)).thenReturn("refresh");

        when(jwtUtil.validateToken("valid_refresh")).thenReturn(true);
        when(jwtUtil.parseToken("valid_refresh")).thenReturn(claims);
        when(jwtUtil.getUserIdFromToken("valid_refresh")).thenReturn(1L);
        when(userMapper.selectById(1L)).thenReturn(activeUser);
        when(jwtUtil.generateAccessToken(1L, "testuser", "student")).thenReturn("new_access_token");

        Map<String, String> result = authService.refreshToken("valid_refresh");

        assertNotNull(result);
        assertEquals("new_access_token", result.get("accessToken"));
    }

    @Test
    @DisplayName("refreshToken - invalid token throws UNAUTHORIZED")
    void refreshToken_invalidToken() {
        when(jwtUtil.validateToken("invalid")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.refreshToken("invalid"));
        assertEquals(ErrorCode.UNAUTHORIZED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("refreshToken - not refresh type throws UNAUTHORIZED")
    void refreshToken_notRefreshType() {
        Claims claims = mock(Claims.class);
        when(claims.get("type", String.class)).thenReturn("access");

        when(jwtUtil.validateToken("access_token")).thenReturn(true);
        when(jwtUtil.parseToken("access_token")).thenReturn(claims);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.refreshToken("access_token"));
        assertEquals(ErrorCode.UNAUTHORIZED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("refreshToken - disabled user throws UNAUTHORIZED")
    void refreshToken_disabledUser() {
        activeUser.setStatus("disabled");
        Claims claims = mock(Claims.class);
        when(claims.get("type", String.class)).thenReturn("refresh");

        when(jwtUtil.validateToken("valid_refresh")).thenReturn(true);
        when(jwtUtil.parseToken("valid_refresh")).thenReturn(claims);
        when(jwtUtil.getUserIdFromToken("valid_refresh")).thenReturn(1L);
        when(userMapper.selectById(1L)).thenReturn(activeUser);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.refreshToken("valid_refresh"));
        assertEquals(ErrorCode.UNAUTHORIZED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("refreshToken - pending user throws UNAUTHORIZED")
    void refreshToken_pendingUser() {
        activeUser.setStatus("pending");
        Claims claims = mock(Claims.class);
        when(claims.get("type", String.class)).thenReturn("refresh");

        when(jwtUtil.validateToken("valid_refresh")).thenReturn(true);
        when(jwtUtil.parseToken("valid_refresh")).thenReturn(claims);
        when(jwtUtil.getUserIdFromToken("valid_refresh")).thenReturn(1L);
        when(userMapper.selectById(1L)).thenReturn(activeUser);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.refreshToken("valid_refresh"));
        assertEquals(ErrorCode.UNAUTHORIZED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("refreshToken - user not found throws UNAUTHORIZED")
    void refreshToken_userNotFound() {
        Claims claims = mock(Claims.class);
        when(claims.get("type", String.class)).thenReturn("refresh");

        when(jwtUtil.validateToken("valid_refresh")).thenReturn(true);
        when(jwtUtil.parseToken("valid_refresh")).thenReturn(claims);
        when(jwtUtil.getUserIdFromToken("valid_refresh")).thenReturn(999L);
        when(userMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.refreshToken("valid_refresh"));
        assertEquals(ErrorCode.UNAUTHORIZED.getCode(), ex.getCode());
    }

    // ---- getCurrentUser ----

    @Test
    @DisplayName("getCurrentUser - success")
    void getCurrentUser_success() {
        when(userMapper.selectById(1L)).thenReturn(activeUser);

        UserVO result = authService.getCurrentUser(1L);

        assertNotNull(result);
        assertEquals("testuser", result.getUsername());
        assertEquals("Test User", result.getRealName());
        assertIterableEquals(List.of("reservation:create", "reservation:view", "equipment:view", "lab:view"), result.getPermissions());
    }

    @Test
    @DisplayName("getCurrentUser - admin returns manage permissions")
    void getCurrentUser_adminPermissions() {
        activeUser.setRole("admin");
        when(userMapper.selectById(1L)).thenReturn(activeUser);

        UserVO result = authService.getCurrentUser(1L);

        assertNotNull(result);
        assertIterableEquals(List.of(
                "user:manage",
                "lab:manage",
                "equipment:manage",
                "reservation:review",
                "rule:manage",
                "credit:manage"
        ), result.getPermissions());
    }

    @Test
    @DisplayName("getCurrentUser - teacher returns reservation permissions")
    void getCurrentUser_teacherPermissions() {
        activeUser.setRole("teacher");
        when(userMapper.selectById(1L)).thenReturn(activeUser);

        UserVO result = authService.getCurrentUser(1L);

        assertNotNull(result);
        assertIterableEquals(List.of("reservation:create", "reservation:view", "equipment:view", "lab:view"), result.getPermissions());
    }

    @Test
    @DisplayName("getCurrentUser - not found throws NOT_FOUND")
    void getCurrentUser_notFound() {
        when(userMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.getCurrentUser(999L));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    // ---- logout ----

    @Test
    @DisplayName("logout - completes without error (stateless)")
    void logout_success() {
        assertDoesNotThrow(() -> authService.logout(1L));
    }
}
