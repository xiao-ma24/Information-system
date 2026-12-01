package com.lab.reservation.controller.maintenance;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.maintenance.ScrapDTO;
import com.lab.reservation.service.maintenance.ScrapService;
import com.lab.reservation.vo.maintenance.EquipmentScrapVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

@Tag(name = "日常运维-报废", description = "设备报废移交")
@Validated
@RestController
@RequestMapping("/maintenance")
@RequiredArgsConstructor
public class ScrapController {

    private final ScrapService scraps;

    @Operation(summary = "设备报废移交（管理员/设备负责人）")
    @PostMapping("/equipment/{equipmentId}/scrap")
    public Result<EquipmentScrapVO> scrap(@PathVariable Long equipmentId,
                                          @Valid @RequestBody ScrapDTO.Create dto) {
        return Result.success(scraps.scrap(equipmentId, dto));
    }

    @Operation(summary = "查询设备报废移交记录")
    @GetMapping("/equipment/{equipmentId}/scrap")
    public Result<EquipmentScrapVO> detail(@PathVariable Long equipmentId) {
        return Result.success(scraps.detail(equipmentId));
    }

    @Operation(summary = "报废移交列表")
    @GetMapping("/scraps")
    public Result<PageResult<EquipmentScrapVO>> list(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(scraps.list(page, size));
    }
}
