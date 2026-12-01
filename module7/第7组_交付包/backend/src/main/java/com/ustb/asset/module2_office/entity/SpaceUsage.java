package com.ustb.asset.module2_office.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;

/**
 * 空间使用登记表 ast_space_usage
 * <p>
 * 办公用房与工位共用这张表，通过 usage_type 区分：
 * 1 用房分配  2 工位分配
 */
@Data
@TableName("ast_space_usage")
public class SpaceUsage {

    /** 登记编号（主键，自增） */
    @TableId(type = IdType.AUTO)
    private Long usageId;

    /** 空间编号；FK → aca_room.room_id */
    private String roomId;

    /** 使用人工号；FK → ast_employee.emp_id */
    private String empId;

    /** 使用类型：1用房分配 2工位分配 */
    private Integer usageType;

    /** 占用起始日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;

    /** 占用终止日期，NULL 表示仍在占用 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;

    /** 使用状态：1占用中 2已退回 */
    private String usageStatus;

    /** 经办人工号 */
    private String operatorId;
}