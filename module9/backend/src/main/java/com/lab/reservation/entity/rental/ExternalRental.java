package com.lab.reservation.entity.rental;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 校外租借业务记录，占用事实仍由 reservation 表保存。 */
@Data
@TableName("external_rental")
public class ExternalRental {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reservationId;
    private String externalOrg;
    private String contactName;
    private String contactPhone;
    private String contractNo;
    private BigDecimal amount;
    private String paymentStatus;
    private String paymentRemark;
    private String incomeNo;
    private String incomeItem;
    private String payerId;
    private BigDecimal receivedAmount;
    private java.time.LocalDate incomeDate;
    private String financeAuditStatus;
    private String voucherNo;
    private String subjectCode;
    private String handoverNo;
    private String returnNo;
    private String issueNo;
    private String status;
    private Long createdBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
