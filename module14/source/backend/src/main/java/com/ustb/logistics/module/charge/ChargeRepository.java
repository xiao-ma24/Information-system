package com.ustb.logistics.module.charge;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class ChargeRepository {

    private static final String BASE_SELECT = """
            SELECT b.charge_id, b.bill_no, b.person_id, p.name AS person_name,
                   p.department AS person_dept, b.charge_item, b.amount,
                   b.fee_period, b.due_date, b.charge_status, b.bill_date,
                   b.source_type, b.source_id, b.remark,
                   IFNULL((SELECT SUM(py.paid_amount) FROM lg_payment_bill py
                            WHERE py.charge_id = b.charge_id AND py.payment_status = 1), 0) AS paid_amount
              FROM lg_charge_bill b
              JOIN lg_person p ON p.person_id = b.person_id
            """;

    private final JdbcTemplate jdbc;

    public ChargeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Cond(String where, List<Object> args) {
    }

    private Cond cond(Long personId, Integer status, String item, String dateFrom, String dateTo) {
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (personId != null) {
            w.append(" AND b.person_id = ?");
            args.add(personId);
        }
        if (status != null) {
            w.append(" AND b.charge_status = ?");
            args.add(status);
        }
        if (item != null && !item.isBlank()) {
            w.append(" AND b.charge_item = ?");
            args.add(item);
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            w.append(" AND b.bill_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            w.append(" AND b.bill_date <= ?");
            args.add(dateTo);
        }
        return new Cond(w.toString(), args);
    }

    public List<Map<String, Object>> page(Long personId, Integer status, String item,
                                          String dateFrom, String dateTo, int offset, int size) {
        Cond c = cond(personId, status, item, dateFrom, dateTo);
        List<Object> args = new ArrayList<>(c.args());
        args.add(size);
        args.add(offset);
        return jdbc.queryForList(BASE_SELECT + c.where()
                + " ORDER BY b.bill_date DESC, b.charge_id DESC LIMIT ? OFFSET ?", args.toArray());
    }

    public long count(Long personId, Integer status, String item, String dateFrom, String dateTo) {
        Cond c = cond(personId, status, item, dateFrom, dateTo);
        Long n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lg_charge_bill b
                """ + c.where(), Long.class, c.args().toArray());
        return n == null ? 0 : n;
    }

    public Map<String, Object> findById(Long id) {
        List<Map<String, Object>> list = jdbc.queryForList(BASE_SELECT + " WHERE b.charge_id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    public Map<String, Object> findByIdForUpdate(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM lg_charge_bill WHERE charge_id = ? FOR UPDATE", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> findOwnedBill(Long id, long personId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                BASE_SELECT + " WHERE b.charge_id = ? AND b.person_id = ?", id, personId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<Map<String, Object>> findPersonalPayments(Long chargeId, long personId) {
        return jdbc.queryForList("""
                SELECT py.payment_no, py.paid_amount, py.pay_method, py.paid_at, py.payment_status,
                       CASE WHEN CHAR_LENGTH(py.transaction_no) > 4
                            THEN CONCAT('****', RIGHT(py.transaction_no, 4))
                            WHEN py.transaction_no IS NOT NULL AND py.transaction_no <> '' THEN '****'
                       END AS transaction_no
                  FROM lg_payment_bill py
                  JOIN lg_charge_bill b ON b.charge_id = py.charge_id
                 WHERE b.charge_id = ? AND b.person_id = ?
                 ORDER BY py.paid_at DESC, py.payment_id DESC
                """, chargeId, personId);
    }

    /** 缴费记录 */
    public List<Map<String, Object>> findPayments(Long chargeId) {
        return jdbc.queryForList("""
                SELECT py.payment_id, py.payment_no, py.paid_amount, py.pay_method,
                       py.transaction_no, py.paid_at, py.payment_status,
                       py.operator_id, op.name AS operator_name, py.payer_id, pa.name AS payer_name
                  FROM lg_payment_bill py
                  LEFT JOIN lg_person op ON op.person_id = py.operator_id
                  LEFT JOIN lg_person pa ON pa.person_id = py.payer_id
                 WHERE py.charge_id = ?
                 ORDER BY py.paid_at
                """, chargeId);
    }

    // ---------------- 收费标准 ----------------

    /** 取某收费项目在某天的有效单价；车辆类别可为空 */
    public Map<String, Object> findStandard(String chargeItem, String vehicleType, String onDate) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                SELECT standard_id, charge_item, vehicle_type, billing_unit, unit_price,
                       free_minutes, effective_from, effective_to
                  FROM lg_fee_standard
                 WHERE status = 1 AND charge_item = ?
                   AND (effective_from IS NULL OR effective_from <= ?)
                   AND (effective_to IS NULL OR effective_to >= ?)
                """);
        args.add(chargeItem);
        args.add(onDate);
        args.add(onDate);
        if (vehicleType == null || vehicleType.isBlank()) {
            sql.append(" AND (vehicle_type IS NULL OR vehicle_type = '')");
        } else {
            sql.append(" AND vehicle_type = ?");
            args.add(vehicleType);
        }
        sql.append(" ORDER BY effective_from DESC LIMIT 1");
        List<Map<String, Object>> list = jdbc.queryForList(sql.toString(), args.toArray());
        return list.isEmpty() ? null : list.get(0);
    }

    public List<Map<String, Object>> listStandards() {
        return jdbc.queryForList("""
                SELECT standard_id, charge_item, vehicle_type, billing_unit, unit_price,
                       free_minutes, effective_from, effective_to, status, remark
                  FROM lg_fee_standard
                 ORDER BY charge_item, vehicle_type
                """);
    }

    // ---------------- 抄表 ----------------

    public Map<String, Object> findReading(Long readingId) {
        List<Map<String, Object>> list = jdbc.queryForList("""
                SELECT r.reading_id, r.meter_no, r.dorm_id, r.period, r.prev_reading,
                       r.curr_reading, r.unit_price, r.reader_id, r.read_at,
                       p.name AS reader_name,
                       d.dorm_no, d.manager_id,
                       (r.curr_reading - r.prev_reading) AS usage_qty,
                       (SELECT c.person_id
                          FROM lg_dorm_checkin c
                          JOIN lg_bed b ON b.bed_id = c.bed_id
                         WHERE b.dorm_id = r.dorm_id AND c.status = 1
                         ORDER BY c.person_id LIMIT 1) AS occupant_id
                  FROM lg_meter_reading r
                  LEFT JOIN lg_person p ON p.person_id = r.reader_id
                  LEFT JOIN lg_dormitory d ON d.dorm_id = r.dorm_id
                 WHERE r.reading_id = ?
                """, readingId);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 可开单的抄表记录（同一记录只允许一张有效账单） */
    public List<Map<String, Object>> pendingReadings() {
        return jdbc.queryForList("""
                SELECT r.reading_id, r.meter_no, r.period, r.prev_reading, r.curr_reading,
                       r.unit_price, (r.curr_reading - r.prev_reading) AS usage_qty,
                       d.dorm_no, d.manager_id
                  FROM lg_meter_reading r
                  LEFT JOIN lg_dormitory d ON d.dorm_id = r.dorm_id
                 WHERE NOT EXISTS (
                       SELECT 1 FROM lg_charge_bill b
                        WHERE b.source_type = 'METER' AND b.source_id = r.reading_id
                          AND b.charge_status <> 3)
                 ORDER BY r.period DESC, r.meter_no
                """);
    }

    // ---------------- 停车 ----------------

    public Map<String, Object> findParking(Long parkingId) {
        List<Map<String, Object>> list = jdbc.queryForList("""
                SELECT pk.parking_id, pk.plate_no, pk.vehicle_type, pk.permit_id,
                       pk.entry_time, pk.exit_time, pk.gate_released,
                       TIMESTAMPDIFF(MINUTE, pk.entry_time, IFNULL(pk.exit_time, NOW())) AS park_minutes
                  FROM lg_parking_record pk
                 WHERE pk.parking_id = ?
                """, parkingId);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 可开单的停车记录 */
    public List<Map<String, Object>> pendingParkings() {
        return jdbc.queryForList("""
                SELECT pk.parking_id, pk.plate_no, pk.vehicle_type, pk.entry_time, pk.exit_time,
                       TIMESTAMPDIFF(MINUTE, pk.entry_time, IFNULL(pk.exit_time, NOW())) AS park_minutes
                  FROM lg_parking_record pk
                 WHERE pk.exit_time IS NOT NULL
                   AND NOT EXISTS (
                       SELECT 1 FROM lg_charge_bill b
                        WHERE (b.source_type = 'PARK_ENTRY' AND b.source_id = pk.parking_id)
                           OR (b.source_type = 'PARK_ANNUAL' AND b.source_id = pk.permit_id))
                   AND NOT EXISTS (
                       SELECT 1 FROM lg_charge_bill b
                        WHERE b.source_type = 'PARKING' AND b.source_id = pk.parking_id
                          AND b.charge_status <> 3)
                 ORDER BY pk.entry_time DESC
                """);
    }

    /** 是否已由停车自助服务（包年/单次）开过账单 */
    public boolean hasSelfServiceBill(Long parkingId) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lg_parking_record r
                 WHERE r.parking_id = ? AND (
                   EXISTS (SELECT 1 FROM lg_charge_bill b
                            WHERE b.source_type = 'PARK_ENTRY' AND b.source_id = r.parking_id)
                   OR EXISTS (SELECT 1 FROM lg_charge_bill b
                               WHERE b.source_type = 'PARK_ANNUAL' AND b.source_id = r.permit_id))
                """, Integer.class, parkingId);
        return n != null && n > 0;
    }

    public List<Map<String, Object>> summary(String from, String to) {
        return jdbc.queryForList("""
                SELECT b.charge_item, COUNT(*) AS cnt, SUM(b.amount) AS receivable,
                       SUM(IFNULL((SELECT SUM(py.paid_amount) FROM lg_payment_bill py
                                      WHERE py.charge_id = b.charge_id AND py.payment_status = 1), 0)) AS paid
                  FROM lg_charge_bill b
                 WHERE b.charge_status <> 3
                   AND b.charge_item NOT IN ('餐费', '物业费')
                   AND (? IS NULL OR DATE(b.bill_date) >= ?)
                   AND (? IS NULL OR DATE(b.bill_date) <= ?)
                 GROUP BY b.charge_item ORDER BY b.charge_item
                """, from, from, to, to);
    }

    // ---------------- 写入 ----------------

    public void insertBill(String billNo, Long personId, String chargeItem, BigDecimal amount,
                           String feePeriod, String dueDate, String sourceType, Long sourceId,
                           String remark) {
        jdbc.update("""
                        INSERT INTO lg_charge_bill
                            (bill_no, person_id, charge_item, amount, fee_period, due_date,
                             charge_status, source_type, source_id, remark)
                        VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, ?)
                        """,
                billNo, personId, chargeItem, amount, feePeriod, dueDate, sourceType, sourceId, remark);
    }

    public Long findIdByNo(String billNo) {
        List<Long> ids = jdbc.queryForList(
                "SELECT charge_id FROM lg_charge_bill WHERE bill_no = ?", Long.class, billNo);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public Map<String, Object> latestBill(long personId, String item) {
        var rows = jdbc.queryForList(BASE_SELECT + " WHERE b.person_id = ? AND b.charge_item = ? ORDER BY b.charge_id DESC LIMIT 1", personId, item);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertPayment(String paymentNo, Long chargeId, Long payerId, BigDecimal amount,
                              Integer payMethod, String transactionNo, Long operatorId) {
        jdbc.update("""
                        INSERT INTO lg_payment_bill
                            (payment_no, charge_id, payer_id, paid_amount, pay_method,
                             transaction_no, payment_status, operator_id)
                        VALUES (?, ?, ?, ?, ?, ?, 1, ?)
                        """,
                paymentNo, chargeId, payerId, amount, payMethod, transactionNo, operatorId);
    }

    public void updateChargeStatus(Long chargeId, int status) {
        jdbc.update("UPDATE lg_charge_bill SET charge_status = ? WHERE charge_id = ?", status, chargeId);
    }

    public BigDecimal paidSum(Long chargeId) {
        BigDecimal v = jdbc.queryForObject("""
                SELECT IFNULL(SUM(paid_amount), 0) FROM lg_payment_bill
                 WHERE charge_id = ? AND payment_status = 1
                """, BigDecimal.class, chargeId);
        return v == null ? BigDecimal.ZERO : v;
    }

    public BigDecimal paidSumForUpdate(Long chargeId) {
        return jdbc.queryForList("""
                SELECT paid_amount FROM lg_payment_bill
                 WHERE charge_id = ? AND payment_status = 1
                 FOR UPDATE
                """, BigDecimal.class, chargeId).stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void voidBill(Long chargeId) {
        jdbc.update("UPDATE lg_charge_bill SET charge_status = 3 WHERE charge_id = ?", chargeId);
    }

    // ---------------- 统计 ----------------

    public List<Map<String, Object>> statistics() {
        return jdbc.queryForList("""
                SELECT charge_item,
                       COUNT(*) AS bill_count,
                       SUM(amount) AS total_amount,
                       SUM(CASE WHEN charge_status = 2 THEN amount ELSE 0 END) AS paid_amount,
                       SUM(CASE WHEN charge_status IN (0, 1) THEN amount ELSE 0 END) AS unpaid_amount
                  FROM lg_charge_bill
                 WHERE charge_status <> 3
                 GROUP BY charge_item
                 ORDER BY total_amount DESC
                """);
    }

    public List<Map<String, Object>> topUnpaid(int limit) {
        return jdbc.queryForList("""
                SELECT b.charge_id, b.bill_no, p.name AS person_name, p.department,
                       b.charge_item, b.amount, b.due_date, b.charge_status
                  FROM lg_charge_bill b
                  JOIN lg_person p ON p.person_id = b.person_id
                 WHERE b.charge_status IN (0, 1)
                 ORDER BY b.due_date
                 LIMIT ?
                """, limit);
    }
}
