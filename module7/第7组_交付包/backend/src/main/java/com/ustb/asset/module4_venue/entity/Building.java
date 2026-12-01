package com.ustb.asset.module4_venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 楼栋主数据 ast_building
 */
@Data
@TableName("ast_building")
public class Building {

    /** 楼栋ID（主键） */
    @TableId(type = IdType.INPUT)
    private String buildingId;

    /** 楼栋名称 */
    private String buildingName;

    /** 楼栋类型：01教学科研 02行政办公 03实验 04艺术 */
    private String buildingType;

    /** 校区编号 */
    private String campusId;

    /** 楼层数 */
    private Integer floors;

    /** 归口部门；FK → ast_organization.org_id */
    private String orgId;

    /** 地址 */
    private String address;

    /** 状态：1在用 0停用 */
    private String buildingStatus;
}