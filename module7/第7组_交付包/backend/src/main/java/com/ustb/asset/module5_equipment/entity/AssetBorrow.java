package com.ustb.asset.module5_equipment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资产借用登记表 ast_asset_borrow
 * <p>
 * 分校内借用与校外借用两种：
 * <ul>
 *   <li>校内借用（borrow_scope=2）：教职工本人使用，无需审核，不收费</li>
 *   <li>校外借用（borrow_scope=1）：借给校外单位，需两级审核，按原值比例收租金</li>
 * </ul>
 */
@Data
@TableName("ast_asset_borrow")
public class AssetBorrow {

    /** 借用单号（主键，自增） */
    @TableId(type = IdType.AUTO)
    private Long borrowId;

    /** 资产编号；FK → ast_asset.asset_id */
    private String assetId;

    /** 申请人/校内借用人 工号；FK → ast_employee.emp_id */
    private String empId;

    /** 借用范围：1 校外，2 校内 */
    private String borrowScope;

    /** 校外借用单位名称或个人信息 */
    private String borrowerUnit;

    /** 校外联系人及电话 */
    private String borrowerContact;

    /** 借出日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate borrowDate;

    /** 应归还日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dueDate;

    /** 实际归还日期，NULL 表示未还 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate returnDate;

    /** 借用用途 */
    private String purpose;

    /** 审核状态：0 待初审，1 待终审，2 已通过，3 已驳回 */
    private String auditStatus;

    /** 初审人工号 */
    private String auditor1Id;

    /** 初审时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditor1Time;

    /** 初审意见 */
    private String auditor1Opinion;

    /** 终审人工号 */
    private String auditor2Id;

    /** 终审时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditor2Time;

    /** 终审意见 */
    private String auditor2Opinion;

    /** 驳回原因 */
    private String rejectReason;

    /** 计费天数 */
    private Integer rentDays;

    /** 日费率，占原值的比例，如 0.0030 表示 0.30%/天 */
    private BigDecimal unitPrice;

    /** 时长折扣：1.00 / 0.80 / 0.60 */
    private BigDecimal discount;

    /** 应收租金 */
    private BigDecimal rentAmount;

    /** 租金缴费状态：0 未缴，1 已缴 */
    private String rentPayStatus;

    /** 校外借用合同编号 */
    private String contractNo;

    /** 状态：1 借出中，2 已归还，3 已逾期 */
    private String borrowStatus;

    /** 经办人工号 */
    private String operatorId;

    /** 备注 */
    private String remark;
}