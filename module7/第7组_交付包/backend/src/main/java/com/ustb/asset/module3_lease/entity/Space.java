package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 房源表 aca_room（周转住房专用视图）
 * <p>
 * 适配说明：本组用 aca_room 统一管理四类空间，周转住房是 room_type='03' 的部分。
 * 字段对应关系：
 * <ul>
 *   <li>原 spaceId → room_id</li>
 *   <li>原 building → building_id</li>
 *   <li>原 roomNo → room_number</li>
 *   <li>原 status(Integer) → room_status(CHAR)，'01' 空闲 '02' 占用</li>
 *   <li>原 spaceType(Integer) → room_type(CHAR)，周转住房为 '03'</li>
 * </ul>
 * 面积不在本表，存于 ast_space.area，由 Service 层单独查询。
 */
@Data
@TableName("aca_room")
public class Space {

    /** 房源编号（主键） */
    @TableId(type = IdType.INPUT)
    private String roomId;

    /** 房源名称 */
    private String roomName;

    /** 房间号 */
    private String roomNumber;

    /** 楼栋编号 */
    private String buildingId;

    /** 楼层 */
    private Integer floor;

    /** 归口部门 */
    private String orgId;

    /** 空间类型：'03' 周转住房 */
    private String roomType;

    /** 房源状态：'01' 空闲，'02' 占用 */
    private String roomStatus;

    // ==================== 兼容同学代码的别名 ====================

    /** 兼容原 Space.spaceId → roomId */
    public String getSpaceId() {
        return this.roomId;
    }

    /** 兼容原 Space.spaceId → roomId */
    public void setSpaceId(String spaceId) {
        this.roomId = spaceId;
    }

    /** 兼容原 Space.building → buildingId */
    public String getBuilding() {
        return this.buildingId;
    }

    /** 兼容原 Space.building → buildingId */
    public void setBuilding(String building) {
        this.buildingId = building;
    }

    /** 兼容原 Space.roomNo → roomNumber */
    public String getRoomNo() {
        return this.roomNumber;
    }

    /** 兼容原 Space.roomNo → roomNumber */
    public void setRoomNo(String roomNo) {
        this.roomNumber = roomNo;
    }

    /**
     * 兼容原 Space.status(Integer)。
     * <p>
     * 原系统约定：0 空闲，1 在租，2 维修。
     * 本组 aca_room.room_status 约定：'01' 空闲，'02' 占用。
     * 两者必须正确对应，否则工作台的空置/在租统计会算错。
     */
    public Integer getStatus() {
        return "01".equals(this.roomStatus) ? 0 : 1;
    }

    /** 兼容原 Space.status(Integer)：0 空闲，1 在租 */
    public void setStatus(Integer status) {
        this.roomStatus = (status != null && status == 0) ? "01" : "02";
    }

    /** 兼容原 Space.spaceType(Integer)：3 周转住房 */
    public Integer getSpaceType() {
        return 3;
    }

    // ==================== 本组表没有的字段，给默认值 ====================

    /** 区域：本组表无此字段，返回固定值 */
    public String getRegion() {
        return "海淀区";
    }

    /** 朝向：本组表无此字段 */
    public String getOrientation() {
        return null;
    }

    /** 装修：本组表无此字段 */
    public String getDecoration() {
        return null;
    }

    /** 备注：本组表无此字段 */
    public String getRemark() {
        return null;
    }

    /** 创建时间：本组表无此字段 */
    public java.time.LocalDateTime getCreateTime() {
        return null;
    }

    /** 面积：本组存于 ast_space.area，由 Service 层填充 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private java.math.BigDecimal areaFill;

    /** 面积：本组表无此字段，实际存在 ast_space.area */
    public java.math.BigDecimal getArea() {
        return areaFill == null ? java.math.BigDecimal.ZERO : areaFill;
    }

    /** 面积写入 */
    public void setArea(java.math.BigDecimal area) {
        this.areaFill = area;
    }

    /** 兼容原 Space.setSpaceType(Integer) */
    public void setSpaceType(Integer type) {
        // 本组统一为 '03'，忽略
    }

    /** 兼容原 Space.setCreateTime */
    public void setCreateTime(java.time.LocalDateTime t) {
        // 本组表无此字段，忽略
    }
}
