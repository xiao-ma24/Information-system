package com.lab.reservation.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lab_software_rel")
public class LabSoftwareRel {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long labId;
    private Long softwareId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
