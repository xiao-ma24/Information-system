package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 周转住房租金账单表 ast_rent_bill
 * <p>
 * 已按周转住房模块需要补齐：bill_no、base_price、pay_time、create_time。
 * <p>
 * 与同学原版的字段差异：
 * <ul>
 *   <li>原 t_rent_bill.pay_status 为 TINYINT → 本表为 CHAR(2)，取值 '0' / '1'</li>
 * </ul>
 */
@Data
@TableName("ast_rent_bill")
public class RentBill {

    /** 账单编号（主键，自增） */
    @TableId(type = IdType.AUTO)
    private Long billId;

    /** 账单业务编号，如 B20260001 */
    private String billNo;

    /** 租约编号 */
    private Long leaseId;

    /** 账单年度 */
    private Integer billYear;

    /** 适用档位编号 */
    private Long tierId;

    /** 当年租住年限 */
    private Integer leaseYears;

    /** 房屋年基准价（面积 × 市场单价） */
    private BigDecimal basePrice;

    /** 应收租金 */
    private BigDecimal amount;

    /** 缴费状态：'0' 未缴，'1' 已缴（本表用 CHAR(2)） */
    private String payStatus;

    /** 缴费时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime payTime;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    // ==================== 兼容同学代码 ====================

    /** 兼容原 t_rent_bill.pay_status 为 Integer 的读法 */
    public Integer getPayStatusInt() {
        if (payStatus == null || payStatus.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(payStatus.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 兼容原 t_rent_bill.pay_status 为 Integer 的写法 */
    public void setPayStatusInt(Integer status) {
        this.payStatus = status == null ? "0" : String.valueOf(status);
    }

    /** 兼容同学代码：setPayStatus(Integer) */
    public void setPayStatus(Integer status) {
        this.payStatus = status == null ? "0" : String.valueOf(status);
    }
}
