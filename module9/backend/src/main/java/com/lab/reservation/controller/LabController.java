package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.LabDTO;
import com.lab.reservation.service.LabService;
import com.lab.reservation.vo.LabVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@Tag(name = "实验室管理", description = "实验室的增删改查操作，包括列表查询和详情获取")
@Validated
@RestController
@RequestMapping("/labs")
@RequiredArgsConstructor
public class LabController {

    private final LabService labService;

    @Operation(summary = "获取实验室列表", description = "分页查询实验室列表")
    @GetMapping
    public Result<PageResult<LabVO>> getLabList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(500) int size) {
        return Result.success(labService.getLabList(page, size));
    }

    @Operation(summary = "获取实验室详情", description = "根据实验室ID获取详细信息")
    @GetMapping("/{id}")
    public Result<LabVO> getLabDetail(@Parameter(description = "实验室ID") @PathVariable Long id) {
        return Result.success(labService.getLabDetail(id));
    }

    @Operation(summary = "创建实验室(管理员)", description = "创建新的实验室，需要 ADMIN 角色")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<LabVO> createLab(@RequestBody @Valid LabDTO.CreateRequest request) {
        return Result.success(labService.createLab(request));
    }

    @Operation(summary = "更新实验室(管理员)", description = "更新指定实验室的信息，需要 ADMIN 角色")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<LabVO> updateLab(@Parameter(description = "实验室ID") @PathVariable Long id,
                                   @RequestBody @Valid LabDTO.CreateRequest request) {
        return Result.success(labService.updateLab(id, request));
    }

    @Operation(summary = "删除实验室(管理员)", description = "删除指定实验室，需要 ADMIN 角色")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> deleteLab(@Parameter(description = "实验室ID") @PathVariable Long id) {
        labService.deleteLab(id);
        return Result.success();
    }
}
