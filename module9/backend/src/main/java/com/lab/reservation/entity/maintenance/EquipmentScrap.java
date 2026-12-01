package com.lab.reservation.entity.maintenance;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("equipment_scrap")
public class EquipmentScrap {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long equipmentId;
    private Long stateRecordId;
    private String handoverNo;
    private String reason;
    private Long operatorId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
