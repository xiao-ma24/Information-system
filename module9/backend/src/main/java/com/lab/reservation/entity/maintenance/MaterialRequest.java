package com.lab.reservation.entity.maintenance;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("material_request")
public class MaterialRequest {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long requesterId;
    private String itemName;
    private Integer quantity;
    private String purpose;
    private String status;
    private String externalOrderNo;
    private String resultNote;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
