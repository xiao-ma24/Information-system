package com.lab.reservation.entity.maintenance;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("consumable_stock")
public class ConsumableStock {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String materialCode;
    private String name;
    private String unit;
    private Integer quantity;
    private Integer warningThreshold;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
