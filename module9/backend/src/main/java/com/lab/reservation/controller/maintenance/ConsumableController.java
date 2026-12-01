package com.lab.reservation.controller.maintenance;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.maintenance.ConsumableDTO;
import com.lab.reservation.service.maintenance.ConsumableService;
import com.lab.reservation.vo.maintenance.ConsumableMovementVO;
import com.lab.reservation.vo.maintenance.ConsumableStockVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;

@Tag(name = "日常运维-耗材", description = "耗材库存维护、入出库与低库存查询")
@Validated
@RestController
@RequestMapping("/maintenance/consumables")
@RequiredArgsConstructor
public class ConsumableController {

    private final ConsumableService consumables;

    @Operation(summary = "新增耗材（管理员）")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<ConsumableStockVO> create(@Valid @RequestBody ConsumableDTO.Create dto) {
        return Result.success(consumables.create(dto));
    }

    @Operation(summary = "修改耗材名称/单位/预警阈值（管理员）")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<ConsumableStockVO> update(@PathVariable Long id,
                                            @Valid @RequestBody ConsumableDTO.Update dto) {
        return Result.success(consumables.update(id, dto));
    }

    @Operation(summary = "耗材列表（管理员/教师）")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public Result<PageResult<ConsumableStockVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean lowStock,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(consumables.list(keyword, lowStock, page, size));
    }

    @Operation(summary = "低库存耗材（管理员）")
    @GetMapping("/low-stock")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<ConsumableStockVO>> lowStock() {
        return Result.success(consumables.lowStock());
    }

    @Operation(summary = "入库（管理员）")
    @PostMapping("/{id}/stock-in")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<ConsumableStockVO> stockIn(@PathVariable Long id,
                                             @Valid @RequestBody ConsumableDTO.StockChange dto) {
        return Result.success(consumables.stockIn(id, dto));
    }

    @Operation(summary = "出库（管理员，库存不足拒绝）")
    @PostMapping("/{id}/stock-out")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<ConsumableStockVO> stockOut(@PathVariable Long id,
                                              @Valid @RequestBody ConsumableDTO.StockChange dto) {
        return Result.success(consumables.stockOut(id, dto));
    }

    @Operation(summary = "耗材流水（管理员）")
    @GetMapping("/{id}/movements")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<ConsumableMovementVO>> movements(@PathVariable Long id) {
        return Result.success(consumables.movements(id));
    }
}
