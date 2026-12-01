package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.UserPasswordResetRecord;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.UserPasswordResetRecordMapper;
import com.lab.reservation.vo.UserStatsVO;
import com.lab.reservation.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserServiceImpl unit tests")
class UserServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private UserPasswordResetRecordMapper userPasswordResetRecordMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserServiceImpl userService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setPassword("encoded_pwd");
        testUser.setRealName("Test User");
        testUser.setEmail("test@example.com");
        testUser.setPhone("13800138000");
        testUser.setRole("student");
        testUser.setDepartment("CS");
        testUser.setCreditScore(100);
        testUser.setStatus("active");
    }

    @Test
    @DisplayName("getUserList - returns paginated results")
    void getUserList_success() {
        Page<User> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(testUser));
        page.setTotal(1);
        page.setPages(1);

        when(userMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<UserVO> result = userService.getUserList(1, 10, null, null);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        assertEquals(1, result.getTotal());
        assertEquals("testuser", result.getRecords().get(0).getUsername());
    }

    @Test
    @DisplayName("getUserList - with keyword and role filters")
    void getUserList_withFilters() {
        Page<User> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(testUser));
        page.setTotal(1);
        page.setPages(1);

        when(userMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<UserVO> result = userService.getUserList(1, 10, "test", "student");

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
    }

    @Test
    @DisplayName("getUserList - excludes pending users")
    void getUserList_excludesPendingUsers() {
        Page<User> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(testUser));
        page.setTotal(1);
        page.setPages(1);

        when(userMapper.selectPage(any(Page.class), any())).thenReturn(page);

        userService.getUserList(1, 10, null, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<User>> wrapperCaptor = ArgumentCaptor.forClass((Class) LambdaQueryWrapper.class);
        verify(userMapper).selectPage(any(Page.class), wrapperCaptor.capture());

        LambdaQueryWrapper<User> wrapper = wrapperCaptor.getValue();
        assertFalse(wrapper.getExpression().getNormal().isEmpty());
    }

    @Test
    @DisplayName("getUser - success")
    void getUser_success() {
        when(userMapper.selectById(1L)).thenReturn(testUser);

        UserVO result = userService.getUser(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("testuser", result.getUsername());
    }

    @Test
    @DisplayName("getUser - not found throws NOT_FOUND")
    void getUser_notFound() {
        when(userMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> userService.getUser(999L));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("updateUser - success with partial update")
    void updateUser_success() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        UserVO params = new UserVO();
        params.setRealName("Updated Name");
        params.setEmail("updated@example.com");

        UserVO result = userService.updateUser(1L, params);

        assertNotNull(result);
        assertEquals("Updated Name", result.getRealName());
        assertEquals("updated@example.com", result.getEmail());
        verify(userMapper).updateById(any(User.class));
    }

    @Test
    @DisplayName("updateUser - not found throws NOT_FOUND")
    void updateUser_notFound() {
        when(userMapper.selectById(999L)).thenReturn(null);

        UserVO params = new UserVO();
        params.setRealName("Name");

        BusinessException ex = assertThrows(BusinessException.class, () -> userService.updateUser(999L, params));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("updateProfile - success")
    void updateProfile_success() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        UserVO result = userService.updateProfile(1L, "New Name", "new@example.com", "13900139000");

        assertNotNull(result);
        assertEquals("New Name", result.getRealName());
        assertEquals("new@example.com", result.getEmail());
        assertEquals("13900139000", result.getPhone());
    }

    @Test
    @DisplayName("updateProfile - not found throws NOT_FOUND")
    void updateProfile_notFound() {
        when(userMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateProfile(999L, "Name", "e@e.com", "123"));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("updateProfile - null fields are not updated")
    void updateProfile_nullFieldsSkipped() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        UserVO result = userService.updateProfile(1L, null, null, null);

        assertNotNull(result);
        assertEquals("Test User", result.getRealName());
        assertEquals("test@example.com", result.getEmail());
    }

    @Test
    @DisplayName("changePassword - success")
    void changePassword_success() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(passwordEncoder.matches("old_password", "encoded_pwd")).thenReturn(true);
        when(passwordEncoder.encode("new_password")).thenReturn("encoded_new");
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        assertDoesNotThrow(() -> userService.changePassword(1L, "old_password", "new_password"));
        verify(userMapper).updateById(argThat(user -> "encoded_new".equals(user.getPassword())));
    }

    @Test
    @DisplayName("changePassword - wrong old password throws USER_LOGIN_FAILED")
    void changePassword_wrongOldPassword() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(passwordEncoder.matches("wrong_old", "encoded_pwd")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword(1L, "wrong_old", "new_pwd"));
        assertEquals(ErrorCode.USER_LOGIN_FAILED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("changePassword - user not found throws NOT_FOUND")
    void changePassword_userNotFound() {
        when(userMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword(999L, "old", "new"));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("resetPassword - generated temporary password records audit")
    void resetPassword_generatedTemporaryPassword() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(passwordEncoder.encode("temp123456")).thenReturn("encoded_temp");
        when(userMapper.updateById(any(User.class))).thenReturn(1);
        when(userPasswordResetRecordMapper.insert(any(UserPasswordResetRecord.class))).thenReturn(1);

        assertDoesNotThrow(() -> userService.resetPassword(99L, 1L, "temp123456", true));
        verify(userMapper).updateById(argThat(user -> "encoded_temp".equals(user.getPassword())));
        verify(userPasswordResetRecordMapper).insert(argThat(record ->
                record.getUserId().equals(1L)
                        && record.getAdminId().equals(99L)
                        && "generated-temp-password".equals(record.getAction())));
    }

    @Test
    @DisplayName("resetPassword - manual reset records audit")
    void resetPassword_manual() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(passwordEncoder.encode("manual123")).thenReturn("encoded_manual");
        when(userMapper.updateById(any(User.class))).thenReturn(1);
        when(userPasswordResetRecordMapper.insert(any(UserPasswordResetRecord.class))).thenReturn(1);

        assertDoesNotThrow(() -> userService.resetPassword(88L, 1L, "manual123", false));
        verify(userPasswordResetRecordMapper).insert(argThat(record ->
                record.getUserId().equals(1L)
                        && record.getAdminId().equals(88L)
                        && "manual-reset-password".equals(record.getAction())));
    }

    @Test
    @DisplayName("resetPassword - invalid new password throws BAD_REQUEST")
    void resetPassword_invalidPassword() {
        when(userMapper.selectById(1L)).thenReturn(testUser);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.resetPassword(99L, 1L, "123", false));
        assertEquals(400, ex.getCode());
        assertEquals("新密码至少 6 个字符", ex.getMessage());
    }

    @Test
    @DisplayName("resetPassword - user not found throws NOT_FOUND")
    void resetPassword_userNotFound() {
        when(userMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.resetPassword(99L, 999L, "temp123456", true));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("getUserStats - returns correct stats")
    void getUserStats_success() {
        testUser.setCreatedAt(LocalDateTime.now().minusDays(30));
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(reservationMapper.selectCount(any())).thenReturn(10L, 2L, 3L, 4L, 1L);

        UserStatsVO result = userService.getUserStats(1L);

        assertNotNull(result);
        assertEquals(10, result.getTotalReservations());
        assertEquals(2, result.getPendingReservations());
        assertEquals(3, result.getApprovedReservations());
        assertEquals(4, result.getCompletedReservations());
        assertEquals(1, result.getRejectedReservations());
        assertEquals(30, result.getRegisteredDays());
    }

    @Test
    @DisplayName("getUserStats - user not found throws NOT_FOUND")
    void getUserStats_notFound() {
        when(userMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> userService.getUserStats(999L));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }
}
