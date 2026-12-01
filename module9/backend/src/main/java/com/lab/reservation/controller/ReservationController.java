package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.vo.ReservationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@Tag(name = "设备预约", description = "设备预约的创建、查询、修改、取消等接口")
@Validated
@RestController
@RequestMapping("/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @Operation(summary = "获取预约列表", description = "分页查询预约列表，支持按设备、用户、状态、日期范围筛选")
    @GetMapping
    public Result<PageResult<ReservationVO>> getReservationList(
            @RequestParam(required=false) Long labId,
            @RequestParam(required=false) String sourceType,
            @Parameter(description = "设备ID") @RequestParam(required = false) Long equipmentId,
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId,
            @Parameter(description = "预约状态") @RequestParam(required = false) String status,
            @Parameter(description = "起始日期(YYYY-MM-DD)") @RequestParam(required = false) String dateFrom,
            @Parameter(description = "结束日期(YYYY-MM-DD)") @RequestParam(required = false) String dateTo,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        ReservationDTO.QueryRequest query = new ReservationDTO.QueryRequest();
        query.setLabId(labId);query.setSourceType(sourceType);
        query.setEquipmentId(equipmentId);
        query.setUserId(userId);
        query.setStatus(status);
        query.setDateFrom(dateFrom);
        query.setDateTo(dateTo);
        query.setPage(page);
        query.setSize(size);
        return Result.success(reservationService.getReservationList(query));
    }

    @Operation(summary = "获取预约详情", description = "根据预约ID获取预约详细信息")
    @GetMapping("/{id}")
    public Result<ReservationVO> getReservation(
            @Parameter(description = "预约ID") @PathVariable Long id) {
        return Result.success(reservationService.getReservation(id));
    }

    @Operation(summary = "创建预约", description = "创建新的设备预约，需指定设备、日期、时段、用途等信息")
    @PostMapping
    public Result<ReservationVO> createReservation(
            @RequestBody @Valid ReservationDTO.CreateRequest request) {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(reservationService.createReservation(userId, request));
    }

    @Operation(summary = "更新预约", description = "更新指定预约的信息")
    @PutMapping("/{id}")
    public Result<ReservationVO> updateReservation(
            @Parameter(description = "预约ID") @PathVariable Long id,
            @RequestBody @Valid ReservationDTO.CreateRequest request) {
        return Result.success(reservationService.updateReservation(id, request));
    }

    @Operation(summary = "取消预约", description = "取消指定的预约，仅预约人本人可操作")
    @PostMapping("/{id}/cancel")
    public Result<Void> cancelReservation(@Parameter(description = "预约ID") @PathVariable Long id) {
        Long userId = SecurityUtil.getCurrentUserId();
        reservationService.cancelReservation(id, userId);
        return Result.success();
    }
}
