package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("ast_rent_tier")
public class RentTier {

    @TableId(type = IdType.AUTO)
    private Long tierId;
    private Integer yearFrom;
    private Integer yearTo;
    private BigDecimal coefficient;
    private Integer vsMarket;
    private String remark;
}
