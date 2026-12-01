package com.lab.reservation.controller;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.SoftwareDTO;
import com.lab.reservation.service.SoftwareService;
import com.lab.reservation.vo.SoftwareVO;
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

@Tag(name = "软件资产管理", description = "实验室专业软件管理、发行商联系信息与更新预警")
@Validated
@RestController
@RequestMapping("/software")
@RequiredArgsConstructor
public class SoftwareController {

    private final SoftwareService softwareService;

    @Operation(summary = "软件列表")
    @GetMapping
    public Result<PageResult<SoftwareVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean dueOnly,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return Result.success(softwareService.getSoftwareList(keyword, category, dueOnly, page, size));
    }

    @Operation(summary = "待更新软件预警列表")
    @GetMapping("/due-updates")
    public Result<List<SoftwareVO>> dueUpdates() {
        return Result.success(softwareService.getDueUpdates());
    }

    @Operation(summary = "软件详情")
    @GetMapping("/{id}")
    public Result<SoftwareVO> detail(@PathVariable Long id) {
        return Result.success(softwareService.getSoftwareDetail(id));
    }

    @Operation(summary = "新建软件档案")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<SoftwareVO> create(@Valid @RequestBody SoftwareDTO.CreateRequest request) {
        return Result.success(softwareService.createSoftware(request));
    }

    @Operation(summary = "更新软件档案")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<SoftwareVO> update(@PathVariable Long id, @Valid @RequestBody SoftwareDTO.CreateRequest request) {
        return Result.success(softwareService.updateSoftware(id, request));
    }

    @Operation(summary = "完成软件版本更新登记")
    @PostMapping("/{id}/complete-update")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<SoftwareVO> completeUpdate(@PathVariable Long id,
                                             @Valid @RequestBody SoftwareDTO.CompleteUpdateRequest request) {
        return Result.success(softwareService.completeUpdate(id, request));
    }

    @Operation(summary = "删除软件档案")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        softwareService.deleteSoftware(id);
        return Result.success(null);
    }
}
