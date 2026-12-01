package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("t_market_price")
public class MarketPrice {

    @TableId(type = IdType.AUTO)
    private Long priceId;
    @TableField("district")
    private String region;
    @TableField("effective_year")
    private Integer priceYear;
    private BigDecimal unitPrice;
    private String remark;
}
