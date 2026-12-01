package com.ustb.asset.module2_office.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 超标计费表 ast_over_area_fee
 * <p>
 * 保存计费结果，同时保留计算当时的快照（职称、应配面积、单价），
 * 便于日后追溯，即使政策调整也不影响历史账单。
 */
@Data
@TableName("ast_over_area_fee")
public class OverAreaFee {

    /** 计费单号（主键，自增） */
    @TableId(type = IdType.AUTO)
    private Long feeId;

    /** 登记编号；关联 ast_space_usage.usage_id */
    private Long usageId;

    /** 工号 */
    private String empId;

    /** 计费时职称（快照） */
    private String titleAtTime;

    /** 适用的面积标准版本ID；关联 ast_area_standard.std_id，便于审计追溯 */
    private Long standardId;

    /** 实际建筑面积（快照） */
    private BigDecimal actualArea;

    /** 应配面积（快照） */
    private BigDecimal requiredArea;

    /** 超标面积 = max(实际 - 应配, 0) */
    private BigDecimal excessArea;

    /** 超标单价（元/平米·年） */
    private BigDecimal unitPrice;

    /** 应缴金额 = 超标面积 × 单价 */
    private BigDecimal amount;

    /** 计费年度 */
    private Integer feeYear;

    /** 缴费状态：0未缴 1已缴 */
    private String payStatus;

    /**
     * 是否锁定：0 否，1 是。
     * <p>
     * 已缴账单自动锁定，批量计费时跳过，避免「钱已收、账却变了」。
     */
    private String locked;

    /** 实际缴费时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime payTime;
}