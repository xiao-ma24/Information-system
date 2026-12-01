package com.lab.reservation.vo.rental;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/** 租借记录及关联预约的当前场地信息，不复制第二套占用事实。 */
@Data
@Schema(description = "校外租借记录")
public class RentalVO {

    private Long id;
    private Long reservationId;

    @Schema(description = "校外机构")
    private String externalOrg;
    private String contactName;
    private String contactPhone;
    private String contractNo;
    private BigDecimal amount;
    @Schema(description = "费用状态 unpaid/paid/refunded")
    private String paymentStatus;
    private String paymentRemark;
    @Schema(description = "财务收入记录编号(SF+年份+流水号)")
    private String incomeNo;
    @Schema(description = "财务收入项目")
    private String incomeItem;
    @Schema(description = "缴款单位编码")
    private String payerId;
    @Schema(description = "财务实收确认金额")
    private BigDecimal receivedAmount;
    @Schema(description = "财务收入确认日")
    private String incomeDate;
    @Schema(description = "财务审核状态：待审/已审/退回")
    private String financeAuditStatus;
    @Schema(description = "财务凭证号")
    private String voucherNo;
    @Schema(description = "财务入账科目")
    private String subjectCode;
    private String handoverNo;
    private String returnNo;
    private String issueNo;
    @Schema(description = "租借状态 submitted/handed_over/returned/cancelled")
    private String status;

    private Long createdBy;
    private String createdByName;
    private String createdAt;
    private String updatedAt;

    @Schema(description = "关联预约状态，根占用状态以 reservation 为准")
    private String reservationStatus;
    private Long labId;
    private String labName;
    private Long equipmentId;
    private String equipmentName;
    private String date;
    private String startTime;
    private String endTime;
    private String purpose;
    private Integer participants;
    private String sourceType;
}
