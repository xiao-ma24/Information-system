package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "订单信息")
public class OrderVO {
    @Schema(description = "订单ID", example = "1")
    private Long id;
    @Schema(description = "关联预约ID", example = "1")
    private Long reservationId;
    @Schema(description = "用户ID", example = "1")
    private Long userId;
    @Schema(description = "用户姓名", example = "张三")
    private String userName;
    @Schema(description = "设备ID", example = "1")
    private Long labId;
    private String labName;
    private String sourceType;
    private Long equipmentId;
    @Schema(description = "设备名称", example = "光谱分析仪")
    private String equipmentName;
    @Schema(description = "订单状态", example = "ACTIVE")
    private String status;
    @Schema(description = "订单时间线事件列表")
    private List<OrderEventVO> timeline;
    @Schema(description = "创建时间", example = "2026-01-01 00:00:00")
    private String createdAt;
}
