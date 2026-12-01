package com.lab.reservation.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("usage_record")
public class UsageRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reservationId;
    private Long labId;
    private Long equipmentId;
    private Long userId;
    private LocalDateTime checkInTime;
    private LocalDateTime checkOutTime;
    private String actualUsage;

    @TableField("`condition`")
    private String condition;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
