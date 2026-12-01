package com.lab.reservation.entity.maintenance;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fault_action_log")
public class FaultActionLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long faultId;
    private String action;
    private String fromStatus;
    private String toStatus;
    private String note;
    private Long operatorId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
