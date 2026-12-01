package com.lab.reservation.controller.maintenance;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.maintenance.MaterialRequestDTO;
import com.lab.reservation.service.maintenance.MaterialRequestService;
import com.lab.reservation.vo.maintenance.MaterialRequestVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

@Tag(name = "日常运维-物资申请", description = "用户提交/撤回，管理员登记单号并闭环")
@Validated
@RestController
@RequestMapping("/maintenance/material-requests")
@RequiredArgsConstructor
public class MaterialRequestController {

    private final MaterialRequestService requests;

    @Operation(summary = "提交物资申请（教师/管理员）")
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public Result<MaterialRequestVO> submit(@Valid @RequestBody MaterialRequestDTO.Submit dto) {
        return Result.success(requests.submit(dto));
    }

    @Operation(summary = "我的物资申请（教师/管理员）")
    @GetMapping("/mine")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public Result<PageResult<MaterialRequestVO>> mine(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(requests.listMine(status, page, size));
    }

    @Operation(summary = "全部物资申请（管理员）")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<MaterialRequestVO>> all(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(requests.listAll(status, page, size));
    }

    @Operation(summary = "撤回未处理的物资申请（本人）")
    @PostMapping("/{id}/withdraw")
    public Result<MaterialRequestVO> withdraw(@PathVariable Long id) {
        return Result.success(requests.withdraw(id));
    }

    @Operation(summary = "登记外部单号（管理员）")
    @PostMapping("/{id}/link")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<MaterialRequestVO> link(@PathVariable Long id,
                                          @Valid @RequestBody MaterialRequestDTO.Link dto) {
        return Result.success(requests.link(id, dto));
    }

    @Operation(summary = "同意发放库存物资（管理员，自动扣减库存）")
    @PostMapping("/{id}/issue")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<MaterialRequestVO> issue(@PathVariable Long id,
                                           @RequestBody(required = false) MaterialRequestDTO.Complete dto) {
        return Result.success(requests.issue(id, dto != null ? dto.getResultNote() : null));
    }

    @Operation(summary = "完成物资申请（管理员）")
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<MaterialRequestVO> complete(@PathVariable Long id,
                                              @Valid @RequestBody MaterialRequestDTO.Complete dto) {
        return Result.success(requests.complete(id, dto));
    }
}
