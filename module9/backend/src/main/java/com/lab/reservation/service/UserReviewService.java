package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.UserReviewDTO;
import com.lab.reservation.vo.UserVO;

public interface UserReviewService {
    PageResult<UserVO> getPendingUsers(int page, int size, String keyword, String role);

    void submitReview(Long reviewerId, UserReviewDTO.ReviewRequest request);
}
