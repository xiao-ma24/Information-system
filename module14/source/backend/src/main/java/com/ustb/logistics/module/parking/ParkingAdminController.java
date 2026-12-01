package com.ustb.logistics.module.parking;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import com.ustb.logistics.util.CodeGenerator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import java.sql.Statement;
import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 车辆管理（仅办公室）：查看全校车辆出入、收费记录，维护包年车辆。
 */
@RestController
@RequestMapping("/api/parking/admin")
public class ParkingAdminController {

    private final JdbcTemplate jdbc;
    private final AccessService access;
    private final CodeGenerator codes;

    public ParkingAdminController(JdbcTemplate jdbc, AccessService access, CodeGenerator codes) {
        this.jdbc = jdbc;
        this.access = access;
        this.codes = codes;
    }

    private void requireOffice() {
        CurrentUser user = access.current();
        access.require(access.canManageVehicles(user), user, "管理全校车辆（需车辆管理中心）");
    }

    /** 全校车辆出入与缴费记录 */
    @GetMapping("/records")
    public ApiResult<Map<String, Object>> records(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(required = false) String plate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireOffice();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (dateFrom != null && !dateFrom.isBlank()) {
            where.append(" AND DATE(r.entry_time) >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            where.append(" AND DATE(r.entry_time) <= ?");
            args.add(dateTo);
        }
        if (plate != null && !plate.isBlank()) {
            where.append(" AND r.plate_no LIKE ?");
            args.add("%" + plate.trim() + "%");
        }
        String base = """
                FROM lg_parking_record r
                LEFT JOIN lg_parking_permit pm ON pm.permit_id = r.permit_id
                LEFT JOIN lg_person p ON p.person_id = pm.owner_person_id
                LEFT JOIN lg_charge_bill b ON b.source_type = 'PARK_ENTRY' AND b.source_id = r.parking_id
                LEFT JOIN lg_charge_bill ab ON ab.source_type = 'PARK_ANNUAL' AND ab.source_id = r.permit_id AND ab.charge_status = 2
                """ + where;
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + base, Long.class, args.toArray());
        int p = Math.max(1, page), s = Math.min(100, Math.max(1, size));
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(s);
        pageArgs.add((p - 1) * s);
        List<Map<String, Object>> list = jdbc.queryForList("""
                SELECT r.parking_id, r.plate_no, p.name AS owner_name, p.department AS owner_dept,
                       r.entry_time, r.exit_time, r.gate_released,
                       CASE WHEN ab.charge_id IS NOT NULL THEN 0
                            ELSE COALESCE(b.amount,
                                 LEAST(24, CEIL(GREATEST(0, TIMESTAMPDIFF(MINUTE, r.entry_time, IFNULL(r.exit_time, NOW())) - 15) / 60))
                                 * COALESCE((SELECT unit_price FROM lg_fee_standard
                                              WHERE charge_item = '校内停车计时' AND status = 1
                                              ORDER BY standard_id DESC LIMIT 1), 5))
                       END AS fee,
                       CASE WHEN ab.charge_id IS NOT NULL THEN '包年'
                            WHEN r.exit_time IS NULL THEN '在停'
                            WHEN b.charge_status = 2 THEN '已缴'
                            WHEN b.charge_id IS NOT NULL THEN '未缴'
                            ELSE '未开单' END AS pay_status
                """ + base + " ORDER BY r.entry_time DESC LIMIT ? OFFSET ?", pageArgs.toArray());
        return ApiResult.ok(Map.of("list", list, "total", total, "page", p, "size", s));
    }

    /** 全部包年车辆 */
    @GetMapping("/permits")
    public ApiResult<List<Map<String, Object>>> permits() {
        requireOffice();
        return ApiResult.ok(jdbc.queryForList("""
                SELECT pm.permit_id, pm.plate_no, pm.owner_person_id, p.name AS owner_name,
                       p.department AS owner_dept, pm.valid_from, pm.valid_to, pm.status
                  FROM lg_parking_permit pm
                  LEFT JOIN lg_person p ON p.person_id = pm.owner_person_id
                 ORDER BY pm.permit_id DESC
                """));
    }

    /** 老师已登记的车辆（包年只能从这些车里选） */
    @GetMapping("/teacher-vehicles")
    public ApiResult<List<Map<String, Object>>> teacherVehicles() {
        requireOffice();
        return ApiResult.ok(jdbc.queryForList("""
                SELECT pm.plate_no, pm.owner_person_id, p.name AS owner_name, p.department
                  FROM lg_parking_permit pm
                  JOIN lg_person p ON p.person_id = pm.owner_person_id
                 WHERE p.person_category = '教职工'
                   AND NOT EXISTS (SELECT 1 FROM lg_parking_permit x WHERE x.plate_no = pm.plate_no
                                    AND x.status = 1 AND x.valid_to IS NOT NULL AND x.valid_to >= CURRENT_DATE)
                 GROUP BY pm.plate_no, pm.owner_person_id, p.name, p.department
                 ORDER BY pm.plate_no
                """));
    }

    /** 新增包年车辆 */
    @PostMapping("/permits")
    public ApiResult<Map<String, Object>> create(@RequestBody CreateReq req) {
        requireOffice();
        String plate = req.plateNo() == null ? "" : req.plateNo().trim().toUpperCase(java.util.Locale.ROOT);
        if (!plate.matches("[\\p{IsHan}][A-Z][A-Z0-9]{5,6}")) throw new BizException("请输入有效的车牌号");
        var permits = jdbc.queryForList("""
                SELECT pm.owner_person_id, p.person_category
                  FROM lg_parking_permit pm JOIN lg_person p ON p.person_id = pm.owner_person_id
                 WHERE pm.plate_no = ? ORDER BY pm.permit_id DESC LIMIT 1
                """, plate);
        if (permits.isEmpty()) throw new BizException("该车牌还没有老师登记，不能办理包年");
        var pm0 = permits.get(0);
        if (!"教职工".equals(pm0.get("person_category"))) throw new BizException("该车牌登记人不是老师");
        Long ownerId = ((Number) pm0.get("owner_person_id")).longValue();
        Integer active = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lg_parking_permit
                 WHERE plate_no = ? AND status = 1 AND valid_to IS NOT NULL AND valid_to >= CURRENT_DATE
                """, Integer.class, plate);
        if (active != null && active > 0) throw new BizException(409, "该车牌已有生效中的包年记录");
        String from = req.validFrom() == null || req.validFrom().isBlank()
                ? LocalDate.now().toString() : req.validFrom();
        // 截止日期随生效日期自动计算：一年减一天
        String to = LocalDate.parse(from).plusYears(1).minusDays(1).toString();
        var pending = jdbc.queryForList("SELECT permit_id FROM lg_parking_permit WHERE plate_no = ? AND status IN (0, 1) ORDER BY permit_id DESC LIMIT 1", plate);
        if (pending.isEmpty()) throw new BizException("该车牌还没有老师登记");
        Long permitId = ((Number) pending.get(0).get("permit_id")).longValue();
        jdbc.update("UPDATE lg_parking_permit SET valid_from = ?, valid_to = ?, status = 0 WHERE permit_id = ?", from, to, permitId);
        BigDecimal price;
        try {
            price = jdbc.queryForObject("""
                    SELECT unit_price FROM lg_fee_standard
                     WHERE charge_item = '校内停车包年' AND status = 1
                     ORDER BY standard_id DESC LIMIT 1
                    """, BigDecimal.class);
        } catch (Exception e) {
            price = new BigDecimal("600.00");
        }
        // 新增包年车辆即生成一年的租车位费账单，车主在我的账单缴费后生效
        jdbc.update("""
                INSERT INTO lg_charge_bill (bill_no, person_id, charge_item, amount, fee_period, due_date,
                                            charge_status, source_type, source_id, remark)
                VALUES (?, ?, '校内停车包年', ?, '一年', DATE_ADD(CURRENT_DATE, INTERVAL 7 DAY), 0,
                        'PARK_ANNUAL', ?, ?)
                """, codes.next("SF"), ownerId, price, permitId, "办公室登记包年车辆 " + plate);
        return ApiResult.ok(Map.of("plateNo", plate, "validFrom", from, "validTo", to, "amount", price));
    }

    /** 删除包年车辆：有历史记录时改为停用，避免破坏出入流水 */
    @DeleteMapping("/permits/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        requireOffice();
        Integer records = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lg_parking_record WHERE permit_id = ?", Integer.class, id);
        if (records != null && records > 0) {
            jdbc.update("UPDATE lg_parking_permit SET status = 0 WHERE permit_id = ?", id);
        } else {
            jdbc.update("DELETE FROM lg_parking_permit WHERE permit_id = ?", id);
        }
        return ApiResult.ok();
    }

    public record CreateReq(String plateNo, Long ownerPersonId, String validFrom, String validTo) {
    }
}
