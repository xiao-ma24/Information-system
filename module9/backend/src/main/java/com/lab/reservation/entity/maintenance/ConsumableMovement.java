package com.lab.reservation.entity.maintenance;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("consumable_movement")
public class ConsumableMovement {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long stockId;
    private Integer changeQuantity;
    private String reason;
    private Long operatorId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
