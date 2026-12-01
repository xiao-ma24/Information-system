package com.ustb.mis.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * credit_apply 实体（对应数据字典中的业务表）。
 */
@Data
@TableName("aca_credit_apply")
public class CreditApply {
    @TableId(type = IdType.INPUT)
    private String applyId;
    @JsonProperty("stuId")
    private String studentId;
    private String fromMajor;
    private String toMajor;
    private LocalDate applyDate;
    private BigDecimal applyCredit;
    private String collegeOpinion;
    private String auditStatus;
    private String approver;
    private String auditOpinion;
    private LocalDate auditDate;
}
