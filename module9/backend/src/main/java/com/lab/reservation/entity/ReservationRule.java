package com.lab.reservation.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("reservation_rule")
public class ReservationRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private Long equipmentId;
    private Long labId;
    private String targetRole;
    private Integer maxDuration;
    private Integer maxAdvanceDays;
    private Integer minCancelHours;
    private Integer maxActiveReservations;
    private Integer priority;
    private Integer minCreditScore;
    private Boolean enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
