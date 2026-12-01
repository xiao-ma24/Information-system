package com.lab.reservation.entity.maintenance;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fault_report")
public class FaultReport {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long equipmentId;
    private Long reporterId;
    private String description;
    private String severity;
    private String status;
    private String vendor;
    private String repairNote;
    private String acceptanceNote;
    private Long closureId;
    private Long stateRecordId;
    private Long handlerId;
    private LocalDateTime handledAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
