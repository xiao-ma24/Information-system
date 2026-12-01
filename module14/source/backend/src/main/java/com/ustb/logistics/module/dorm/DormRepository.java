package com.ustb.logistics.module.dorm;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class DormRepository {

    private final JdbcTemplate jdbc;

    public DormRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------- 台账 ----------------

    public Map<String, Object> overview() {
        return jdbc.queryForMap("""
                SELECT (SELECT COUNT(*) FROM lg_dorm_building)                       AS buildingCount,
                       (SELECT COUNT(*) FROM lg_dormitory)                           AS roomCount,
                       (SELECT COUNT(*) FROM lg_bed)                                 AS bedCount,
                       (SELECT COUNT(*) FROM lg_bed WHERE bed_status = 0)            AS bedFree,
                       (SELECT COUNT(*) FROM lg_dorm_checkin WHERE status = 1)       AS livingCount,
                       (SELECT IFNULL(SUM(bed_count), 0) FROM lg_dormitory)          AS designedBeds
                """);
    }

    public List<Map<String, Object>> buildings() {
        return jdbc.queryForList("""
                SELECT b.building_id, b.building_name, b.address, b.floor_count,
                       COUNT(DISTINCT d.dorm_id) AS room_count,
                       IFNULL(SUM(d.bed_count), 0) AS bed_count
                  FROM lg_dorm_building b
                  LEFT JOIN lg_dormitory d ON d.building_id = b.building_id
                 GROUP BY b.building_id, b.building_name, b.address, b.floor_count
                 ORDER BY b.building_id
                """);
    }

    public List<Map<String, Object>> rooms(Long buildingId, Integer status) {
        StringBuilder sql = new StringBuilder("""
                SELECT d.dorm_id, d.dorm_no, d.building_id, b.building_name,
                       d.room_no, d.floor_no, d.room_type, d.bed_count, d.dorm_status,
                       p.name AS manager_name,
                       (SELECT COUNT(*) FROM lg_bed bd WHERE bd.dorm_id = d.dorm_id) AS actual_beds,
                       (SELECT COUNT(*) FROM lg_bed bd
                         JOIN lg_dorm_checkin c ON c.bed_id = bd.bed_id AND c.status = 1
                        WHERE bd.dorm_id = d.dorm_id) AS living_count
                  FROM lg_dormitory d
                  JOIN lg_dorm_building b ON b.building_id = d.building_id
                  LEFT JOIN lg_person p ON p.person_id = d.manager_id
                """);
        List<Object> args = new ArrayList<>();
        List<String> where = new ArrayList<>();
        if (buildingId != null) {
            where.add("d.building_id = ?");
            args.add(buildingId);
        }
        if (status != null) {
            where.add("d.dorm_status = ?");
            args.add(status);
        }
        if (!where.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", where));
        }
        sql.append(" ORDER BY d.building_id, d.floor_no, d.room_no");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    public List<Map<String, Object>> beds(Long dormId) {
        return jdbc.queryForList("""
                SELECT bd.bed_id, bd.dorm_id, bd.bed_no, bd.bed_status,
                       c.person_id AS occupant_id, p.name AS occupant_name,
                       c.checkin_date, c.checkin_id
                  FROM lg_bed bd
                  LEFT JOIN lg_dorm_checkin c ON c.bed_id = bd.bed_id AND c.status = 1
                  LEFT JOIN lg_person p ON p.person_id = c.person_id
                 WHERE bd.dorm_id = ?
                 ORDER BY bd.bed_no + 0
                """, dormId);
    }

    /** 空床位（可选指定楼栋） */
    public List<Map<String, Object>> freeBeds(Long buildingId) {
        StringBuilder sql = new StringBuilder("""
                SELECT bd.bed_id, bd.dorm_id, bd.bed_no, d.dorm_no, d.room_type,
                       b.building_id, b.building_name
                  FROM lg_bed bd
                  JOIN lg_dormitory d ON d.dorm_id = bd.dorm_id
                  JOIN lg_dorm_building b ON b.building_id = d.building_id
                 WHERE bd.bed_status = 0
                   AND NOT EXISTS (SELECT 1 FROM lg_dorm_checkin c
                                    WHERE c.bed_id = bd.bed_id AND c.status = 1)
                """);
        if (buildingId != null) {
            sql.append(" AND d.building_id = ").append(buildingId);
        }
        sql.append(" ORDER BY d.building_id, d.dorm_no, bd.bed_no");
        return jdbc.queryForList(sql.toString());
    }

    // ---------------- 申请 ----------------

    private static final String APPLY_SELECT = """
            SELECT a.apply_id, a.apply_no, a.apply_type, a.applicant_id,
                   p.name AS applicant_name, a.department, a.semester, a.room_type,
                   a.expect_checkin_date, a.expect_checkout_date, a.bed_id,
                   bd.bed_no, d.dorm_no,
                   a.apply_reason, a.approve_status, a.approver_id,
                   ap.name AS approver_name, a.approved_at, a.approve_opinion, a.created_at
              FROM lg_dorm_apply a
              JOIN lg_person p ON p.person_id = a.applicant_id
              LEFT JOIN lg_bed bd ON bd.bed_id = a.bed_id
              LEFT JOIN lg_dormitory d ON d.dorm_id = bd.dorm_id
              LEFT JOIN lg_person ap ON ap.person_id = a.approver_id
            """;

    private record Cond(String where, List<Object> args) {
    }

    private Cond applyCond(Integer status, Integer type, Long applicantId,
                           String dateFrom, String dateTo) {
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (status != null) {
            w.append(" AND a.approve_status = ?");
            args.add(status);
        }
        if (type != null) {
            w.append(" AND a.apply_type = ?");
            args.add(type);
        }
        if (applicantId != null) {
            w.append(" AND a.applicant_id = ?");
            args.add(applicantId);
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            w.append(" AND DATE(a.created_at) >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            w.append(" AND DATE(a.created_at) <= ?");
            args.add(dateTo);
        }
        return new Cond(w.toString(), args);
    }

    public List<Map<String, Object>> applies(Integer status, Integer type, Long applicantId,
                                             String dateFrom, String dateTo, int offset, int size) {
        Cond c = applyCond(status, type, applicantId, dateFrom, dateTo);
        List<Object> args = new ArrayList<>(c.args());
        args.add(size);
        args.add(offset);
        return jdbc.queryForList(APPLY_SELECT + c.where()
                + " ORDER BY a.created_at DESC LIMIT ? OFFSET ?", args.toArray());
    }

    public long applyCount(Integer status, Integer type, Long applicantId,
                           String dateFrom, String dateTo) {
        Cond c = applyCond(status, type, applicantId, dateFrom, dateTo);
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM lg_dorm_apply a" + c.where(),
                Long.class, c.args().toArray());
        return n == null ? 0 : n;
    }

    public Map<String, Object> applyById(Long id) {
        List<Map<String, Object>> list = jdbc.queryForList(APPLY_SELECT + " WHERE a.apply_id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    public void insertApply(Long applyId, String applyNo, int applyType, Long applicantId,
                            String department, String semester, String roomType,
                            String expectCheckin, String expectCheckout, String reason) {
        jdbc.update("""
                        INSERT INTO lg_dorm_apply
                            (apply_id, apply_no, apply_type, applicant_id, department, semester,
                             room_type, expect_checkin_date, expect_checkout_date, apply_reason,
                             approve_status, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, CURRENT_TIMESTAMP)
                        """,
                applyId, applyNo, applyType, applicantId, department, semester,
                roomType, expectCheckin, expectCheckout, reason);
    }

    public Long maxApplyId() {
        Long v = jdbc.queryForObject("SELECT IFNULL(MAX(apply_id), 0) FROM lg_dorm_apply", Long.class);
        return v == null ? 0 : v;
    }

    public void approveApply(Long id, Long approverId, int status, String opinion, Long bedId) {
        if (bedId != null) {
            jdbc.update("""
                    UPDATE lg_dorm_apply
                       SET approve_status = ?, approver_id = ?, approved_at = CURRENT_TIMESTAMP,
                           approve_opinion = ?, bed_id = ?
                     WHERE apply_id = ?
                    """, status, approverId, opinion, bedId, id);
        } else {
            jdbc.update("""
                    UPDATE lg_dorm_apply
                       SET approve_status = ?, approver_id = ?, approved_at = CURRENT_TIMESTAMP,
                           approve_opinion = ?
                     WHERE apply_id = ?
                    """, status, approverId, opinion, id);
        }
    }

    // ---------------- 入住 / 退宿 / 调换 ----------------

    public void insertCheckin(Long checkinId, Long applyId, Long personId, Long bedId,
                              String checkinDate, Long operatorId) {
        jdbc.update("""
                        INSERT INTO lg_dorm_checkin
                            (checkin_id, apply_id, person_id, bed_id, checkin_date,
                             operator_id, status, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, 1, CURRENT_TIMESTAMP)
                        """, checkinId, applyId, personId, bedId, checkinDate, operatorId);
    }

    public Long maxCheckinId() {
        Long v = jdbc.queryForObject("SELECT IFNULL(MAX(checkin_id), 0) FROM lg_dorm_checkin", Long.class);
        return v == null ? 0 : v;
    }

    public void setBedStatus(Long bedId, int status) {
        jdbc.update("UPDATE lg_bed SET bed_status = ? WHERE bed_id = ?", status, bedId);
    }

    public int checkinCount(Long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM lg_dorm_checkin WHERE person_id = ?", Integer.class, personId);
        return n == null ? 0 : n;
    }

    public Map<String, Object> activeCheckinByPerson(Long personId) {
        List<Map<String, Object>> list = jdbc.queryForList("""
                SELECT c.checkin_id, c.person_id, c.bed_id, c.checkin_date, c.status,
                       bd.bed_no, d.dorm_id, d.dorm_no
                  FROM lg_dorm_checkin c
                  JOIN lg_bed bd ON bd.bed_id = c.bed_id
                  JOIN lg_dormitory d ON d.dorm_id = bd.dorm_id
                 WHERE c.person_id = ? AND c.status = 1
                 ORDER BY c.checkin_date DESC LIMIT 1
                """, personId);
        return list.isEmpty() ? null : list.get(0);
    }

    public void closeCheckin(Long checkinId) {
        jdbc.update("UPDATE lg_dorm_checkin SET status = 2 WHERE checkin_id = ?", checkinId);
    }

    public void moveCheckin(Long checkinId, Long newBedId) {
        jdbc.update("UPDATE lg_dorm_checkin SET bed_id = ? WHERE checkin_id = ?", newBedId, checkinId);
    }

    public void insertCheckout(Long checkoutId, Long personId, Long bedId, Long applyId,
                               int itemCheck, BigDecimal settlement, String checkoutDate,
                               Long operatorId, String remark) {
        jdbc.update("""
                        INSERT INTO lg_dorm_checkout
                            (checkout_id, person_id, bed_id, apply_id, item_check_result,
                             settlement_amount, checkout_date, operator_id, status, remark, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, 2, ?, CURRENT_TIMESTAMP)
                        """,
                checkoutId, personId, bedId, applyId, itemCheck, settlement,
                checkoutDate, operatorId, remark);
    }

    public Long maxCheckoutId() {
        Long v = jdbc.queryForObject("SELECT IFNULL(MAX(checkout_id), 0) FROM lg_dorm_checkout", Long.class);
        return v == null ? 0 : v;
    }

    public void insertChange(Long changeId, Long personId, Long oldBedId, Long newBedId,
                             String reason, Long approverId, String changeDate) {
        jdbc.update("""
                        INSERT INTO lg_dorm_change
                            (change_id, person_id, old_bed_id, new_bed_id, apply_reason,
                             apply_at, approve_status, approver_id, approved_at, change_date, status)
                        VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, 1, ?, CURRENT_TIMESTAMP, ?, 1)
                        """,
                changeId, personId, oldBedId, newBedId, reason, approverId, changeDate);
    }

    public Long maxChangeId() {
        Long v = jdbc.queryForObject("SELECT IFNULL(MAX(change_id), 0) FROM lg_dorm_change", Long.class);
        return v == null ? 0 : v;
    }

    // ---------------- 列表 ----------------

    public List<Map<String, Object>> checkins(Long personId, String dateFrom, String dateTo) {
        StringBuilder sql = new StringBuilder("""
                SELECT c.checkin_id, c.person_id, p.name AS person_name, c.bed_id,
                       d.dorm_no, bd.bed_no, c.checkin_date, c.status,
                       op.name AS operator_name
                  FROM lg_dorm_checkin c
                  JOIN lg_person p ON p.person_id = c.person_id
                  JOIN lg_bed bd ON bd.bed_id = c.bed_id
                  JOIN lg_dormitory d ON d.dorm_id = bd.dorm_id
                  LEFT JOIN lg_person op ON op.person_id = c.operator_id
                 WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        if (personId != null) {
            sql.append(" AND c.person_id = ?");
            args.add(personId);
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            sql.append(" AND c.checkin_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            sql.append(" AND c.checkin_date <= ?");
            args.add(dateTo);
        }
        sql.append(" ORDER BY c.checkin_date DESC, c.checkin_id DESC");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    public List<Map<String, Object>> changes(String dateFrom, String dateTo) {
        StringBuilder sql = new StringBuilder("""
                SELECT ch.change_id, ch.person_id, p.name AS person_name,
                       ch.old_bed_id, od.dorm_no AS old_dorm_no, ob.bed_no AS old_bed_no,
                       ch.new_bed_id, nd.dorm_no AS new_dorm_no, nb.bed_no AS new_bed_no,
                       ch.apply_reason, ch.apply_at, ch.approve_status,
                       ap.name AS approver_name, ch.approved_at, ch.change_date, ch.status
                  FROM lg_dorm_change ch
                  JOIN lg_person p ON p.person_id = ch.person_id
                  LEFT JOIN lg_bed ob ON ob.bed_id = ch.old_bed_id
                  LEFT JOIN lg_dormitory od ON od.dorm_id = ob.dorm_id
                  LEFT JOIN lg_bed nb ON nb.bed_id = ch.new_bed_id
                  LEFT JOIN lg_dormitory nd ON nd.dorm_id = nb.dorm_id
                  LEFT JOIN lg_person ap ON ap.person_id = ch.approver_id
                 WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        if (dateFrom != null && !dateFrom.isBlank()) {
            sql.append(" AND ch.change_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            sql.append(" AND ch.change_date <= ?");
            args.add(dateTo);
        }
        sql.append(" ORDER BY ch.apply_at DESC");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    public List<Map<String, Object>> checkouts(String dateFrom, String dateTo) {
        StringBuilder sql = new StringBuilder("""
                SELECT c.checkout_id, c.person_id, p.name AS person_name,
                       d.dorm_no, bd.bed_no, c.item_check_result, c.settlement_amount,
                       c.checkout_date, c.status, c.remark, op.name AS operator_name
                  FROM lg_dorm_checkout c
                  JOIN lg_person p ON p.person_id = c.person_id
                  LEFT JOIN lg_bed bd ON bd.bed_id = c.bed_id
                  LEFT JOIN lg_dormitory d ON d.dorm_id = bd.dorm_id
                  LEFT JOIN lg_person op ON op.person_id = c.operator_id
                 WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        if (dateFrom != null && !dateFrom.isBlank()) {
            sql.append(" AND c.checkout_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            sql.append(" AND c.checkout_date <= ?");
            args.add(dateTo);
        }
        sql.append(" ORDER BY c.checkout_id DESC");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }
}
