package com.lab.reservation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lab.reservation.vo.teaching.AvailableTeachingLab;
import com.lab.reservation.entity.Lab;

public interface LabMapper extends BaseMapper<Lab> {
    @org.apache.ibatis.annotations.Select("""
        SELECT l.id, l.name, l.capacity,
          CONCAT_WS(' · ', NULLIF(l.software_features, ''),
            (SELECT GROUP_CONCAT(DISTINCT s.name ORDER BY s.name SEPARATOR '、')
             FROM lab_software_rel rel JOIN lab_software s ON s.id=rel.software_id WHERE rel.lab_id=l.id),
            (SELECT GROUP_CONCAT(DISTINCT CONCAT_WS(' ', e.name, c.os, c.software, c.spec) SEPARATOR '、')
             FROM equipment e LEFT JOIN equipment_config c ON c.equipment_id=e.id
             WHERE e.lab_id=l.id AND e.status='available')) AS configuration
        FROM lab l
        WHERE l.status='open' AND l.lab_type IN ('shared','teaching')
          AND l.capacity >= #{participants} AND l.open_time <= #{start} AND l.close_time >= #{end}
          AND NOT EXISTS (SELECT 1 FROM lab_closure c WHERE c.lab_id=l.id AND c.status='active'
            AND c.start_at < TIMESTAMP(#{date},#{end}) AND c.end_at > TIMESTAMP(#{date},#{start}))
          AND NOT EXISTS (SELECT 1 FROM reservation r WHERE r.lab_id=l.id AND r.date=#{date}
            AND r.id != #{reservationId} AND r.status IN ('pending','approved','in-use')
            AND r.start_time < #{end} AND r.end_time > #{start})
        ORDER BY l.name,l.id
        """)
    java.util.List<AvailableTeachingLab> availableForTeaching(
        @org.apache.ibatis.annotations.Param("reservationId") Long reservationId,
        @org.apache.ibatis.annotations.Param("participants") int participants,
        @org.apache.ibatis.annotations.Param("date") java.time.LocalDate date,
        @org.apache.ibatis.annotations.Param("start") String start,
        @org.apache.ibatis.annotations.Param("end") String end);

}
