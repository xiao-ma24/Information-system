package com.campus.clinic.service;

import com.campus.clinic.common.ApiException;
import com.campus.clinic.db.Db;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ClinicService {

    public static final long DAY = 86_400_000L;
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZONE);

    public final Db db;
    public final CodingService codes;
    private final ExternalIdentityService identities;

    public ClinicService(Db db, CodingService codes, ExternalIdentityService identities) {
        this.db = db;
        this.codes = codes;
        this.identities = identities;
    }

    public String today() {
        return LocalDate.now(ZONE).toString();
    }

    public long now() {
        return System.currentTimeMillis();
    }

    public Map<String, Object> one(String sql, Object... args) {
        return db.one(sql, args);
    }

    public List<Map<String, Object>> all(String sql, Object... args) {
        return db.all(sql, args);
    }

    public static String str(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    public static long num(Map<String, Object> row, String key) {
        return numItem(row == null ? null : row.get(key));
    }

    public static long numItem(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException error) {
            return 0;
        }
    }

    public static String text(Object value, String label, int max) {
        String trimmed = value == null ? "" : String.valueOf(value).trim();
        if (trimmed.isEmpty() || trimmed.length() > max) {
            throw ApiException.badRequest("请填写" + label + "，最多 " + max + " 个字符");
        }
        return trimmed;
    }

    public static long integer(Object value, String label, long max) {
        long parsed;
        if (value instanceof Number number) {
            parsed = number.longValue();
            if (number.doubleValue() != parsed) {
                throw ApiException.badRequest(label + "须为 1 至 " + max + " 的整数");
            }
        } else if (value instanceof String string && string.matches("\\d{1,9}")) {
            parsed = Long.parseLong(string);
        } else {
            throw ApiException.badRequest(label + "须为 1 至 " + max + " 的整数");
        }
        if (parsed <= 0 || parsed > max) {
            throw ApiException.badRequest(label + "须为 1 至 " + max + " 的整数");
        }
        return parsed;
    }

    public static String dayValue(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (!text.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw ApiException.badRequest("请填写有效日期");
        }
        try {
            LocalDate.parse(text);
        } catch (Exception error) {
            throw ApiException.badRequest("请填写有效日期");
        }
        return text;
    }

    public Map<String, Object> found(Map<String, Object> row, String message) {
        if (row == null) {
            throw ApiException.notFound(message);
        }
        return row;
    }

    public static void conflict(boolean valid, String message) {
        if (!valid) {
            throw ApiException.conflict(message);
        }
    }

    public void audit(String actor, String action, String target) {
        db.run("INSERT INTO hos_audit(actor,action,target,created_at) VALUES(?,?,?,?)", actor, action, target, now());
    }

    public List<Map<String, Object>> drugs() {
        return db.all("SELECT d.*, COALESCE(SUM(s.quantity),0) AS stock FROM hos_drug d "
            + "LEFT JOIN hos_stock s ON s.drug_id=d.id AND s.expiry>=? GROUP BY d.id ORDER BY d.name", today());
    }

    public List<Map<String, Object>> schedules() {
        return db.all("SELECT s.*, COUNT(e.id)+COALESCE(q.demo_booked,0) AS booked, COALESCE(q.frozen,0) AS frozen "
            + "FROM hos_schedule s LEFT JOIN hos_encounter e ON e.schedule_id=s.id AND e.status<>'cancelled' "
            + "LEFT JOIN hos_portal_quota q ON q.schedule_id=s.id WHERE s.day>=? GROUP BY s.id "
            + "ORDER BY s.day, CASE s.shift WHEN '上午' THEN 1 ELSE 2 END, s.doctor", today());
    }

    public List<Map<String, Object>> restrictions(String patientId, String excludeId) {
        return db.all("SELECT i.drug_group, d.name, i.days, r.paid_at, "
            + "COALESCE(r.dispensed_at,r.paid_at)+i.days*" + DAY + " AS expires_at "
            + "FROM hos_prescription r JOIN hos_encounter e ON e.id=r.encounter_id "
            + "JOIN hos_prescription_item i ON i.prescription_id=r.id JOIN hos_drug d ON d.id=i.drug_id "
            + "WHERE e.patient_id=? AND r.id<>? AND r.status IN ('paid','dispensed') "
            + "AND COALESCE(r.dispensed_at,r.paid_at)+i.days*" + DAY + ">? ORDER BY expires_at DESC",
            patientId, excludeId == null ? "" : excludeId, now());
    }

    /** 同药疗程内重复开立的提醒项（不再直接拦截，交由医生判断）。 */
    public List<Map<String, Object>> duplicateWarnings(String patientId, List<Map<String, Object>> items, String excludeId) {
        List<Map<String, Object>> warnings = new ArrayList<>();
        for (Map<String, Object> blocked : restrictions(patientId, excludeId)) {
            String group = str(blocked, "drug_group");
            for (Map<String, Object> item : items) {
                if (group.equals(str(item, "drug_group"))) {
                    Map<String, Object> row = new LinkedHashMap<>(blocked);
                    row.put("drug_id", str(item, "drug_id"));
                    row.put("request_quantity", num(item, "quantity"));
                    row.put("request_days", num(item, "days"));
                    row.put("expires_text", TIME.format(java.time.Instant.ofEpochMilli(num(blocked, "expires_at"))));
                    warnings.add(row);
                }
            }
        }
        return warnings;
    }

    /** 患者近期（默认 90 天）处方记录，供开方 / 审方时翻阅。 */
    public List<Map<String, Object>> recentPrescriptions(String patientId, int days, String excludeId) {
        long since = now() - Math.max(1, Math.min(days <= 0 ? 90 : days, 365)) * DAY;
        List<Map<String, Object>> records = db.all("SELECT r.id, r.status, r.created_at, r.paid_at, r.dispensed_at, "
            + "r.duplicate_ack, e.id AS encounter_id, s.department, s.doctor, s.day AS visit_day "
            + "FROM hos_prescription r JOIN hos_encounter e ON e.id=r.encounter_id "
            + "JOIN hos_schedule s ON s.id=e.schedule_id "
            + "WHERE e.patient_id=? AND r.created_at>=? AND r.id<>? ORDER BY r.created_at DESC LIMIT 20",
            patientId, since, excludeId == null ? "" : excludeId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> record : records) {
            List<Map<String, Object>> items = db.all("SELECT i.drug_id, d.name, d.specification, d.unit, i.quantity, i.days, "
                + "i.instructions, i.drug_group FROM hos_prescription_item i JOIN hos_drug d ON d.id=i.drug_id "
                + "WHERE i.prescription_id=? ORDER BY d.name", str(record, "id"));
            Map<String, Object> row = new LinkedHashMap<>(record);
            row.put("items", items);
            row.put("created_text", TIME.format(java.time.Instant.ofEpochMilli(num(record, "created_at"))));
            row.put("status_label", switch (str(record, "status")) {
                case "review" -> "待审方";
                case "payment" -> "待收费";
                case "paid" -> "待取药";
                case "dispensed" -> "已发药";
                case "cancelled" -> "已撤销";
                case "refunded" -> "已退费";
                default -> str(record, "status");
            });
            out.add(row);
        }
        return out;
    }

    public void checkPurchase(String patientId, List<Map<String, Object>> items, String excludeId) {
        for (Map<String, Object> blocked : restrictions(patientId, excludeId)) {
            String group = str(blocked, "drug_group");
            for (Map<String, Object> item : items) {
                if (group.equals(str(item, "drug_group"))) {
                    long expires = num(blocked, "expires_at");
                    String at = TIME.format(java.time.Instant.ofEpochMilli(expires));
                    throw ApiException.conflict("DUPLICATE_MEDICATION",
                        str(blocked, "name") + "仍在 " + num(blocked, "days") + " 天疗程内，可于 " + at + " 后购买", blocked);
                }
            }
        }
    }

    public void checkStock(List<Map<String, Object>> items) {
        Map<String, Long> stock = new HashMap<>();
        for (Map<String, Object> drug : drugs()) {
            stock.put(str(drug, "id"), num(drug, "stock"));
        }
        for (Map<String, Object> item : items) {
            long available = stock.getOrDefault(str(item, "drug_id"), 0L);
            long quantity = num(item, "quantity");
            if (quantity > available) {
                throw ApiException.conflict("INSUFFICIENT_STOCK",
                    str(item, "name") + "库存不足，当前剩余 " + available + " " + str(item, "unit"));
            }
        }
    }

    public List<Map<String, Object>> listItems(String id) {
        return db.all("SELECT i.*, d.name, d.specification, d.unit FROM hos_prescription_item i "
            + "JOIN hos_drug d ON d.id=i.drug_id WHERE prescription_id=? ORDER BY d.name", id);
    }

    public List<Map<String, Object>> patients() {
        return db.all("SELECT * FROM hos_patient ORDER BY name, campus_id");
    }

    public List<Map<String, Object>> visits() {
        return db.all("SELECT e.*, p.name, p.campus_id, s.day, s.shift, s.department, s.doctor "
            + "FROM hos_encounter e JOIN hos_patient p ON p.id=e.patient_id JOIN hos_schedule s ON s.id=e.schedule_id "
            + "WHERE s.day=? AND e.status<>'cancelled' "
            + "ORDER BY CASE e.status WHEN 'active' THEN 1 WHEN 'waiting' THEN 2 ELSE 3 END, s.shift, e.sequence", today());
    }

    public Map<String, Object> visitCreate(Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> schedule = found(db.one("SELECT * FROM hos_schedule WHERE id=?",
                Objects.toString(body.get("schedule_id"), "")), "排班不存在");
            conflict(num(schedule, "closed") == 0 && str(schedule, "day").compareTo(today()) >= 0, "当前排班已关闭或已过期");
            String campusId = text(body.get("campus_id"), "患者编号或身份证号码", 24);
            String name = text(body.get("name"), "姓名", 40);
            String externalId = Objects.toString(body.get("external_id"), "").trim();
            Map<String, Object> external = externalId.isEmpty() ? null : identities.lookup(externalId);
            if (!externalId.isEmpty() && external == null) {
                throw ApiException.badRequest("学号/工号未在共享学生或教职工库中找到");
            }
            if (external != null && !name.equals(str(external, "name"))) {
                throw ApiException.badRequest("姓名与共享库档案不一致，请核对");
            }
            String complaint = text(body.get("complaint"), "主诉", 300);
            Map<String, Object> patient = db.one("SELECT * FROM hos_patient WHERE campus_id=? OR id IN "
                + "(SELECT object_key FROM hos_business_code WHERE entity='patient' AND legacy=?)", campusId, campusId);
            if (patient != null) {
                conflict(name.equals(str(patient, "name")), "该患者已建档，请核对患者姓名");
                if (!externalId.isEmpty()) {
                    identities.linkPatient(str(patient, "id"), externalId);
                }
            } else {
                if (!campusId.matches("(?i)^\\d{17}[\\dX]$")) {
                    throw ApiException.badRequest("新患者请提供 18 位身份证号码");
                }
                String id = UUID.randomUUID().toString();
                db.run("INSERT INTO hos_patient (id,campus_id,name) VALUES(?,?,?)", id, campusId, name);
                if (!externalId.isEmpty()) {
                    identities.linkPatient(id, externalId);
                }
                String code = codes.patient(id, "3", campusId);
                db.run("UPDATE hos_patient SET campus_id=? WHERE id=?", code, id);
                patient = new LinkedHashMap<>();
                patient.put("id", id);
                patient.put("campus_id", code);
                patient.put("name", name);
            }
            String patientId = str(patient, "id");
            Map<String, Object> existing = db.one("SELECT id, complaint FROM hos_encounter WHERE patient_id=? "
                + "AND schedule_id=? AND status<>'cancelled'", patientId, str(schedule, "id"));
            if (existing != null && complaint.equals(str(existing, "complaint"))) {
                return Map.of("id", str(existing, "id"));
            }
            conflict(existing == null, "该患者在此排班已有挂号");
            Map<String, Object> counters = db.one("SELECT COUNT(CASE WHEN status<>'cancelled' THEN 1 END) AS booked, "
                + "COALESCE(MAX(sequence),0)+1 AS sequence FROM hos_encounter WHERE schedule_id=?", str(schedule, "id"));
            Map<String, Object> quota = db.one("SELECT frozen, demo_booked FROM hos_portal_quota WHERE schedule_id=?", str(schedule, "id"));
            long booked = num(counters, "booked") + (quota == null ? 0 : num(quota, "frozen") + num(quota, "demo_booked"));
            conflict(booked < num(schedule, "capacity"), "该时段号源已满");
            String id = UUID.randomUUID().toString();
            db.run("INSERT INTO hos_encounter VALUES(?,?,?,?,?,?,?,?)", id, patientId, str(schedule, "id"),
                num(counters, "sequence"), "waiting", complaint, "", now());
            audit("挂号窗口", "患者挂号", name);
            return Map.of("id", id);
        });
    }

    public Map<String, Object> visitAction(String id, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> visit = found(db.one("SELECT e.*, p.name, s.doctor, s.day FROM hos_encounter e "
                + "JOIN hos_patient p ON p.id=e.patient_id JOIN hos_schedule s ON s.id=e.schedule_id WHERE e.id=?", id),
                "就诊记录不存在");
            String action = Objects.toString(body.get("action"), "");
            Map<String, String> before = Map.of("start", "waiting", "complete", "active", "cancel", "waiting");
            Map<String, String> after = Map.of("start", "active", "complete", "completed", "cancel", "cancelled");
            Map<String, String> labels = Map.of("start", "开始接诊", "complete", "完成就诊", "cancel", "取消挂号");
            if (!before.containsKey(action)) {
                throw ApiException.badRequest("无效的就诊操作");
            }
            if ("start".equals(action)) {
                conflict(str(visit, "day").equals(today()), "请在预约当日开始接诊");
            }
            if (str(visit, "status").equals(after.get(action))) {
                return Map.of("id", id);
            }
            conflict(str(visit, "status").equals(before.get(action)), "当前就诊状态无法执行此操作");
            String diagnosis = "complete".equals(action) ? text(body.get("diagnosis"), "诊断与病历", 300) : str(visit, "diagnosis");
            if ("complete".equals(action)) {
                db.run("UPDATE hos_portal_record SET diagnosis=? WHERE encounter_id=?", diagnosis, id);
            }
            db.run("UPDATE hos_encounter SET status=?, diagnosis=? WHERE id=?", after.get(action), diagnosis, id);
            audit(str(visit, "doctor"), labels.get(action), str(visit, "name"));
            return Map.of("id", id);
        });
    }

    public List<Map<String, Object>> prescriptions() {
        List<Map<String, Object>> rows = db.all("SELECT r.*, p.name AS patient_name, p.campus_id, e.patient_id, s.doctor, "
            + "supply.marked_at, supply.refund_requested_at FROM hos_prescription r "
            + "JOIN hos_encounter e ON e.id=r.encounter_id JOIN hos_patient p ON p.id=e.patient_id "
            + "JOIN hos_schedule s ON s.id=e.schedule_id "
            + "LEFT JOIN hos_prescription_supply supply ON supply.prescription_id=r.id "
            + "ORDER BY r.created_at DESC, r.id DESC");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> record : rows) {
            List<Map<String, Object>> items = listItems(str(record, "id"));
            long amount = 0;
            for (Map<String, Object> item : items) {
                amount += num(item, "quantity") * num(item, "unit_price");
            }
            Map<String, Object> row = new LinkedHashMap<>(record);
            row.put("items", items);
            row.put("amount", amount);
            out.add(row);
        }
        return out;
    }

    public Map<String, Object> prescriptionCreate(Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> visit = found(db.one("SELECT e.*, p.name, s.doctor FROM hos_encounter e "
                + "JOIN hos_patient p ON p.id=e.patient_id JOIN hos_schedule s ON s.id=e.schedule_id WHERE e.id=?",
                Objects.toString(body.get("encounter_id"), "")), "就诊记录不存在");
            Object requestId = body.get("request_id");
            if (requestId == null || !String.valueOf(requestId).matches("^[a-zA-Z0-9-]{1,60}$")) {
                throw ApiException.badRequest("请求编号格式无效");
            }
            String id = String.valueOf(requestId);
            Map<String, Object> existing = db.one("SELECT encounter_id FROM hos_prescription WHERE id=?", id);
            if (existing != null) {
                conflict(str(existing, "encounter_id").equals(str(visit, "id")), "处方请求编号已使用");
                return Map.of("id", id);
            }
            conflict("active".equals(str(visit, "status")), "请先接诊，再开立处方");
            Object rawItems = body.get("items");
            if (!(rawItems instanceof List<?> list) || list.isEmpty() || list.size() > 20) {
                throw ApiException.badRequest("请添加 1 至 20 项药品");
            }
            Map<String, Map<String, Object>> catalog = new HashMap<>();
            for (Map<String, Object> drug : drugs()) {
                catalog.put(str(drug, "id"), drug);
            }
            List<Map<String, Object>> items = new ArrayList<>();
            for (Object raw : list) {
                if (!(raw instanceof Map)) {
                    throw ApiException.badRequest("处方药品格式有误");
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> item = (Map<String, Object>) raw;
                Map<String, Object> drug = catalog.get(Objects.toString(item.get("drug_id"), ""));
                if (drug == null) {
                    throw ApiException.notFound("药品不存在");
                }
                Map<String, Object> row = new LinkedHashMap<>(drug);
                row.put("drug_id", str(drug, "id"));
                row.put("days", integer(item.get("days"), "疗程天数", 365));
                row.put("quantity", integer(item.get("quantity"), "开药数量", 10000));
                row.put("instructions", text(item.get("instructions"), "用法用量", 300));
                items.add(row);
            }
            java.util.Set<String> groups = new java.util.HashSet<>();
            for (Map<String, Object> item : items) {
                if (!groups.add(str(item, "drug_group"))) {
                    throw ApiException.badRequest("同张处方请合并同种药品");
                }
            }
            List<Map<String, Object>> duplicates = duplicateWarnings(str(visit, "patient_id"), items, "");
            boolean confirmDuplicate = "true".equalsIgnoreCase(Objects.toString(body.get("confirm_duplicate"), ""));
            if (!duplicates.isEmpty() && !confirmDuplicate) {
                Map<String, Object> warning = duplicates.get(0);
                throw ApiException.conflict("DUPLICATE_MEDICATION",
                    "患者近期已开立同种药品（" + str(warning, "name") + "），上次疗程可至 " + str(warning, "expires_text")
                        + " 结束。请核对后决定是否仍然开立。",
                    Map.of("warnings", duplicates, "recent", recentPrescriptions(str(visit, "patient_id"), 90, "")));
            }
            checkStock(items);
            db.run("INSERT INTO hos_prescription (id,encounter_id,status,created_at,paid_at,dispensed_at,duplicate_ack) "
                + "VALUES(?,?,?,?,?,?,?)", id, str(visit, "id"), "review", now(), null, null,
                duplicates.isEmpty() ? 0 : 1);
            codes.document("prescription", id, "CF", today());
            for (Map<String, Object> item : items) {
                db.run("INSERT INTO hos_prescription_item VALUES(?,?,?,?,?,?,?)", id, str(item, "drug_id"),
                    str(item, "drug_group"), num(item, "quantity"), num(item, "days"), str(item, "instructions"),
                    num(item, "price"));
            }
            audit(str(visit, "doctor"), "开立处方", str(visit, "name"));
            return Map.of("id", id);
        });
    }

    public Map<String, Object> prescriptionAction(String id, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> record = found(db.one("SELECT r.*, e.patient_id, p.name FROM hos_prescription r "
                + "JOIN hos_encounter e ON e.id=r.encounter_id JOIN hos_patient p ON p.id=e.patient_id WHERE r.id=?", id),
                "处方不存在");
            Map<String, Object> supply = db.one("SELECT * FROM hos_prescription_supply WHERE prescription_id=?", id);
            String action = Objects.toString(body.get("action"), "");
            if (List.of("supply-hold", "supply-refund", "supply-resume").contains(action)) {
                conflict("paid".equals(str(record, "status")), "仅已缴费且未发药的处方可以处理缺药");
                if ("supply-hold".equals(action)) {
                    if (supply != null) {
                        return Map.of("id", id);
                    }
                    Map<String, Long> stock = new HashMap<>();
                    for (Map<String, Object> drug : drugs()) {
                        stock.put(str(drug, "id"), num(drug, "stock"));
                    }
                    for (Map<String, Object> item : listItems(id)) {
                        conflict(num(item, "quantity") > stock.getOrDefault(str(item, "drug_id"), 0L), "库存已足，可直接发药");
                    }
                    db.run("INSERT INTO hos_prescription_supply VALUES(?,?,NULL)", id, now());
                } else {
                    conflict(supply != null, "请先登记缺药");
                    boolean requestRefund = "supply-refund".equals(action);
                    if (requestRefund == (supply.get("refund_requested_at") != null)) {
                        return Map.of("id", id);
                    }
                    db.run("UPDATE hos_prescription_supply SET refund_requested_at=? WHERE prescription_id=?",
                        requestRefund ? now() : null, id);
                }
                return Map.of("id", id);
            }
            return recordRunningPrescription(record, id, action, body);
        });
    }

    private Map<String, Object> recordRunningPrescription(Map<String, Object> record, String id, String action, Map<String, Object> body) {
        Map<String, List<String>> before = new HashMap<>();
        before.put("approve", List.of("review"));
        before.put("pay", List.of("payment"));
        before.put("dispense", List.of("paid"));
        before.put("cancel", List.of("review", "payment"));
        before.put("refund", List.of("paid"));
        Map<String, String> after = Map.of("approve", "payment", "pay", "paid", "dispense", "dispensed",
            "cancel", "cancelled", "refund", "refunded");
        Map<String, String> actor = Map.of("approve", "药房窗口", "pay", "收费窗口", "dispense", "药房窗口",
            "cancel", "药房窗口", "refund", "收费窗口");
        Map<String, String> label = Map.of("approve", "审核处方", "pay", "模拟收费", "dispense", "发药出库",
            "cancel", "撤销处方", "refund", "未取药模拟退费");
        if (!before.containsKey(action)) {
            throw ApiException.badRequest("无效的处方操作");
        }
        if (str(record, "status").equals(after.get(action))) {
            return Map.of("id", id, "status", str(record, "status"));
        }
        conflict(before.get(action).contains(str(record, "status")), "当前处方状态无法执行此操作");
        Map<String, Object> supply = db.one("SELECT * FROM hos_prescription_supply WHERE prescription_id=?", id);
        if ("dispense".equals(action)) {
            conflict(supply == null || supply.get("refund_requested_at") == null, "该处方正在办理退费，请先撤回退费转办");
        }
        List<Map<String, Object>> items = listItems(id);
        long now = now();
        if (List.of("approve", "pay", "dispense").contains(action)) {
            if (num(record, "duplicate_ack") == 0) {
                checkPurchase(str(record, "patient_id"), items, id);
            }
            checkStock(items);
        }
        if ("approve".equals(action)) {
            String reviewNote = Objects.toString(body.get("note"), "").trim();
            if (reviewNote.length() > 500) {
                throw ApiException.badRequest("审方意见不能超过 500 个字符");
            }
            String reviewer = Objects.toString(body.get("_reviewer"), actor.get(action)).trim();
            db.run("UPDATE hos_prescription SET review_note=?, reviewed_by=?, reviewed_at=? WHERE id=?",
                reviewNote.isEmpty() ? null : reviewNote, reviewer, now, id);
        }
        if ("dispense".equals(action)) {
            for (Map<String, Object> item : items) {
                List<Map<String, Object>> batches = db.all("SELECT id, quantity FROM hos_stock "
                    + "WHERE drug_id=? AND expiry>=? AND quantity>0 ORDER BY expiry, id",
                    str(item, "drug_id"), today());
                long remaining = num(item, "quantity");
                for (Map<String, Object> batch : batches) {
                    long deducted = Math.min(remaining, num(batch, "quantity"));
                    db.run("UPDATE hos_stock SET quantity=quantity-? WHERE id=?", deducted, str(batch, "id"));
                    db.run("INSERT INTO hos_stock_flow VALUES(?,?,?,?,?)", UUID.randomUUID().toString(),
                        str(batch, "id"), id, -deducted, now);
                    remaining -= deducted;
                    if (remaining == 0) {
                        break;
                    }
                }
                conflict(remaining == 0, str(item, "name") + "库存已变化，请重新确认");
            }
        }
        db.run("UPDATE hos_prescription SET status=?, paid_at=?, dispensed_at=? WHERE id=?",
            after.get(action), "pay".equals(action) ? now : record.get("paid_at"),
            "dispense".equals(action) ? now : record.get("dispensed_at"), id);
        audit(actor.get(action), label.get(action), str(record, "name"));
        return Map.of("id", id, "status", after.get(action));
    }

    public List<Map<String, Object>> batches() {
        return db.all("SELECT s.*, d.name, d.unit FROM hos_stock s JOIN hos_drug d ON d.id=s.drug_id "
            + "ORDER BY s.expiry, s.batch");
    }

    public Map<String, Object> stockReceive(Map<String, Object> body) {
        return db.inTx(() -> {
            Object requestId = body.get("request_id");
            if (requestId == null || !String.valueOf(requestId).matches("^[a-zA-Z0-9-]{1,60}$")) {
                throw ApiException.badRequest("请求编号格式无效");
            }
            String id = String.valueOf(requestId);
            Map<String, Object> existing = db.one("SELECT id FROM hos_stock_flow WHERE id=? AND quantity>0", id);
            if (existing != null) {
                return Map.of("id", id);
            }
            Map<String, Object> drug = found(db.one("SELECT * FROM hos_drug WHERE id=?",
                Objects.toString(body.get("drug_id"), "")), "药品不存在");
            String batch = text(body.get("batch"), "批号", 40);
            String expiry = dayValue(body.get("expiry"));
            long quantity = integer(body.get("quantity"), "入库数量", 10000);
            if (expiry.compareTo(today()) < 0) {
                throw ApiException.badRequest("过期药品不可入库");
            }
            db.run("INSERT INTO hos_stock VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE quantity=quantity+VALUES(quantity)",
                UUID.randomUUID().toString(), str(drug, "id"), batch, expiry, quantity);
            Map<String, Object> stock = db.one("SELECT id FROM hos_stock WHERE drug_id=? AND batch=? AND expiry=?",
                str(drug, "id"), batch, expiry);
            db.run("INSERT INTO hos_stock_flow VALUES(?,?,?,?,?)", id, str(stock, "id"), null, quantity, now());
            audit("药房窗口", "药品入库", str(drug, "name"));
            return Map.of("id", id);
        });
    }

    public List<Map<String, Object>> healthRecords() {
        return db.all("SELECT h.*, p.name, p.campus_id FROM hos_health_record h JOIN hos_patient p ON p.id=h.patient_id "
            + "ORDER BY h.day DESC, h.id DESC");
    }

    public Map<String, Object> healthCreate(Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> patient = found(db.one("SELECT * FROM hos_patient WHERE id=?",
                Objects.toString(body.get("patient_id"), "")), "患者不存在");
            if (!List.of("exam", "followup").contains(Objects.toString(body.get("kind"), ""))) {
                throw ApiException.badRequest("请选择体检或随访");
            }
            String id = UUID.randomUUID().toString();
            db.run("INSERT INTO hos_health_record VALUES(?,?,?,?,?,?,?)", id, str(patient, "id"),
                Objects.toString(body.get("kind")), dayValue(body.get("day")), text(body.get("notes"), "事项摘要", 300),
                "pending", "");
            audit("健康管理窗口", "登记健康事项", str(patient, "name"));
            return Map.of("id", id);
        });
    }

    public Map<String, Object> healthComplete(String id, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> record = found(db.one("SELECT * FROM hos_health_record WHERE id=?", id), "健康记录不存在");
            if ("done".equals(str(record, "status"))) {
                return Map.of("id", id);
            }
            db.run("UPDATE hos_health_record SET status='done', result=? WHERE id=?",
                text(body.get("result"), "处理结果", 300), id);
            audit("健康管理窗口", "办结健康事项", id);
            return Map.of("id", id);
        });
    }

    public Map<String, Object> scheduleCreate(Map<String, Object> body) {
        return db.inTx(() -> {
            String day = dayValue(body.get("day"));
            if (day.compareTo(today()) < 0) {
                throw ApiException.badRequest("排班日期不能早于今天");
            }
            if (!List.of("上午", "下午").contains(Objects.toString(body.get("shift"), ""))) {
                throw ApiException.badRequest("请选择排班时段");
            }
            String department = text(body.get("department"), "科室", 40);
            String doctor = text(body.get("doctor"), "医生姓名", 40);
            long capacity = integer(body.get("capacity"), "号源数", 300);
            conflict(db.one("SELECT id FROM hos_schedule WHERE day=? AND shift=? AND doctor=?",
                day, Objects.toString(body.get("shift")), doctor) == null, "该医生在此时段已有排班");
            String id = UUID.randomUUID().toString();
            db.run("INSERT INTO hos_schedule VALUES(?,?,?,?,?,?,0)", id, day, Objects.toString(body.get("shift")),
                department, doctor, capacity);
            audit("运营管理窗口", "新增医生排班", doctor);
            return Map.of("id", id);
        });
    }

    public Map<String, Object> scheduleClose(String id) {
        return db.inTx(() -> {
            Map<String, Object> schedule = found(db.one("SELECT * FROM hos_schedule WHERE id=?", id), "排班不存在");
            if (num(schedule, "closed") == 1) {
                return Map.of("id", id);
            }
            db.run("UPDATE hos_schedule SET closed=1 WHERE id=?", id);
            audit("运营管理窗口", "关闭新增挂号", str(schedule, "doctor"));
            return Map.of("id", id);
        });
    }

    public List<Map<String, Object>> auditRecords() {
        return db.all("SELECT * FROM hos_audit ORDER BY id DESC LIMIT 100");
    }

    public Map<String, Object> summary() {
        Map<String, Object> day = db.one("SELECT COUNT(*) AS total, COALESCE(SUM(e.status='active'),0) AS active, "
            + "COALESCE(SUM(e.status='waiting'),0) AS waiting FROM hos_encounter e "
            + "JOIN hos_schedule s ON s.id=e.schedule_id WHERE s.day=? AND e.status<>'cancelled'", today());
        long pickup = db.count("SELECT COUNT(*) FROM hos_prescription WHERE status='paid'");
        long low = drugs().stream().filter(drug -> num(drug, "stock") <= num(drug, "threshold")).count();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("day", today());
        Map<String, Object> visits = new LinkedHashMap<>();
        visits.put("total", num(day, "total"));
        visits.put("active", num(day, "active"));
        visits.put("waiting", num(day, "waiting"));
        out.put("visits", visits);
        out.put("pickup", pickup);
        out.put("low", low);
        return out;
    }
}
