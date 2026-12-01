package com.ustb.logistics.module.schedule;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class ScheduleRepository {

    private static final String BASE_SELECT = """
            SELECT s.schedule_id, s.person_id, p.name AS person_name, p.position, p.department,
                   s.work_date, s.shift_type, s.start_time, s.end_time, s.work_area,
                   s.schedule_status, s.creator_id, c.name AS creator_name, s.created_at
              FROM lg_schedule s
              JOIN lg_person p ON p.person_id = s.person_id
              LEFT JOIN lg_person c ON c.person_id = s.creator_id
            """;

    private final JdbcTemplate jdbc;

    public ScheduleRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Cond(String where, List<Object> args) {
    }

    /**
     * @param deptScope 非空时只看该部门的排班（后勤员工 / 公寓管理员）
     */
    private Cond cond(String dateFrom, String dateTo, Long personId, Integer status, String deptScope) {
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (deptScope != null && !deptScope.isBlank()) {
            w.append(" AND p.department = ?");
            args.add(deptScope);
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            w.append(" AND s.work_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            w.append(" AND s.work_date <= ?");
            args.add(dateTo);
        }
        if (personId != null) {
            w.append(" AND s.person_id = ?");
            args.add(personId);
        }
        if (status != null) {
            w.append(" AND s.schedule_status = ?");
            args.add(status);
        }
        return new Cond(w.toString(), args);
    }

    public List<Map<String, Object>> page(String dateFrom, String dateTo, Long personId, Integer status,
                                          String deptScope, int offset, int size) {
        Cond c = cond(dateFrom, dateTo, personId, status, deptScope);
        List<Object> args = new ArrayList<>(c.args());
        args.add(size);
        args.add(offset);
        return jdbc.queryForList(BASE_SELECT + c.where()
                + " ORDER BY s.work_date, s.start_time, p.name LIMIT ? OFFSET ?", args.toArray());
    }

    public long count(String dateFrom, String dateTo, Long personId, Integer status, String deptScope) {
        Cond c = cond(dateFrom, dateTo, personId, status, deptScope);
        Long n = jdbc.queryForObject("""
                        SELECT COUNT(*) FROM lg_schedule s
                          JOIN lg_person p ON p.person_id = s.person_id
                        """ + c.where(),
                Long.class, c.args().toArray());
        return n == null ? 0 : n;
    }

    public Map<String, Object> findById(Long id) {
        List<Map<String, Object>> list = jdbc.queryForList(BASE_SELECT + " WHERE s.schedule_id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 用人员行串行化同一个人的排班录入，包括当天尚无排班的情况。 */
    public boolean lockPerson(Long personId) {
        return !jdbc.queryForList("SELECT person_id FROM lg_person WHERE person_id = ? FOR UPDATE",
                Long.class, personId).isEmpty();
    }

    public List<Map<String, Object>> findOverlapping(Long personId, LocalDate date, LocalTime start, LocalTime end) {
        return jdbc.queryForList("""
                SELECT shift_type, start_time, end_time FROM lg_schedule
                 WHERE person_id = ? AND work_date = ? AND schedule_status IN (0, 1)
                   AND start_time < ? AND end_time > ?
                 ORDER BY start_time, schedule_id LIMIT 1 FOR UPDATE
                """, personId, date, end, start);
    }

    /** 唯一性校验：同一人员 + 同一天 + 同一班次 只能有一条 */
    public boolean exists(Long personId, String workDate, String shiftType) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lg_schedule
                 WHERE person_id = ? AND work_date = ? AND shift_type = ?
                """, Integer.class, personId, workDate, shiftType);
        return n != null && n > 0;
    }

    public void insert(Long personId, String workDate, String shiftType, String startTime,
                       String endTime, String workArea, Long creatorId) {
        jdbc.update("""
                        INSERT INTO lg_schedule
                            (person_id, work_date, shift_type, start_time, end_time, work_area,
                             schedule_status, creator_id)
                        VALUES (?, ?, ?, ?, ?, ?, 0, ?)
                        """,
                personId, workDate, shiftType, startTime, endTime, workArea, creatorId);
    }

    public Long findIdByPersonDateShift(Long personId, String workDate, String shiftType) {
        List<Long> ids = jdbc.queryForList("""
                        SELECT schedule_id FROM lg_schedule
                         WHERE person_id = ? AND work_date = ? AND shift_type = ?
                        """, Long.class, personId, workDate, shiftType);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public int updateStatus(Long id, int previousStatus, int nextStatus) {
        return jdbc.update("UPDATE lg_schedule SET schedule_status = ? WHERE schedule_id = ? AND schedule_status = ?",
                nextStatus, id, previousStatus);
    }

    public int delete(Long id) {
        return jdbc.update("DELETE FROM lg_schedule WHERE schedule_id = ?", id);
    }

    /** 排班人数统计：按日期汇总。deptScope 非空时只统计该部门 */
    public List<Map<String, Object>> dailySummary(String dateFrom, String dateTo, String deptScope) {
        StringBuilder sql = new StringBuilder("""
                SELECT s.work_date,
                       COUNT(*) AS total,
                       SUM(CASE WHEN s.shift_type = '早班' THEN 1 ELSE 0 END) AS morning,
                       SUM(CASE WHEN s.shift_type = '中班' THEN 1 ELSE 0 END) AS afternoon,
                       SUM(CASE WHEN s.shift_type = '晚班' THEN 1 ELSE 0 END) AS night
                  FROM lg_schedule s
                  JOIN lg_person p ON p.person_id = s.person_id
                 WHERE s.work_date BETWEEN ? AND ? AND s.schedule_status IN (0, 1)
                """);
        List<Object> args = new ArrayList<>();
        args.add(dateFrom);
        args.add(dateTo);
        if (deptScope != null && !deptScope.isBlank()) {
            sql.append(" AND p.department = ?");
            args.add(deptScope);
        }
        sql.append(" GROUP BY s.work_date ORDER BY s.work_date");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    /** 工作量统计：按人员汇总排班次数。deptScope 非空时只统计该部门 */
    public List<Map<String, Object>> workload(String dateFrom, String dateTo, String deptScope) {
        StringBuilder sql = new StringBuilder("""
                SELECT p.person_id, p.name, p.position, COUNT(*) AS shifts
                  FROM lg_schedule s
                  JOIN lg_person p ON p.person_id = s.person_id
                 WHERE s.work_date BETWEEN ? AND ? AND s.schedule_status IN (0, 1)
                """);
        List<Object> args = new ArrayList<>();
        args.add(dateFrom);
        args.add(dateTo);
        if (deptScope != null && !deptScope.isBlank()) {
            sql.append(" AND p.department = ?");
            args.add(deptScope);
        }
        sql.append(" GROUP BY p.person_id, p.name, p.position ORDER BY shifts DESC");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }
}
