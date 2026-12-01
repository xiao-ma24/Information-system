package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "信用积分变动记录")
public class CreditRecordVO {
    @Schema(description = "记录ID", example = "1")
    private Long id;
    @Schema(description = "用户ID", example = "1")
    private Long userId;
    @Schema(description = "积分变动值(正数为增加，负数为扣除)", example = "10")
    private Integer change;
    @Schema(description = "变动原因", example = "按时完成设备使用")
    private String reason;
    @Schema(description = "变动时间", example = "2026-01-01 09:00:00")
    private String createdAt;
}
