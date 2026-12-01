package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_talent")
public class TalentInfo {

    @TableId(type = IdType.AUTO)
    private Long talentId;
    private String empId;
    private String empName;
    private Integer gender;
    private Integer birthYear;
    private String education;
    private String degree;
    private String gradSchool;
    private String major;
    private String titleLevel;
    private String talentLevel;
    private Integer hireType;
    private LocalDate applyDate;
    private Integer verifyStatus;
    private String verifyBy;
    private LocalDateTime verifyTime;
    private String verifyRemark;
    private BigDecimal subsidy;
    private Integer contractYears;
    private LocalDateTime createTime;
}
