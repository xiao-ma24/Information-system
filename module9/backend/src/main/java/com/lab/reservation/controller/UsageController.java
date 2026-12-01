package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.UsageDTO;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.SseService;
import com.lab.reservation.service.UsageService;
import com.lab.reservation.vo.RealtimeStatusVO;
import com.lab.reservation.vo.UsageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.validation.Valid;
import java.util.List;

@Tag(name = "设备使用状态", description = "设备使用记录查询、签到签退操作、实时状态推送等接口")
@Validated
@RestController
@RequestMapping("/usage")
@RequiredArgsConstructor
public class UsageController {

    private final UsageService usageService;
    private final SseService sseService;

    @Operation(summary = "获取使用记录", description = "分页查询设备使用记录，可按设备ID筛选")
    @GetMapping
    public Result<PageResult<UsageVO>> getUsageRecords(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @Parameter(description = "设备ID") @RequestParam(required = false) Long equipmentId) {
        return Result.success(usageService.getUsageRecords(page, size, equipmentId));
    }

    @Operation(summary = "提交使用操作", description = "提交设备签到/签退等使用操作")
    @PostMapping("/action")
    public Result<Void> submitAction(@RequestBody @Valid UsageDTO.ActionRequest request) {
        Long userId = SecurityUtil.getCurrentUserId();
        usageService.submitAction(userId, request);
        return Result.success();
    }

    @Operation(summary = "获取实时状态(轮询)", description = "获取设备实时使用状态列表，可按实验室ID筛选")
    @GetMapping("/realtime")
    public Result<List<RealtimeStatusVO>> getRealtimeStatus(
            @Parameter(description = "实验室ID") @RequestParam(required = false) Long labId) {
        return Result.success(usageService.getRealtimeStatus(labId));
    }

    @Operation(summary = "实时状态SSE推送", description = "通过 Server-Sent Events 订阅设备实时状态变更推送")
    @GetMapping(value = "/realtime/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return sseService.subscribe();
    }
}
