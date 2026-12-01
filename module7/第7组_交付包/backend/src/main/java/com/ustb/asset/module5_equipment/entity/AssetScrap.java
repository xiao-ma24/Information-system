package com.ustb.asset.module5_equipment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 资产报废申请表 ast_asset_scrap
 * <p>
 * 只记录申请与审批，不涉及折旧率、损耗率等计算。
 * 报废通过后把 ast_asset.asset_status 置为 '3'。
 */
@Data
@TableName("ast_asset_scrap")
public class AssetScrap {

    /** 报废记录编号 */
    @TableId(type = IdType.AUTO)
    private Long scrapId;

    /** 资产编号；FK → ast_asset.asset_id */
    private String assetId;

    /** 申请人工号；FK → ast_employee.emp_id */
    private String applyEmpId;

    /** 申请时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTime;

    /** 报废原因 */
    private String scrapReason;

    /** 审核状态：'0' 待审核，'1' 已通过，'2' 已驳回 */
    private String auditStatus;

    /** 审批人工号 */
    private String auditorId;

    /** 审批时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;

    /** 审批意见 */
    private String auditOpinion;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}