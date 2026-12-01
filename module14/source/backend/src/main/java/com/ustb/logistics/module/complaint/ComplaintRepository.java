package com.ustb.logistics.module.complaint;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class ComplaintRepository {

    private static final String BASE_SELECT = """
            SELECT c.complaint_id, c.complaint_no, c.complainant_id,
                   p.name AS complainant_name, c.complaint_target, c.responsible_dept,
                   c.complaint_type, c.content_file_id,
                   f.file_name, f.file_path, f.file_type, f.file_size,
                   c.complained_at, c.complaint_status,
                   c.handler_id, hp.name AS handler_name, hp.department AS handler_dept,
                   c.result, c.closed_at
              FROM lg_complaint_order c
              JOIN lg_person p ON p.person_id = c.complainant_id
              LEFT JOIN lg_person hp ON hp.person_id = c.handler_id
              LEFT JOIN lg_file_index f ON f.file_id = c.content_file_id
            """;

    private final JdbcTemplate jdbc;

    public ComplaintRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Cond(String where, List<Object> args) {
    }

    private Cond cond(Integer status, String type, Long complainantId, Long handlerId,
                      String dateFrom, String dateTo) {
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (status != null) {
            w.append(" AND c.complaint_status = ?");
            args.add(status);
        }
        if (type != null && !type.isBlank()) {
            w.append(" AND c.complaint_type = ?");
            args.add(type);
        }
        if (complainantId != null) {
            w.append(" AND c.complainant_id = ?");
            args.add(complainantId);
        }
        if (handlerId != null) {
            w.append(" AND c.handler_id = ?");
            args.add(handlerId);
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            w.append(" AND DATE(c.complained_at) >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            w.append(" AND DATE(c.complained_at) <= ?");
            args.add(dateTo);
        }
        return new Cond(w.toString(), args);
    }

    public List<Map<String, Object>> list(Integer status, String type, Long complainantId,
                                          Long handlerId, String dateFrom, String dateTo) {
        Cond c = cond(status, type, complainantId, handlerId, dateFrom, dateTo);
        return jdbc.queryForList(BASE_SELECT + c.where() + " ORDER BY c.complained_at DESC",
                c.args().toArray());
    }

    public Map<String, Object> findById(Long id) {
        List<Map<String, Object>> list = jdbc.queryForList(BASE_SELECT + " WHERE c.complaint_id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    public void insert(String no, Long complainantId, String target, String dept, String type,
                       Long fileId) {
        jdbc.update("""
                        INSERT INTO lg_complaint_order
                            (complaint_no, complainant_id, complaint_target, responsible_dept,
                             complaint_type, content_file_id, complaint_status)
                        VALUES (?, ?, ?, ?, ?, ?, 0)
                        """, no, complainantId, target, dept, type, fileId);
    }

    public Long findIdByNo(String no) {
        List<Long> ids = jdbc.queryForList(
                "SELECT complaint_id FROM lg_complaint_order WHERE complaint_no = ?", Long.class, no);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public void assign(Long id, String dept, Long handlerId) {
        jdbc.update("""
                UPDATE lg_complaint_order
                   SET complaint_status = 1, responsible_dept = ?, handler_id = ?
                 WHERE complaint_id = ?
                """, dept, handlerId, id);
    }

    public void close(Long id, String result) {
        jdbc.update("""
                UPDATE lg_complaint_order
                   SET complaint_status = 2, result = ?, closed_at = CURRENT_TIMESTAMP
                 WHERE complaint_id = ?
                """, result, id);
    }

    // ---------------- 流转记录 ----------------

    public List<Map<String, Object>> traces(Long complaintId) {
        return jdbc.queryForList("""
                SELECT t.trace_id, t.action, t.from_status, t.to_status,
                       t.operator_id, p.name AS operator_name, t.opinion, t.created_at
                  FROM lg_complaint_trace t
                  LEFT JOIN lg_person p ON p.person_id = t.operator_id
                 WHERE t.complaint_id = ?
                 ORDER BY t.created_at, t.trace_id
                """, complaintId);
    }

    public void addTrace(Long complaintId, String action, Integer fromStatus, int toStatus,
                         Long operatorId, String opinion) {
        jdbc.update("""
                        INSERT INTO lg_complaint_trace
                            (complaint_id, action, from_status, to_status, operator_id, opinion, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                        """, complaintId, action, fromStatus, toStatus, operatorId, opinion);
    }

    public Map<String, Object> statistics() {
        return jdbc.queryForMap("""
                SELECT SUM(complaint_status = 0) AS pending,
                       SUM(complaint_status = 1) AS doing,
                       SUM(complaint_status = 2) AS closed,
                       COUNT(*) AS total
                  FROM lg_complaint_order
                """);
    }
}
