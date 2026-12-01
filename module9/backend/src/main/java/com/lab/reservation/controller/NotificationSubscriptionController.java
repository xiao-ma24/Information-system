package com.lab.reservation.controller;

import com.lab.reservation.common.Result;
import com.lab.reservation.dto.NotificationSubscriptionDTO;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.NotificationSubscriptionService;
import com.lab.reservation.vo.NotificationSubscriptionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "通知订阅", description = "当前用户通知订阅配置接口")
@RestController
@RequestMapping("/notification-subscriptions")
@RequiredArgsConstructor
public class NotificationSubscriptionController {

    private final NotificationSubscriptionService notificationSubscriptionService;

    @Operation(summary = "获取当前用户通知订阅")
    @GetMapping
    public Result<List<NotificationSubscriptionVO>> getSubscriptions() {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(notificationSubscriptionService.getSubscriptions(userId));
    }

    @Operation(summary = "更新当前用户通知订阅")
    @PutMapping
    public Result<List<NotificationSubscriptionVO>> updateSubscriptions(
            @RequestBody List<NotificationSubscriptionDTO.Item> items) {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(notificationSubscriptionService.updateSubscriptions(userId, items));
    }
}
