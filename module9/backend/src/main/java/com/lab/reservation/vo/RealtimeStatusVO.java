package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "设备实时状态")
public class RealtimeStatusVO {
    @Schema(description = "设备ID", example = "1")
    private Long equipmentId;
    @Schema(description = "设备名称", example = "光谱分析仪")
    private String equipmentName;
    @Schema(description = "当前状态(IDLE/IN_USE/MAINTENANCE)", example = "IDLE")
    private String status;
    @Schema(description = "当前使用者", example = "张三")
    private String currentUser;
    @Schema(description = "预计结束时间", example = "11:00")
    private String estimatedEndTime;
}
