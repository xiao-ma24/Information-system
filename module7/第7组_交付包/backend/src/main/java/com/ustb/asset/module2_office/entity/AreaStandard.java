package com.ustb.asset.module2_office.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 办公面积标准表 ast_area_standard
 * <p>
 * 按职称配置应配面积，做成可配置的表而不写死在代码里，
 * 便于学校调整政策。
 */
@Data
@TableName("ast_area_standard")
public class AreaStandard {

    /** 标准编号（主键，自增） */
    @TableId(type = IdType.AUTO)
    private Long stdId;

    /** 职称：教授/副教授/讲师/助教/行政 */
    private String standardTitle;

    /** 应配面积（平方米） */
    private BigDecimal requiredArea;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validFrom;

    /** 备注 */
    private String remark;
}