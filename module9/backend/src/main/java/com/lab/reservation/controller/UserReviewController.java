package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.UserReviewDTO;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.UserReviewService;
import com.lab.reservation.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@Tag(name = "用户注册审核", description = "管理员审核注册用户，处理待审核账号")
@Validated
@RestController
@RequestMapping("/user-reviews")
@RequiredArgsConstructor
public class UserReviewController {

    private final UserReviewService userReviewService;

    @Operation(summary = "获取待审核用户列表", description = "分页查询 status=pending 的待审核用户，需要 ADMIN 角色")
    @GetMapping("/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<UserVO>> getPendingUsers(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @Parameter(description = "关键字(用户名/真实姓名/邮箱)") @RequestParam(required = false) String keyword,
            @Parameter(description = "角色筛选(student/teacher)") @RequestParam(required = false) String role) {
        return Result.success(userReviewService.getPendingUsers(page, size, keyword, role));
    }

    @Operation(summary = "提交用户审核动作", description = "管理员提交 approve/reject 审核结果并记录备注，需要 ADMIN 角色")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> submitReview(@RequestBody @Valid UserReviewDTO.ReviewRequest request) {
        Long reviewerId = SecurityUtil.getCurrentUserId();
        userReviewService.submitReview(reviewerId, request);
        return Result.success();
    }
}
