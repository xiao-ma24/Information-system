package com.ustb.asset.module4_venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 场地设备关联表 ast_place_device
 * <p>
 * 教学场地与设备资产是多对多关系，通过本表拆解为两个一对多。
 */
@Data
@TableName("ast_place_device")
public class PlaceDevice {

    /** 关联编号（主键，自增） */
    @TableId(value = "rel_id", type = IdType.AUTO)
    private Long relId;

    /** 场地编号；FK → aca_room.room_id */
    private String roomId;

    /** 资产编号；FK → ast_asset.asset_id */
    private String assetId;

    /** 数量 */
    private Integer quantity;

    /** 关联状态：1在位 0撤除 */
    private String relStatus;
}