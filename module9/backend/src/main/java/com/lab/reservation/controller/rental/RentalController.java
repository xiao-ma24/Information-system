package com.lab.reservation.controller.rental;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.rental.RentalDTO;
import com.lab.reservation.service.rental.RentalService;
import com.lab.reservation.vo.rental.RentalVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

@Tag(name = "校外租借", description = "校外机构租借登记、费用登记、交接与归还")
@Validated
@RestController
@RequestMapping("/rentals")
@RequiredArgsConstructor
public class RentalController {

    private final RentalService rentalService;

    @Operation(summary = "办理校外租借", description = "仅管理员；创建 external 来源预约并登记租借合同")
    @PostMapping
    public Result<RentalVO> create(@Valid @RequestBody RentalDTO.Create request) {
        return Result.success(rentalService.create(request));
    }

    @Operation(summary = "租借记录列表", description = "仅管理员；支持日期、机构/合同关键字、费用状态、租借状态筛选")
    @GetMapping
    public Result<PageResult<RentalVO>> list(
            @Parameter(description = "预约日期(YYYY-MM-DD)") @RequestParam(required = false) String date,
            @Parameter(description = "机构或合同号关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "费用状态 unpaid/paid/refunded") @RequestParam(required = false) String paymentStatus,
            @Parameter(description = "租借状态 submitted/handed_over/returned/cancelled") @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        RentalDTO.Query query = new RentalDTO.Query();
        query.setDate(date);
        query.setKeyword(keyword);
        query.setPaymentStatus(paymentStatus);
        query.setStatus(status);
        query.setPage(page);
        query.setSize(size);
        return Result.success(rentalService.list(query));
    }

    @Operation(summary = "租借详情", description = "仅管理员；返回租借记录及关联预约当前场地日期时段")
    @GetMapping("/{id}")
    public Result<RentalVO> detail(@Parameter(description = "租借ID") @PathVariable Long id) {
        return Result.success(rentalService.detail(id));
    }

    @Operation(summary = "登记费用状态", description = "unpaid→paid，paid→refunded；仅登记状态和备注，不实际扣款")
    @PutMapping("/{id}/payment")
    public Result<RentalVO> updatePayment(@PathVariable Long id,
                                          @Valid @RequestBody RentalDTO.Payment request) {
        return Result.success(rentalService.updatePayment(id, request));
    }

    @Operation(summary = "租借交接", description = "要求预约已审批、已付款且处于使用窗口；调用公共签到")
    @PostMapping("/{id}/handover")
    public Result<RentalVO> handover(@PathVariable Long id,
                                     @Valid @RequestBody RentalDTO.Handover request) {
        return Result.success(rentalService.handover(id, request));
    }

    @Operation(summary = "租借归还", description = "填写归还单号和可选问题单号；调用公共签退")
    @PostMapping("/{id}/return")
    public Result<RentalVO> returnRental(@PathVariable Long id,
                                         @Valid @RequestBody RentalDTO.Return request) {
        return Result.success(rentalService.returnRental(id, request));
    }

    @Operation(summary = "提交改期申请", description = "未交接且原预约已审批；复用公共改期审批流程")
    @PostMapping("/{id}/reschedules")
    public Result<Void> reschedule(@PathVariable Long id,
                                   @Valid @RequestBody RescheduleDTO.Create request) {
        rentalService.reschedule(id, request);
        return Result.success();
    }

    @Operation(summary = "取消租借", description = "仅 submitted 状态可取消；调用公共取消，费用退款另行登记")
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        rentalService.cancel(id);
        return Result.success();
    }
}
