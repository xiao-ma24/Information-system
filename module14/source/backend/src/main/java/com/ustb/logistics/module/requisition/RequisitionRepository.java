package com.ustb.logistics.module.requisition;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class RequisitionRepository {

    private static final String BASE_SELECT = """
            SELECT r.requisition_id, r.requisition_no, r.applicant_id,
                   p.name AS applicant_name, r.department, r.apply_date, r.purpose,
                   r.requisition_status,
                   r.approver_id, a.name AS approver_name, r.approved_at,
                   r.plan_check_status, r.plan_check_by, pc.name AS plan_check_name, r.plan_check_at,
                   r.budget_check_status, r.budget_check_by, bc.name AS budget_check_name, r.budget_check_at,
                   r.remark,
                   (SELECT COUNT(*) FROM lg_requisition_detail d
                     WHERE d.requisition_id = r.requisition_id) AS item_count
              FROM lg_requisition r
              JOIN lg_person p  ON p.person_id = r.applicant_id
              LEFT JOIN lg_person a  ON a.person_id = r.approver_id
              LEFT JOIN lg_person pc ON pc.person_id = r.plan_check_by
              LEFT JOIN lg_person bc ON bc.person_id = r.budget_check_by
            """;

    private final JdbcTemplate jdbc;

    public RequisitionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Cond(String where, List<Object> args) {
    }

    private Cond cond(Integer status, Long applicantId, String department,
                      String dateFrom, String dateTo) {
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (status != null) {
            w.append(" AND r.requisition_status = ?");
            args.add(status);
        }
        if (applicantId != null) {
            w.append(" AND r.applicant_id = ?");
            args.add(applicantId);
        }
        if (department != null && !department.isBlank()) {
            w.append(" AND r.department = ?");
            args.add(department);
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            w.append(" AND r.apply_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            w.append(" AND r.apply_date <= ?");
            args.add(dateTo);
        }
        return new Cond(w.toString(), args);
    }

    public List<Map<String, Object>> page(Integer status, Long applicantId, String department,
                                          String dateFrom, String dateTo, int offset, int size) {
        Cond c = cond(status, applicantId, department, dateFrom, dateTo);
        List<Object> args = new ArrayList<>(c.args());
        args.add(size);
        args.add(offset);
        return jdbc.queryForList(BASE_SELECT + c.where() + " ORDER BY r.apply_date DESC, r.requisition_id DESC LIMIT ? OFFSET ?",
                args.toArray());
    }

    public long count(Integer status, Long applicantId, String department,
                      String dateFrom, String dateTo) {
        Cond c = cond(status, applicantId, department, dateFrom, dateTo);
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM lg_requisition r" + c.where(),
                Long.class, c.args().toArray());
        return n == null ? 0 : n;
    }

    public Map<String, Object> findById(Long id) {
        List<Map<String, Object>> list = jdbc.queryForList(BASE_SELECT + " WHERE r.requisition_id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 申领明细（按 item_type 区分消耗品 / 固定资产；当前版本只做消耗品） */
    public List<Map<String, Object>> findItems(Long requisitionId) {
        return jdbc.queryForList("""
                SELECT d.requisition_id, d.item_type, d.item_id, d.quantity,
                       c.item_code, c.item_name, c.spec, c.unit, c.stock_qty
                  FROM lg_requisition_detail d
                  LEFT JOIN lg_consumable c ON c.consumable_id = d.item_id
                 WHERE d.requisition_id = ?
                 ORDER BY d.item_id
                """, requisitionId);
    }

    public void insertMain(String requisitionNo, Long applicantId, String department, String purpose) {
        jdbc.update("""
                        INSERT INTO lg_requisition
                            (requisition_no, applicant_id, department, purpose, requisition_status)
                        VALUES (?, ?, ?, ?, 0)
                        """,
                requisitionNo, applicantId, department, purpose);
    }

    public Long findIdByNo(String requisitionNo) {
        return jdbc.queryForObject(
                "SELECT requisition_id FROM lg_requisition WHERE requisition_no = ?",
                Long.class, requisitionNo);
    }

    public void insertItem(Long requisitionId, int itemType, Long itemId, java.math.BigDecimal quantity) {
        jdbc.update("""
                        INSERT INTO lg_requisition_detail (requisition_id, item_type, item_id, quantity)
                        VALUES (?, ?, ?, ?)
                        """,
                requisitionId, itemType, itemId, quantity);
    }

    public int reject(Long id, Long approverId, String reason) {
        return jdbc.update("""
                UPDATE lg_requisition
                   SET requisition_status = 3, approver_id = ?, approved_at = CURRENT_TIMESTAMP, remark = ?
                 WHERE requisition_id = ?
                """, approverId, reason, id);
    }

    public int approve(Long id, Long approverId) {
        return jdbc.update("""
                UPDATE lg_requisition
                   SET requisition_status = 1, approver_id = ?, approved_at = CURRENT_TIMESTAMP
                 WHERE requisition_id = ?
                """, approverId, id);
    }

    public int planCheck(Long id, Long checkBy, int result, String remark) {
        int rows = jdbc.update("""
                UPDATE lg_requisition
                   SET plan_check_status = ?, plan_check_by = ?, plan_check_at = CURRENT_TIMESTAMP
                 WHERE requisition_id = ?
                """, result, checkBy, id);
        if (result == 2 && remark != null && !remark.isBlank()) {
            jdbc.update("UPDATE lg_requisition SET remark = ? WHERE requisition_id = ?", remark, id);
        }
        if (result == 2) {
            jdbc.update("UPDATE lg_requisition SET requisition_status = 3 WHERE requisition_id = ?", id);
        }
        return rows;
    }

    public int budgetCheck(Long id, Long checkBy, int result, String remark) {
        int rows = jdbc.update("""
                UPDATE lg_requisition
                   SET budget_check_status = ?, budget_check_by = ?, budget_check_at = CURRENT_TIMESTAMP
                 WHERE requisition_id = ?
                """, result, checkBy, id);
        if (result == 2 && remark != null && !remark.isBlank()) {
            jdbc.update("UPDATE lg_requisition SET remark = ? WHERE requisition_id = ?", remark, id);
        }
        if (result == 2) {
            jdbc.update("UPDATE lg_requisition SET requisition_status = 3 WHERE requisition_id = ?", id);
        }
        return rows;
    }

    /**
     * 生成最终申领单：状态置为 2。
     * 这是本模块的流程终点 —— 单据生成后移交物资管理组（第 8 组）处理出库发放，
     * 本系统不再做「发放」动作。
     */
    public int finalize(Long id) {
        return jdbc.update("UPDATE lg_requisition SET requisition_status = 2 WHERE requisition_id = ?", id);
    }

    public int cancel(Long id) {
        return jdbc.update("UPDATE lg_requisition SET requisition_status = 4 WHERE requisition_id = ?", id);
    }

    /** 状态分布，用于统计卡片 */
    public List<Map<String, Object>> statistics() {
        return jdbc.queryForList("""
                SELECT requisition_status, COUNT(*) AS cnt
                  FROM lg_requisition
                 GROUP BY requisition_status
                 ORDER BY requisition_status
                """);
    }

    /** 部门申领排行 */
    public List<Map<String, Object>> statisticsByDept() {
        List<Map<String, Object>> raw = jdbc.queryForList("""
                SELECT r.department, COUNT(DISTINCT r.requisition_id) AS orders,
                       IFNULL(SUM(d.quantity), 0) AS total_qty
                  FROM lg_requisition r
                  LEFT JOIN lg_requisition_detail d ON d.requisition_id = r.requisition_id
                 GROUP BY r.department
                 ORDER BY orders DESC
                """);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : raw) {
            out.add(new LinkedHashMap<>(r));
        }
        return out;
    }
}
