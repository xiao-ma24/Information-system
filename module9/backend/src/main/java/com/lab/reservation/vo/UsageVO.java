package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "设备使用记录")
public class UsageVO {
    @Schema(description = "记录ID", example = "1")
    private Long id;
    @Schema(description = "关联预约ID", example = "1")
    private Long reservationId;
    @Schema(description = "设备ID", example = "1")
    private Long labId;
    private String labName;
    private Long equipmentId;
    @Schema(description = "设备名称", example = "光谱分析仪")
    private String equipmentName;
    @Schema(description = "使用者ID", example = "1")
    private Long userId;
    @Schema(description = "使用者姓名", example = "张三")
    private String userName;
    @Schema(description = "签到时间", example = "2026-01-01 09:00:00")
    private String checkInTime;
    @Schema(description = "签退时间", example = "2026-01-01 11:00:00")
    private String checkOutTime;
    @Schema(description = "实际使用时长")
    private String actualUsage;
    @Schema(description = "设备使用后状况", example = "正常")
    private String condition;
    @Schema(description = "备注")
    private String remark;
}
