package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "预约规则信息")
public class RuleVO {
    @Schema(description = "规则ID", example = "1")
    private Long id;
    @Schema(description = "规则名称", example = "学生通用预约规则")
    private String name;
    @Schema(description = "关联设备ID(空表示全局规则)")
    private Long equipmentId;
    @Schema(description = "关联实验室ID(空表示全局规则)")
    private Long labId;
    @Schema(description = "目标角色(STUDENT/TEACHER/ALL)", example = "STUDENT")
    private String targetRole;
    @Schema(description = "最大预约时长(小时)", example = "4")
    private Integer maxDuration;
    @Schema(description = "最大提前预约天数", example = "7")
    private Integer maxAdvanceDays;
    @Schema(description = "最小取消提前小时数", example = "2")
    private Integer minCancelHours;
    @Schema(description = "最大同时有效预约数", example = "3")
    private Integer maxActiveReservations;
    @Schema(description = "规则优先级(数字越大优先级越高)", example = "10")
    private Integer priority;
    @Schema(description = "最低信用积分要求", example = "60")
    private Integer minCreditScore;
    @Schema(description = "是否启用", example = "true")
    private Boolean enabled;
    @Schema(description = "创建时间", example = "2026-01-01 00:00:00")
    private String createdAt;
}
