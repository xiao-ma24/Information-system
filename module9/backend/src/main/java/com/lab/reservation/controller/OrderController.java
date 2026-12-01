package com.lab.reservation.controller;

import com.lab.reservation.common.Result;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.vo.OrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "订单管理", description = "预约订单查询，包括按订单ID和预约ID查询订单详情")
@RestController
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "获取订单详情", description = "根据订单ID获取订单详情及时间线")
    @GetMapping("/orders/{id}")
    public Result<OrderVO> getOrder(@Parameter(description = "订单ID") @PathVariable Long id) {
        return Result.success(orderService.getOrder(id));
    }

    @Operation(summary = "根据预约获取订单", description = "根据预约ID获取对应的订单详情")
    @GetMapping("/reservations/{reservationId}/order")
    public Result<OrderVO> getOrderByReservation(
            @Parameter(description = "预约ID") @PathVariable Long reservationId) {
        return Result.success(orderService.getOrderByReservation(reservationId));
    }
}
