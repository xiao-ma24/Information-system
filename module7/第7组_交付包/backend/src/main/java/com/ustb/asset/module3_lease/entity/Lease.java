package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 周转房租约表 ast_lease
 * <p>
 * 本组原始表结构字段较少，已按周转住房模块需要补齐：
 * lease_no、checkout_note、create_time。
 * <p>
 * 与同学原版的字段差异：
 * <ul>
 *   <li>原 t_lease.space_id → 本表 room_id</li>
 *   <li>原 t_lease.lease_status 为 TINYINT → 本表为 CHAR(2)，取值 '1' / '2' / '3'</li>
 * </ul>
 */
@Data
@TableName("ast_lease")
public class Lease {

    /** 租约编号（主键，自增） */
    @TableId(type = IdType.AUTO)
    private Long leaseId;

    /** 租约业务编号，如 L20260001 */
    private String leaseNo;

    /** 房源编号；关联 aca_room.room_id（对应原 t_lease.space_id） */
    private String roomId;

    /** 承租人工号；关联 ast_employee.emp_id */
    private String empId;

    /** 入住日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate checkInDate;

    /** 退租日期，空表示在租 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate checkOutDate;

    /** 租约状态：'1' 在租，'2' 已退租，'3' 已到期（本表用 CHAR(2)） */
    private String leaseStatus;

    /** 退租验房情况记录 */
    private String checkoutNote;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    // ==================== 兼容同学代码 ====================

    /** 兼容原 t_lease.space_id 的读法（内部即 roomId） */
    public String getSpaceId() {
        return this.roomId;
    }

    /** 兼容原 t_lease.space_id 的写法（内部即 roomId） */
    public void setSpaceId(String spaceId) {
        this.roomId = spaceId;
    }

    /**
     * 兼容原 t_lease.lease_status 为 Integer 的写法。
     * 本表用 CHAR(2) 存储，这里做转换。
     */
    public Integer getLeaseStatusInt() {
        if (leaseStatus == null || leaseStatus.isBlank()) {
            return 1;
        }
        try {
            return Integer.parseInt(leaseStatus.trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    /** 兼容原 t_lease.lease_status 为 Integer 的写法 */
    public void setLeaseStatusInt(Integer status) {
        this.leaseStatus = status == null ? "1" : String.valueOf(status);
    }

    /** 兼容同学代码：setLeaseStatus(Integer) */
    public void setLeaseStatus(Integer status) {
        this.leaseStatus = status == null ? "1" : String.valueOf(status);
    }
}
