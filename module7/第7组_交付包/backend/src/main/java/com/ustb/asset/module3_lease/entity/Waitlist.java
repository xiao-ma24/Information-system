package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 周转住房轮候排队表 t_waitlist
 * <p>
 * 按新建的表结构调整：增加 empName、hopeFloor、hopeType、priority、createTime。
 */
@Data
@TableName("t_waitlist")
public class Waitlist {

    /** 排队编号 */
    @TableId(type = IdType.AUTO)
    private Long waitId;

    /** 申请人工号 */
    private String empId;

    /** 申请人姓名 */
    private String empName;

    /** 申请日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate applyDate;

    /** 意向楼层 */
    private Integer hopeFloor;

    /** 意向房型 */
    private String hopeType;

    /** 优先级 */
    private Integer priority;

    /** 状态：1 排队中，2 已分配，3 已取消 */
    private String waitStatus;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 兼容同学代码：status 别名 */
    public Integer getStatus() {
        if (waitStatus == null || waitStatus.isBlank()) {
            return 1;
        }
        try {
            return Integer.parseInt(waitStatus.trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    /** 兼容同学代码：status 别名 */
    public void setStatus(Integer status) {
        this.waitStatus = status == null ? "1" : String.valueOf(status);
    }
}