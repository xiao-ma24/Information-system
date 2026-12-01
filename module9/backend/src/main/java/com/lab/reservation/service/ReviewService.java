package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.ReviewDTO;
import com.lab.reservation.vo.ReservationVO;

public interface ReviewService {
    PageResult<ReservationVO> getPendingReviews(int page, int size);
    PageResult<ReservationVO> getReviewedList(int page, int size);
    void submitReview(Long reviewerId, ReviewDTO.ReviewRequest request);
}
