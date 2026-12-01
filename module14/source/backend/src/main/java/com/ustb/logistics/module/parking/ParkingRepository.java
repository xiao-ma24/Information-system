package com.ustb.logistics.module.parking;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Repository
public class ParkingRepository {
    private final JdbcTemplate jdbc;
    public ParkingRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    // Serialize all self-service writes (including plate registration) across app instances.
    public void lockRegistry() {
        jdbc.queryForList("SELECT person_id FROM lg_person ORDER BY person_id LIMIT 1 FOR UPDATE");
    }

    public List<Map<String, Object>> permits(Long owner) {
        // status=2 是已作废（如临时车证过期后办了包年），老师端不再展示，避免同一车牌出现两行
        return jdbc.queryForList(
                "SELECT * FROM lg_parking_permit WHERE owner_person_id = ? AND status <> 2 ORDER BY permit_id DESC",
                owner);
    }

    public Map<String, Object> permit(Long id) {
        return first(jdbc.queryForList("SELECT * FROM lg_parking_permit WHERE permit_id = ? FOR UPDATE", id));
    }

    public List<Map<String, Object>> platePermits(String plate) {
        return jdbc.queryForList("SELECT * FROM lg_parking_permit WHERE plate_no = ?", plate);
    }

    /**
     * 该车牌是否已是单位车辆（校车 / 公务车）。
     * lg_vehicle 是车辆台账，lg_parking_permit 是教职工个人车证，两边车牌不允许重号。
     */
    public boolean isUnitVehicle(String plate) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lg_vehicle WHERE plate_no = ?", Integer.class, plate);
        return n != null && n > 0;
    }

    /** 老师提交包年申请：生成一条待办理（status=0）的通行证 */
    public Long requestAnnual(String plate, Long owner) {
        return insert("INSERT INTO lg_parking_permit (plate_no, permit_type, owner_person_id, valid_from, status) VALUES (?, 1, ?, CURRENT_DATE, 0)", plate, owner);
    }

    public Map<String, Object> pendingAnnual(String plate) {
        return first(jdbc.queryForList("SELECT * FROM lg_parking_permit WHERE plate_no = ? AND status = 0 ORDER BY permit_id DESC LIMIT 1 FOR UPDATE", plate));
    }

    public Long insertPermit(String plate, Long owner) {
        return insert("INSERT INTO lg_parking_permit (plate_no, permit_type, owner_person_id, valid_from, status) VALUES (?, 1, ?, CURRENT_DATE, 1)", plate, owner);
    }

    public List<Map<String, Object>> annualCoverage(String plate, LocalDate day) {
        // Only fully paid annual orders grant coverage; legacy permits alone do not.
        return jdbc.queryForList("""
                SELECT p.* FROM lg_parking_permit p
                JOIN lg_charge_bill b ON b.source_type = 'PARK_ANNUAL' AND b.source_id = p.permit_id
                WHERE p.plate_no = ? AND p.status = 1 AND b.charge_status = 2
                  AND p.valid_from <= ? AND p.valid_to >= ?
                """, plate, day, day);
    }

    public Map<String, Object> sourceBill(String type, Long id) {
        return first(jdbc.queryForList("SELECT * FROM lg_charge_bill WHERE source_type = ? AND source_id = ?", type, id));
    }

    public boolean selfServiceRecord(Long id) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM lg_parking_record r WHERE r.parking_id = ? AND (
                  EXISTS (SELECT 1 FROM lg_charge_bill b WHERE b.source_type = 'PARK_ENTRY' AND b.source_id = r.parking_id)
                  OR EXISTS (SELECT 1 FROM lg_charge_bill b WHERE b.source_type = 'PARK_ANNUAL' AND b.source_id = r.permit_id))
                """, Long.class, id) > 0;
    }

    public Long annualPermit(String plate, Long owner) {
        return insert("""
                INSERT INTO lg_parking_permit
                (plate_no, permit_type, owner_person_id, valid_from, valid_to, status)
                VALUES (?, 1, ?, CURRENT_DATE, CURRENT_DATE, 0)
                """, plate, owner);
    }

    public void activate(Long id, LocalDate start, LocalDate end) {
        jdbc.update("UPDATE lg_parking_permit SET valid_from = ?, valid_to = ?, status = 1 WHERE permit_id = ?", start, end, id);
    }

    public Map<String, Object> openEntry(String plate) {
        return first(jdbc.queryForList("SELECT * FROM lg_parking_record WHERE plate_no = ? AND exit_time IS NULL FOR UPDATE", plate));
    }

    public Long enter(String plate, Long permitId, boolean covered) {
        return insert("""
                INSERT INTO lg_parking_record (plate_no, vehicle_type, permit_id, entry_time, gate_released)
                VALUES (?, '校内车辆', ?, CURRENT_TIMESTAMP, ?)
                """, plate, permitId, covered ? 1 : 0);
    }

    /** 该通行证是否买过已缴清的包年（包年车进出不收费） */
    public boolean hasAnnualBill(Long permitId) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lg_charge_bill
                 WHERE source_type = 'PARK_ANNUAL' AND source_id = ? AND charge_status = 2
                """, Integer.class, permitId);
        return n != null && n > 0;
    }

    public Map<String, Object> record(Long id) {
        return first(jdbc.queryForList("SELECT * FROM lg_parking_record WHERE parking_id = ? FOR UPDATE", id));
    }

    public void release(Long id) {
        jdbc.update("UPDATE lg_parking_record SET gate_released = 1 WHERE parking_id = ?", id);
    }

    public void exit(Long id) {
        jdbc.update("UPDATE lg_parking_record SET exit_time = CURRENT_TIMESTAMP WHERE parking_id = ?", id);
    }

    public List<Map<String, Object>> records(Long owner, String from, String to, int offset, int size) {
        return jdbc.queryForList("""
                SELECT r.*, b.charge_id, b.amount, b.charge_status FROM lg_parking_record r
                JOIN lg_parking_permit p ON p.permit_id = r.permit_id
                LEFT JOIN lg_charge_bill b ON b.source_type = 'PARK_ENTRY' AND b.source_id = r.parking_id
                WHERE p.owner_person_id = ? AND (? IS NULL OR DATE(r.entry_time) >= ?)
                  AND (? IS NULL OR DATE(r.entry_time) <= ?)
                ORDER BY r.entry_time DESC, r.parking_id DESC LIMIT ? OFFSET ?
                """, owner, from, from, to, to, size, offset);
    }

    public long count(Long owner, String from, String to) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM lg_parking_record r JOIN lg_parking_permit p ON p.permit_id = r.permit_id
                WHERE p.owner_person_id = ? AND (? IS NULL OR DATE(r.entry_time) >= ?)
                  AND (? IS NULL OR DATE(r.entry_time) <= ?)
                """, Long.class, owner, from, from, to, to);
    }

    public List<Map<String, Object>> bills(Long owner) {
        return jdbc.queryForList("""
                SELECT b.*, p.plate_no FROM lg_charge_bill b
                LEFT JOIN lg_parking_record r ON b.source_type = 'PARK_ENTRY' AND b.source_id = r.parking_id
                JOIN lg_parking_permit p ON p.permit_id = CASE WHEN b.source_type = 'PARK_ANNUAL' THEN b.source_id ELSE r.permit_id END
                WHERE b.person_id = ? AND b.source_type IN ('PARK_ANNUAL', 'PARK_ENTRY')
                ORDER BY b.charge_id DESC
                """, owner);
    }

    private Map<String, Object> first(List<Map<String, Object>> rows) { return rows.isEmpty() ? null : rows.get(0); }

    private Long insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }
}
