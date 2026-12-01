package com.ustb.asset.module4_venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 场地主数据表 aca_room
 * <p>
 * 四类空间资源的统一主数据：房间、工位、周转住房、教学场地。
 * room_type 区分类型：01房间 02工位 03周转住房 04教学场地。
 */
@Data
@TableName("aca_room")
public class Room {

    /** 场地ID（主键） */
    @TableId(type = IdType.INPUT)
    private String roomId;

    /** 场地编码 */
    private String roomCode;

    /** 场地名称 */
    private String roomName;

    /** 房间号 */
    private String roomNumber;

    /** 楼栋；FK → ast_building.building_id */
    private String buildingId;

    /** 楼层 */
    private Integer floor;

    /** 容量人数（教学场地用） */
    private Integer capacity;

    /** 归口部门；FK → ast_organization.org_id */
    private String orgId;

    /** 场地类型：01房间 02工位 03周转住房 04教学场地 */
    private String roomType;

    /**
     * 所属办公室ID（仅工位类型有值）；FK → aca_room.room_id
     * <p>
     * 工位必须挂在某间办公室下，一间办公室的工位数受 capacity 约束。
     */
    private String parentRoomId;

    /** 场地子类型：0401普通教室 0402阶梯教室 0403研讨室 0404微机室 0405实验室 0406语音室 0407画室 0408多功能厅 */
    private String roomSubtype;

    /** 实验室专业类别（仅 room_subtype = 0405 时使用）：
     *  0501化学 0502物理 0503金工 0504电子电工 0505材料
     *  0506计算机 0507生物 0508力学 0509热工 */
    private String labCategory;

    /** 主要设备说明 */
    private String equipDesc;

    /** 机位数（微机室/实验室） */
    private Integer computerNum;

    /** 黑板类型：01无 02普通黑板 03白板 04智能黑板 */
    private String blackboardType;

    /** 是否有投影：1有 0无 */
    private String hasProjector;

    /** 场地状态：01空闲 02占用 03维修 04停用 */
    private String roomStatus;
}