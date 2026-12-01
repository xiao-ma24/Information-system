package com.lab.reservation.controller.maintenance;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.maintenance.FaultDTO;
import com.lab.reservation.service.maintenance.FaultService;
import com.lab.reservation.vo.maintenance.FaultLogVO;
import com.lab.reservation.vo.maintenance.FaultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;

@Tag(name = "日常运维-报修", description = "报修提交、受理、送修、维修完成、验收与封闭")
@Validated
@RestController
@RequestMapping("/maintenance/faults")
@RequiredArgsConstructor
public class FaultController {

    private final FaultService faults;

    @Operation(summary = "提交报修")
    @PostMapping
    public Result<FaultVO> submit(@Valid @RequestBody FaultDTO.Submit dto) {
        return Result.success(faults.submit(dto));
    }

    @Operation(summary = "报修列表（按角色过滤范围）")
    @GetMapping
    public Result<PageResult<FaultVO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(faults.list(status, equipmentId, page, size));
    }

    @Operation(summary = "报修详情")
    @GetMapping("/{id}")
    public Result<FaultVO> detail(@PathVariable Long id) {
        return Result.success(faults.detail(id));
    }

    @Operation(summary = "报修流程日志")
    @GetMapping("/{id}/logs")
    public Result<List<FaultLogVO>> logs(@PathVariable Long id) {
        return Result.success(faults.logs(id));
    }

    @Operation(summary = "受理报修（管理员/设备负责人）")
    @PostMapping("/{id}/triage")
    public Result<FaultVO> triage(@PathVariable Long id, @Valid @RequestBody FaultDTO.Triage dto) {
        return Result.success(faults.triage(id, dto));
    }

    @Operation(summary = "送修（管理员/设备负责人）")
    @PostMapping("/{id}/repair")
    public Result<FaultVO> repair(@PathVariable Long id, @Valid @RequestBody FaultDTO.Repair dto) {
        return Result.success(faults.startRepair(id, dto));
    }

    @Operation(summary = "维修完成待验收（管理员/设备负责人）")
    @PostMapping("/{id}/complete")
    public Result<FaultVO> complete(@PathVariable Long id, @Valid @RequestBody FaultDTO.Complete dto) {
        return Result.success(faults.completeRepair(id, dto));
    }

    @Operation(summary = "验收（管理员/设备负责人）")
    @PostMapping("/{id}/accept")
    public Result<FaultVO> accept(@PathVariable Long id, @Valid @RequestBody FaultDTO.Accept dto) {
        return Result.success(faults.accept(id, dto));
    }

    @Operation(summary = "为报修创建场地封闭并关联")
    @PostMapping("/{id}/closure")
    public Result<FaultVO> closure(@PathVariable Long id, @Valid @RequestBody FaultDTO.Closure dto) {
        return Result.success(faults.createClosure(id, dto));
    }
}
