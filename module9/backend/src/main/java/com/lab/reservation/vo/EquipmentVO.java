package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "设备信息")
public class EquipmentVO {
    @Schema(description = "设备ID", example = "1")
    private Long id;
    @Schema(description = "固定资产主键", example = "AS0000000000000001")
    private String assetId;
    @Schema(description = "设备名称", example = "光谱分析仪")
    private String name;
    @Schema(description = "设备型号", example = "SP-2000")
    private String model;
    @Schema(description = "序列号", example = "SN20240001")
    private String serialNumber;
    @Schema(description = "设备分类", example = "分析仪器")
    private String category;
    @Schema(description = "归属学院", example = "计算机科学与技术学院")
    private String department;
    @Schema(description = "所属实验室ID", example = "1")
    private Long labId;
    @Schema(description = "所属实验室名称", example = "物理实验室A")
    private String labName;
    @Schema(description = "设备状态(available/in-use/maintenance/scrapped)", example = "available")
    private String status;
    @Schema(description = "设备描述")
    private String description;
    @Schema(description = "设备图片URL")
    private String image;
    @Schema(description = "生产厂家")
    private String manufacturer;
    private String vendorContact;
    private String vendorPhone;
    @Schema(description = "购买日期", example = "2024-01-15")
    private String purchaseDate;
    private Integer serviceLifeYears;
    private String replacementDueDate;
    private Integer daysUntilReplacement;
    private Boolean replacementAlert;
    @Schema(description = "设备价值", example = "50000.00")
    private BigDecimal value;
    @Schema(description = "使用手册URL")
    private String manualUrl;
    @Schema(description = "创建时间", example = "2026-01-01 00:00:00")
    private String createdAt;
}
