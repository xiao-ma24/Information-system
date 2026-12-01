package com.lab.reservation.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("lab_software")
public class Software {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private String version;
    private String category;
    private String features;
    private String publisher;
    private String vendorContact;
    private String vendorPhone;
    private String licenseType;
    private LocalDate lastUpdatedDate;
    private LocalDate nextUpdateDate;
    private String status;
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
