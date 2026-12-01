package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.UserReviewDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.UserReviewRecord;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.UserReviewRecordMapper;
import com.lab.reservation.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserReviewServiceImpl unit tests")
class UserReviewServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private UserReviewRecordMapper userReviewRecordMapper;

    @InjectMocks
    private UserReviewServiceImpl userReviewService;

    private User pendingUser;

    @BeforeEach
    void setUp() {
        pendingUser = new User();
        pendingUser.setId(2L);
        pendingUser.setUsername("pending_user");
        pendingUser.setRealName("Pending User");
        pendingUser.setRole("student");
        pendingUser.setDepartment("CS");
        pendingUser.setStatus("pending");
        pendingUser.setCreditScore(100);
    }

    @Test
    @DisplayName("getPendingUsers - returns paginated pending users")
    void getPendingUsers_success() {
        Page<User> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(pendingUser));
        page.setTotal(1);
        page.setPages(1);

        when(userMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<UserVO> result = userReviewService.getPendingUsers(1, 10, null, null);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        assertEquals("pending", result.getRecords().get(0).getStatus());
    }

    @Test
    @DisplayName("getPendingUsers - supports keyword and role filters")
    void getPendingUsers_withFilters() {
        Page<User> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(pendingUser));
        page.setTotal(1);
        page.setPages(1);

        when(userMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<UserVO> result = userReviewService.getPendingUsers(1, 10, "pending", "student");

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        verify(userMapper).selectPage(any(Page.class), any());
    }

    @Test
    @DisplayName("submitReview - approve updates user to active and writes record")
    void submitReview_approveSuccess() {
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(2L);
        request.setAction("approve");
        request.setComment("approved");

        when(userMapper.selectById(2L)).thenReturn(pendingUser);
        when(userMapper.update(eq(null), any())).thenReturn(1);
        when(userReviewRecordMapper.insert(any(UserReviewRecord.class))).thenReturn(1);

        userReviewService.submitReview(1L, request);

        verify(userMapper).update(eq(null), any());
        verify(userReviewRecordMapper).insert(argThat(record ->
                record.getUserId().equals(2L)
                        && record.getReviewerId().equals(1L)
                        && "approve".equals(record.getAction())
                        && "approved".equals(record.getComment())
        ));
    }

    @Test
    @DisplayName("submitReview - reject sets user to disabled and writes comment record")
    void submitReview_rejectSuccess() {
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(2L);
        request.setAction("reject");
        request.setComment("资料不完整");

        when(userMapper.selectById(2L)).thenReturn(pendingUser);
        when(userMapper.update(eq(null), any())).thenReturn(1);
        when(userReviewRecordMapper.insert(any(UserReviewRecord.class))).thenReturn(1);

        userReviewService.submitReview(1L, request);

        verify(userMapper).update(eq(null), any());
        verify(userReviewRecordMapper).insert(argThat(record ->
                "reject".equals(record.getAction())
                        && "资料不完整".equals(record.getComment())
        ));
    }

    @Test
    @DisplayName("submitReview - target user not found throws NOT_FOUND")
    void submitReview_userNotFound() {
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(99L);
        request.setAction("approve");

        when(userMapper.selectById(99L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> userReviewService.submitReview(1L, request));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
        verify(userMapper, never()).update(eq(null), any());
    }

    @Test
    @DisplayName("submitReview - non-pending user throws USER_REVIEW_STATUS_INVALID")
    void submitReview_nonPendingUser() {
        pendingUser.setStatus("active");
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(2L);
        request.setAction("approve");

        when(userMapper.selectById(2L)).thenReturn(pendingUser);

        BusinessException ex = assertThrows(BusinessException.class, () -> userReviewService.submitReview(1L, request));
        assertEquals(ErrorCode.USER_REVIEW_STATUS_INVALID.getCode(), ex.getCode());
        verify(userMapper, never()).update(eq(null), any());
    }

    @Test
    @DisplayName("submitReview - concurrent update failure throws USER_REVIEW_STATUS_INVALID")
    void submitReview_concurrentFailure() {
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(2L);
        request.setAction("approve");
        request.setComment("approved");

        when(userMapper.selectById(2L)).thenReturn(pendingUser);
        when(userMapper.update(eq(null), any())).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class, () -> userReviewService.submitReview(1L, request));
        assertEquals(ErrorCode.USER_REVIEW_STATUS_INVALID.getCode(), ex.getCode());
        verify(userReviewRecordMapper, never()).insert(any(UserReviewRecord.class));
    }

    @Test
    @DisplayName("submitReview - invalid action throws BAD_REQUEST")
    void submitReview_invalidAction() {
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(2L);
        request.setAction("invalid");

        when(userMapper.selectById(2L)).thenReturn(pendingUser);

        BusinessException ex = assertThrows(BusinessException.class, () -> userReviewService.submitReview(1L, request));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
        verify(userMapper, never()).update(eq(null), any());
    }

    @Test
    @DisplayName("submitReview - reject without comment throws BAD_REQUEST")
    void submitReview_rejectWithoutComment() {
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(2L);
        request.setAction("reject");
        request.setComment(" ");

        when(userMapper.selectById(2L)).thenReturn(pendingUser);

        BusinessException ex = assertThrows(BusinessException.class, () -> userReviewService.submitReview(1L, request));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
        verify(userMapper, never()).update(eq(null), any());
    }

    @Test
    @DisplayName("submitReview - rejected (disabled) user cannot be reviewed again")
    void submitReview_rejectedUserCannotBeReviewed() {
        pendingUser.setStatus("disabled");
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(2L);
        request.setAction("approve");

        when(userMapper.selectById(2L)).thenReturn(pendingUser);

        BusinessException ex = assertThrows(BusinessException.class, () -> userReviewService.submitReview(1L, request));
        assertEquals(ErrorCode.USER_REVIEW_STATUS_INVALID.getCode(), ex.getCode());
        verify(userMapper, never()).update(eq(null), any());
    }
}
