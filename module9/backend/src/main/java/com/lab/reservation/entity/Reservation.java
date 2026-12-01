package com.lab.reservation.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("reservation")
public class Reservation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long labId;
    private String sourceType;
    private String courseName;
    private String courseTeacher;
    private Integer weekNo;
    private Long equipmentId;
    private LocalDate date;
    private String startTime;
    private String endTime;
    private String purpose;
    private Integer participants;
    private String remark;
    private String advisor;
    private String equipmentRequirement;
    private String status;
    private Long reviewerId;
    private String reviewComment;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
