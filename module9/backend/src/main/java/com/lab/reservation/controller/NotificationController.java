package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.NotificationService;
import com.lab.reservation.service.NotificationSseService;
import com.lab.reservation.vo.NotificationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "通知", description = "用户通知查询与已读标记接口")
@Validated
@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationSseService notificationSseService;

    @Operation(summary = "订阅通知推送", description = "SSE 长连接，有新通知时实时推送事件")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        Long userId = SecurityUtil.getCurrentUserId();
        return notificationSseService.subscribe(userId);
    }

    @Operation(summary = "获取通知列表", description = "分页查询当前用户的通知列表")
    @GetMapping
    public Result<PageResult<NotificationVO>> getNotifications(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @Parameter(description = "通知类型过滤(reservation/review/usage/system)")
            @RequestParam(required = false) String type,
            @Parameter(description = "是否已读过滤")
            @RequestParam(required = false) Boolean read) {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(notificationService.getNotifications(userId, page, size, type, read));
    }

    @Operation(summary = "获取未读通知数量", description = "返回当前用户的未读通知数量")
    @GetMapping("/unread-count")
    public Result<Long> getUnreadCount() {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(notificationService.getUnreadCount(userId));
    }

    @Operation(summary = "标记通知已读", description = "将指定通知标记为已读")
    @PutMapping("/{id}/read")
    public Result<Void> markAsRead(@Parameter(description = "通知ID") @PathVariable Long id) {
        Long userId = SecurityUtil.getCurrentUserId();
        notificationService.markAsRead(userId, id);
        return Result.success();
    }

    @Operation(summary = "全部标记已读", description = "将当前用户所有通知标记为已读")
    @PutMapping("/read-all")
    public Result<Void> markAllAsRead() {
        Long userId = SecurityUtil.getCurrentUserId();
        notificationService.markAllAsRead(userId);
        return Result.success();
    }
}
