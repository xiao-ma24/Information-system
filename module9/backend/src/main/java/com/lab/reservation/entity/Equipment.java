package com.lab.reservation.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("equipment")
public class Equipment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String assetId;
    private String name;
    private String model;
    private String serialNumber;
    private String category;
    private String department;
    private Long labId;
    private String status;
    private String description;
    private String image;
    private String manufacturer;
    private String vendorContact;
    private String vendorPhone;
    private LocalDate purchaseDate;
    private Integer serviceLifeYears;
    private BigDecimal value;
    private String manualUrl;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
