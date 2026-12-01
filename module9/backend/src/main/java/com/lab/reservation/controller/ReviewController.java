package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.ReviewDTO;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.ReviewService;
import com.lab.reservation.vo.ReservationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@Tag(name = "预约审核", description = "管理员审核预约申请，查看待审核和已审核列表")
@Validated
@RestController
@RequestMapping("/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "获取待审核列表", description = "分页查询待审核的预约申请，需要 ADMIN 角色")
    @GetMapping("/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<ReservationVO>> getPendingReviews(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(reviewService.getPendingReviews(page, size));
    }

    @Operation(summary = "获取已审核列表", description = "分页查询已完成审核的预约记录，需要 ADMIN 角色")
    @GetMapping("/completed")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<ReservationVO>> getReviewedList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(reviewService.getReviewedList(page, size));
    }

    @Operation(summary = "提交审核结果", description = "管理员对预约申请进行审核(通过/拒绝)，需要 ADMIN 角色")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> submitReview(@RequestBody @Valid ReviewDTO.ReviewRequest request) {
        Long reviewerId = SecurityUtil.getCurrentUserId();
        reviewService.submitReview(reviewerId, request);
        return Result.success();
    }
}
