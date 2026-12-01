package com.ustb.asset.module4_venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 固定资产台账 ast_asset
 * <p>
 * 公共主数据，四类空间资源的家具、构筑物台账。
 */
@Data
@TableName("ast_asset")
public class Asset {

    /** 资产ID（主键） */
    @TableId(type = IdType.INPUT)
    private String assetId;

    /** 资产编号（业务编号，唯一） */
    private String assetNo;

    /** 资产名称 */
    private String assetName;

    /** 资产类别：5家具 6构筑物 */
    private Integer assetType;

    /** 资产分类编码 */
    private String assetCategory;

    /** 规格型号 */
    private String spec;

    /** 计量单位 */
    private String unit;

    /** 数量 */
    private Integer quantity;

    /** 原值 */
    private BigDecimal origValue;

    /** 购置金额 */
    private BigDecimal purchaseAmount;

    /** 购置日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    /** 所属部门；FK → ast_organization.org_id */
    private String orgId;

    /** 保管人工号 */
    private String custodianEmpId;

    /** 存放场地；FK → aca_room.room_id */
    private String roomId;

    /** 资产状态：1在用 2闲置 3报废 */
    private String assetStatus;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}