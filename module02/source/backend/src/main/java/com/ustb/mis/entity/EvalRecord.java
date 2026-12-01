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
 * eval_record 实体（对应数据字典中的业务表）。
 */
@Data
@TableName("aca_eval_record")
public class EvalRecord {
    @TableId(type = IdType.INPUT)
    private String recordId;
    private String planId;
    private String tcId;
    @JsonProperty("stuId")
    private String studentId;
    private BigDecimal score;
    private String itemScore;
    private String comment;
    private String validFlag;
    @JsonProperty("submitTime")
    private LocalDateTime submittedAt;
}
