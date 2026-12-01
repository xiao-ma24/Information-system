package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "订单事件(时间线节点)")
public class OrderEventVO {
    @Schema(description = "操作类型(CREATE/APPROVE/REJECT/CHECK_IN/CHECK_OUT/CANCEL)", example = "CREATE")
    private String action;
    @Schema(description = "操作人", example = "张三")
    private String operator;
    @Schema(description = "操作备注")
    private String comment;
    @Schema(description = "操作时间", example = "2026-01-01 09:00:00")
    private String timestamp;
}
