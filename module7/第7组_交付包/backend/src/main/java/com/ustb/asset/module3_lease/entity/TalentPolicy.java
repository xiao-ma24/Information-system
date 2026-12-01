package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("t_talent_policy")
public class TalentPolicy {

    @TableId(type = com.baomidou.mybatisplus.annotation.IdType.INPUT)
    private String talentLevel;
    private String levelName;
    private String conditionDesc;
    private BigDecimal subsidy;
    private String houseArea;
    private Integer priority;
}
