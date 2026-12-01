package com.ustb.logistics.module.repair;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class RepairOrderRepository {

    private static final String BASE_SELECT = """
            SELECT r.repair_id, r.order_no, r.reporter_id, rp.name AS reporter_name,
                   r.location, r.fault_type, r.description, r.urgency, r.repair_status,
                   r.handler_id, hp.name AS handler_name, hp.department AS handler_department,
                   r.reported_at, r.finished_at, r.handle_result,
                   r.cancel_reason, r.cancelled_at
              FROM lg_repair_order r
              JOIN lg_person rp ON rp.person_id = r.reporter_id
              LEFT JOIN lg_person hp ON hp.person_id = r.handler_id
            """;

    private final JdbcTemplate jdbc;

    public RepairOrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Cond(String where, List<Object> args) {
    }

    /**
     * @param reporterId 按报修人过滤（学生/教职工强制为本人，内部人员可选）
     * @param deptScope  非空时按「本部门 + 未分配 + 本人」过滤（后勤员工 / 公寓管理员）
     * @param me         配合 deptScope 使用：当前人员编号
     */
    private Cond cond(String orderNo, Integer status, Long reporterId,
                      String deptScope, Long me, String dateFrom, String dateTo) {
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();

        if (deptScope != null) {
            w.append("""
                     AND (r.handler_id IS NULL
                          OR r.handler_id = ?
                          OR r.handler_id IN (SELECT person_id FROM lg_person WHERE department = ?))
                    """);
            args.add(me);
            args.add(deptScope);
        }
        if (orderNo != null && !orderNo.isBlank()) {
            w.append(" AND r.order_no LIKE ?");
            args.add("%" + orderNo.trim() + "%");
        }
        if (status != null) {
            w.append(" AND r.repair_status = ?");
            args.add(status);
        }
        if (reporterId != null) {
            w.append(" AND r.reporter_id = ?");
            args.add(reporterId);
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            w.append(" AND DATE(r.reported_at) >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            w.append(" AND DATE(r.reported_at) <= ?");
            args.add(dateTo);
        }
        return new Cond(w.toString(), args);
    }

    public List<Map<String, Object>> page(String orderNo, Integer status, Long reporterId,
                                          String deptScope, Long me,
                                          String dateFrom, String dateTo, int offset, int size) {
        Cond c = cond(orderNo, status, reporterId, deptScope, me, dateFrom, dateTo);
        List<Object> args = new ArrayList<>(c.args());
        args.add(size);
        args.add(offset);
        return jdbc.queryForList(BASE_SELECT + c.where()
                + " ORDER BY r.reported_at DESC LIMIT ? OFFSET ?", args.toArray());
    }

    public long count(String orderNo, Integer status, Long reporterId, String deptScope, Long me,
                      String dateFrom, String dateTo) {
        Cond c = cond(orderNo, status, reporterId, deptScope, me, dateFrom, dateTo);
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM lg_repair_order r" + c.where(),
                Long.class, c.args().toArray());
        return n == null ? 0 : n;
    }

    public Map<String, Object> findById(Long id) {
        List<Map<String, Object>> list = jdbc.queryForList(BASE_SELECT + " WHERE r.repair_id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    public int insert(Long reporterId, String orderNo, String location, String faultType,
                      String description, Integer urgency) {
        return jdbc.update("""
                        INSERT INTO lg_repair_order
                            (order_no, reporter_id, location, fault_type, description, urgency, repair_status)
                        VALUES (?, ?, ?, ?, ?, ?, 0)
                        """,
                orderNo, reporterId, location, faultType, description, urgency == null ? 1 : urgency);
    }

    public int accept(Long id, Long handlerId) {
        return jdbc.update("UPDATE lg_repair_order SET repair_status = 1, handler_id = ? WHERE repair_id = ?",
                handlerId, id);
    }

    public int finish(Long id, String handleResult) {
        return jdbc.update("""
                        UPDATE lg_repair_order
                           SET repair_status = 2, handle_result = ?, finished_at = CURRENT_TIMESTAMP
                         WHERE repair_id = ?
                        """,
                handleResult, id);
    }

    public int cancel(Long id, String reason) {
        return jdbc.update("""
                        UPDATE lg_repair_order
                           SET repair_status = 3, cancel_reason = ?, cancelled_at = CURRENT_TIMESTAMP
                         WHERE repair_id = ?
                        """,
                reason, id);
    }

    /**
     * 按状态统计，用于首页卡片。
     * 必须带数据范围，否则学生也会看到全校工单数。
     */
    public List<Map<String, Object>> statistics(Long reporterId, String deptScope, Long me) {
        Cond c = cond(null, null, reporterId, deptScope, me, null, null);
        return jdbc.queryForList("""
                        SELECT r.repair_status, COUNT(*) AS cnt
                          FROM lg_repair_order r
                        """ + c.where() + " GROUP BY r.repair_status ORDER BY r.repair_status",
                c.args().toArray());
    }

    /** 按故障类型统计（同样带数据范围） */
    public List<Map<String, Object>> statisticsByFaultType(Long reporterId, String deptScope, Long me) {
        Cond c = cond(null, null, reporterId, deptScope, me, null, null);
        return jdbc.queryForList("""
                        SELECT r.fault_type, COUNT(*) AS cnt
                          FROM lg_repair_order r
                        """ + c.where() + " GROUP BY r.fault_type ORDER BY cnt DESC",
                c.args().toArray());
    }
}
