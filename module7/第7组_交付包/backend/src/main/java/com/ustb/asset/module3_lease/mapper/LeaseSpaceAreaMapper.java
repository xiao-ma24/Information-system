package com.ustb.asset.module3_lease.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 空间面积查询
 * <p>
 * 周转住房的面积不在 aca_room 表中，而是存在 ast_space.area。
 * 本组其他模块（办公用房）也有同样的查询需求，各模块各自维护一份轻量 Mapper，
 * 避免跨模块依赖实体类。
 */
@Mapper
public interface LeaseSpaceAreaMapper {

    /** 查询某空间的建筑面积 */
    @Select("SELECT area FROM ast_space WHERE room_id = #{roomId}")
    BigDecimal selectAreaByRoomId(@Param("roomId") String roomId);

    /** 批量查询周转住房的面积，返回 room_id / area 两列 */
    @Select("SELECT s.room_id, s.area FROM ast_space s " +
            "JOIN aca_room r ON r.room_id = s.room_id " +
            "WHERE r.room_type = '03'")
    List<Map<String, Object>> listLeaseRoomAreas();
}