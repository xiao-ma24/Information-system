package com.lab.reservation.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lab")
public class Lab {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String labCode;
    private String assetRoomId;
    private String scheduleRoomId;
    private String orgId;
    private String name;
    private String department;
    private String location;
    private String building;
    private Integer floor;
    private String roomNumber;
    private Long managerId;
    private Integer capacity;
    private String openTime;
    private String closeTime;
    private String description;
    private String softwareFeatures;
    private String image;
    private String status;
    private String labType;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
