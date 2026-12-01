package com.lab.reservation.controller;

import com.lab.reservation.common.Result;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.vo.TimeSlotVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "时段查询", description = "查询设备在指定日期的可用时段信息")
@RestController
@RequestMapping("/equipment")
@RequiredArgsConstructor
public class TimeSlotController {

    private final ReservationService reservationService;

    @Operation(summary = "获取设备可用时段", description = "查询指定设备在某一日期的时段列表及可用状态")
    @GetMapping("/{equipmentId}/slots")
    public Result<List<TimeSlotVO>> getTimeSlots(
            @Parameter(description = "设备ID") @PathVariable Long equipmentId,
            @Parameter(description = "查询日期(YYYY-MM-DD)") @RequestParam String date) {
        return Result.success(reservationService.getTimeSlots(equipmentId, date));
    }
}
