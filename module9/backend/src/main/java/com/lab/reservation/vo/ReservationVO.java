package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "预约信息")
public class ReservationVO {
    @Schema(description = "预约ID", example = "1")
    private Long id;
    @Schema(description = "预约用户ID", example = "1")
    private Long userId;
    @Schema(description = "预约用户姓名", example = "张三")
    private String userName;
    @Schema(description = "申请人学号/工号", example = "S20230101")
    private String applicantNo;
    @Schema(description = "申请人年级（学生）", example = "3")
    private Integer applicantGrade;
    @Schema(description = "申请人角色(student/teacher/admin)", example = "student")
    private String applicantRole;
    @Schema(description = "实验室ID", example = "1")
    private Long labId;
    private String sourceType;
    private String courseName;
    private String courseTeacher;
    private Integer weekNo;
    private Long equipmentId;
    @Schema(description = "设备名称", example = "光谱分析仪")
    private String equipmentName;
    @Schema(description = "实验室名称", example = "光学实验室")
    private String labName;
    @Schema(description = "预约日期", example = "2026-03-01")
    private String date;
    @Schema(description = "开始时间", example = "09:00")
    private String startTime;
    @Schema(description = "结束时间", example = "11:00")
    private String endTime;
    @Schema(description = "使用目的", example = "毕业设计实验")
    private String purpose;
    @Schema(description = "参与人数", example = "3")
    private Integer participants;
    @Schema(description = "备注")
    private String remark;
    @Schema(description = "指导教师/使用责任人")
    private String advisor;
    @Schema(description = "设备需求说明")
    private String equipmentRequirement;
    @Schema(description = "预约状态(pending/approved/rejected/cancelled/completed/in-use)", example = "pending")
    private String status;
    @Schema(description = "审核人ID")
    private Long reviewerId;
    @Schema(description = "审核人姓名")
    private String reviewerName;
    @Schema(description = "审核意见")
    private String reviewComment;
    @Schema(description = "创建时间", example = "2026-01-01 00:00:00")
    private String createdAt;
    @Schema(description = "更新时间", example = "2026-01-01 00:00:00")
    private String updatedAt;
}
