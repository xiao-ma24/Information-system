package com.ustb.asset.module2_office.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

/**
 * 空间面积查询
 * <p>
 * 建筑面积存在 ast_space 表中，Room 实体里没有这个字段，
 * 单独用一个轻量 Mapper 查询，避免改动公共实体。
 */
@Mapper
public interface SpaceAreaMapper {

    /** 查询某空间的建筑面积 */
    @Select("SELECT area FROM ast_space WHERE room_id = #{roomId}")
    BigDecimal selectAreaByRoomId(@Param("roomId") String roomId);
}