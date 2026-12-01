package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.RuleDTO;
import com.lab.reservation.service.RuleService;
import com.lab.reservation.vo.RuleVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@Tag(name = "预约规则管理", description = "设备预约规则的增删改查、启用/禁用切换等接口")
@Validated
@RestController
@RequestMapping("/rules")
@RequiredArgsConstructor
public class RuleController {

    private final RuleService ruleService;

    @Operation(summary = "获取规则列表", description = "分页查询预约规则列表")
    @GetMapping
    public Result<PageResult<RuleVO>> getRuleList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(ruleService.getRuleList(page, size));
    }

    @Operation(summary = "获取规则详情", description = "根据规则ID获取规则详细信息")
    @GetMapping("/{id}")
    public Result<RuleVO> getRule(@Parameter(description = "规则ID") @PathVariable Long id) {
        return Result.success(ruleService.getRule(id));
    }

    @Operation(summary = "创建规则(管理员)", description = "创建新的预约规则，需要 ADMIN 角色")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<RuleVO> createRule(@RequestBody @Valid RuleDTO.CreateRequest request) {
        return Result.success(ruleService.createRule(request));
    }

    @Operation(summary = "更新规则(管理员)", description = "更新指定预约规则的信息，需要 ADMIN 角色")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<RuleVO> updateRule(@Parameter(description = "规则ID") @PathVariable Long id,
                                      @RequestBody @Valid RuleDTO.CreateRequest request) {
        return Result.success(ruleService.updateRule(id, request));
    }

    @Operation(summary = "删除规则(管理员)", description = "删除指定预约规则，需要 ADMIN 角色")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> deleteRule(@Parameter(description = "规则ID") @PathVariable Long id) {
        ruleService.deleteRule(id);
        return Result.success();
    }

    @Operation(summary = "切换规则状态(管理员)", description = "启用或禁用指定的预约规则，需要 ADMIN 角色")
    @PatchMapping("/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> toggleRule(@Parameter(description = "规则ID") @PathVariable Long id,
                                    @RequestBody RuleDTO.ToggleRequest request) {
        ruleService.toggleRule(id, request.getEnabled());
        return Result.success();
    }
}
