package com.ustb.asset.module4_venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 教学场地借用表 ast_borrow
 * <p>
 * 依据《系统数据字典统一版》G07 定义。
 * room_id 指向 aca_room（场地主数据），emp_id 指向人员表。
 */
@Data
@TableName("ast_borrow")
public class Borrow {

    /** 借用单号（主键，自增） */
    @TableId(type = IdType.AUTO)
    private Long borrowId;

    /** 场地编号；FK → aca_room.room_id */
    private String roomId;

    /** 申请人工号；FK → ast_employee.emp_id */
    private String empId;

    /** 借用日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate borrowDate;

    /** 开始时间 */
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime timeStart;

    /** 结束时间 */
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime timeEnd;

    /** 使用人数 */
    private Integer personNum;

    /** 用途 */
    private String purpose;

    /** 审核状态：0待审 1通过 2退回 */
    private String auditStatus;

    /** 退回原因（仅审核状态为 2 时填写） */
    private String rejectReason;

    /** 审核人工号 */
    private String auditorId;
}