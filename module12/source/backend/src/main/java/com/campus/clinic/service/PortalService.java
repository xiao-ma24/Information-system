package com.campus.clinic.service;

import com.campus.clinic.common.ApiException;
import com.campus.clinic.db.Db;
import com.campus.clinic.security.Passwords;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class PortalService {

    public static final List<String> DEPARTMENTS = List.of("全科门诊", "内科", "外科", "五官科", "口腔科", "眼科",
        "皮肤科", "妇科", "儿科", "中医康复", "体检中心", "检验科", "放射科", "药房", "挂号收费室");
    private static final List<String> METHODS = List.of("校园卡", "微信", "支付宝");
    private static final List<String> PROFILE_FIELDS = List.of("gender", "age", "faculty", "blood", "allergy",
        "height", "weight", "pressure");
    private static final List<String> EXAM_FIELDS = List.of("height", "weight", "pressure", "vision", "blood_test",
        "liver", "ecg", "urine", "chest");

    private static final String BILLS_SQL = "SELECT id, patient_id, encounter_id, day, department, item, amount, status, "
        + "CASE WHEN id LIKE 'CK-%' THEN 'check' WHEN item='挂号费' THEN 'registration' ELSE 'other' END AS kind "
        + "FROM hos_portal_bill UNION ALL "
        + "SELECT r.id, e.patient_id, e.id, s.day, s.department, '处方药品', SUM(i.quantity*i.unit_price), "
        + "CASE r.status WHEN 'payment' THEN 'pending' WHEN 'refunded' THEN 'refunded' ELSE 'paid' END, 'prescription' "
        + "FROM hos_prescription r JOIN hos_prescription_item i ON i.prescription_id=r.id "
        + "JOIN hos_encounter e ON e.id=r.encounter_id JOIN hos_schedule s ON s.id=e.schedule_id "
        + "WHERE r.status IN ('payment','paid','dispensed','refunded') GROUP BY r.id";

    private final Db db;
    private final ClinicService clinic;
    private final AuthService auth;
    private final Passwords passwords;
    private final CodingService codes;
    private final ExternalIdentityService identities;
    private final ObjectMapper json;
    private final SecureRandom random = new SecureRandom();

    public PortalService(Db db, ClinicService clinic, AuthService auth, Passwords passwords, CodingService codes,
                         ObjectMapper json, ExternalIdentityService identities) {
        this.db = db;
        this.clinic = clinic;
        this.auth = auth;
        this.passwords = passwords;
        this.codes = codes;
        this.json = json;
        this.identities = identities;
    }

    private String today() {
        return clinic.today();
    }

    private String dayAt(int offset) {
        return LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(offset).toString();
    }

    private String isoNow() {
        return java.time.Instant.ofEpochMilli(clinic.now()).toString();
    }

    private Map<String, Object> jsonMap(String text) {
        if (text == null || text.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return json.readValue(text, new TypeReference<LinkedHashMap<String, Object>>() { });
        } catch (Exception error) {
            return new LinkedHashMap<>();
        }
    }

    private String jsonText(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception error) {
            return "{}";
        }
    }

    private Map<String, Object> profile(String id) {
        Map<String, Object> row = db.one("SELECT details FROM hos_portal_profile WHERE patient_id=?", id);
        return jsonMap(row == null ? null : String.valueOf(row.get("details")));
    }

    private void saveProfile(String id, Map<String, Object> fields) {
        Map<String, Object> merged = new LinkedHashMap<>(profile(id));
        merged.putAll(fields);
        db.run("INSERT INTO hos_portal_profile VALUES(?,?) ON DUPLICATE KEY UPDATE details=VALUES(details)", id,
            jsonText(merged));
    }

    private Map<String, Object> patient(String id) {
        return clinic.found(db.one("SELECT * FROM hos_patient WHERE id=?", id == null ? "" : id), "未找到患者");
    }

    private Map<String, Object> verifyVisit(String id) {
        return clinic.found(db.one("SELECT e.*, p.name, p.campus_id, s.day, s.shift, s.department, s.doctor "
            + "FROM hos_encounter e JOIN hos_patient p ON p.id=e.patient_id JOIN hos_schedule s ON s.id=e.schedule_id "
            + "WHERE e.id=?", id == null ? "" : id), "未找到就诊记录");
    }

    public List<Map<String, Object>> bills(String patientId) {
        return db.all("SELECT b.*, ri.receipt_id FROM (" + BILLS_SQL + ") b "
            + "LEFT JOIN hos_portal_receipt_item ri ON ri.bill_id=b.id WHERE b.patient_id=? ORDER BY b.day DESC, b.id",
            patientId);
    }

    public List<Map<String, Object>> billingQueue() {
        return db.all("SELECT b.patient_id, p.name, p.campus_id, COUNT(*) AS pending_count, SUM(b.amount) AS pending_amount, "
            + "MIN(b.day) AS first_day FROM (" + BILLS_SQL + ") b JOIN hos_patient p ON p.id=b.patient_id "
            + "WHERE b.status='pending' GROUP BY b.patient_id ORDER BY first_day, p.name, p.campus_id");
    }

    public List<Map<String, Object>> refundQueue() {
        return db.all("SELECT r.id, e.patient_id, p.name, p.campus_id, s.refund_requested_at "
            + "FROM hos_prescription_supply s JOIN hos_prescription r ON r.id=s.prescription_id "
            + "JOIN hos_encounter e ON e.id=r.encounter_id JOIN hos_patient p ON p.id=e.patient_id "
            + "WHERE r.status='paid' AND s.refund_requested_at IS NOT NULL ORDER BY s.refund_requested_at, r.id");
    }

    public List<Map<String, Object>> receipts(String patientId) {
        List<Map<String, Object>> list = db.all("SELECT * FROM hos_portal_receipt WHERE patient_id=? ORDER BY id DESC", patientId);
        List<Map<String, Object>> bills = bills(patientId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> receipt : list) {
            List<Map<String, Object>> items = new ArrayList<>();
            long refunded = 0;
            long insuranceRefund = 0;
            boolean insurance = ClinicService.numItem(receipt.get("insurance")) > 0;
            for (Map<String, Object> bill : bills) {
                if (Objects.equals(String.valueOf(receipt.get("id")), String.valueOf(bill.get("receipt_id")))) {
                    items.add(bill);
                    if ("refunded".equals(String.valueOf(bill.get("status")))) {
                        long amount = ClinicService.numItem(bill.get("amount"));
                        refunded += amount;
                        if (insurance) {
                            insuranceRefund += Math.round(amount * 0.7);
                        }
                    }
                }
            }
            Map<String, Object> row = new LinkedHashMap<>(receipt);
            row.put("items", items);
            row.put("refunded", refunded);
            row.put("refund_personal", refunded - insuranceRefund);
            row.put("net_personal", ClinicService.numItem(receipt.get("amount"))
                - ClinicService.numItem(receipt.get("insurance")) - refunded + insuranceRefund);
            out.add(row);
        }
        return out;
    }

    public List<Map<String, Object>> listConsults(String patientId) {
        if (patientId == null) {
            return db.all("SELECT c.*, p.name FROM hos_portal_consult c JOIN hos_patient p ON p.id=c.patient_id "
                + "ORDER BY c.day DESC, c.id DESC");
        }
        return db.all("SELECT * FROM hos_portal_consult WHERE patient_id=? ORDER BY day DESC, id DESC", patientId);
    }

    private Map<String, Object> visitRow(String id) {
        return db.one("SELECT e.*, p.name, p.campus_id, s.day, s.shift, s.department, s.doctor FROM hos_encounter e "
            + "JOIN hos_patient p ON p.id=e.patient_id JOIN hos_schedule s ON s.id=e.schedule_id WHERE e.id=?", id);
    }

    private static final List<Map<String, Object>> NOTICES = List.of(
        Map.of("id", "flu", "title", "冬季流感预防门诊安排",
            "text", "预防接种门诊已开放流感疫苗预约。接种安排可在「疫苗接种」查看。", "to", "vaccines"),
        Map.of("id", "hours", "title", "本周内科门诊新增午间出诊",
            "text", "内科门诊安排以「预约挂号」中的可预约号源为准。", "to", "booking"),
        Map.of("id", "stock", "title", "口罩与消毒液库存充足", "text", "校医院服务台可提供口罩和消毒用品。"));

    private static final List<Map<String, Object>> VACCINES = List.of(
        Map.of("id", "flu", "name", "流感疫苗", "audience", "全校学生", "offset", 10, "capacity", 40),
        Map.of("id", "covid", "name", "新冠疫苗加强针", "audience", "符合条件学生", "offset", 15, "capacity", 30),
        Map.of("id", "hbv", "name", "乙肝疫苗补种", "audience", "抗体阴性学生", "offset", 17, "capacity", 20));

    private static final List<Map<String, Object>> EXAM_ITEMS = List.of(
        Map.of("id", "general", "label", "一般检查（身高、体重、血压）"),
        Map.of("id", "vision", "label", "视力"),
        Map.of("id", "blood", "label", "血常规"),
        Map.of("id", "liver", "label", "肝功能"),
        Map.of("id", "ecg", "label", "心电图"),
        Map.of("id", "urine", "label", "尿常规"),
        Map.of("id", "chest", "label", "胸部 X 光"));

    private List<Map<String, Object>> vaccinationOptions() {
        Map<String, Object> start = db.one("SELECT day FROM hos_schedule WHERE id='portal-queue'");
        String startDay = start == null ? today() : String.valueOf(start.get("day"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> vaccine : VACCINES) {
            int offset = ((Number) vaccine.get("offset")).intValue();
            String day = LocalDate.parse(startDay).plusDays(offset).toString();
            long booked = db.count("SELECT COUNT(*) FROM hos_portal_vaccination WHERE vaccine_id=? AND day=?",
                vaccine.get("id"), day);
            long capacity = ((Number) vaccine.get("capacity")).longValue();
            Map<String, Object> row = new LinkedHashMap<>(vaccine);
            row.remove("offset");
            row.remove("capacity");
            row.put("day", day);
            row.put("capacity", capacity);
            row.put("booked", booked);
            row.put("remaining", Math.max(capacity - booked, 0));
            row.put("location", "校医院预防接种门诊");
            out.add(row);
        }
        return out;
    }

    private List<Map<String, Object>> vaccinationRecords(String patientId) {
        String sql = "SELECT v.*, p.name AS patient_name, p.campus_id, c.completed_at, c.completed_by "
            + "FROM hos_portal_vaccination v JOIN hos_patient p ON p.id=v.patient_id "
            + "LEFT JOIN hos_vaccination_completion c ON c.patient_id=v.patient_id AND c.vaccine_id=v.vaccine_id "
            + (patientId == null ? "" : "WHERE v.patient_id=? ") + "ORDER BY v.day DESC";
        List<Map<String, Object>> rows = patientId == null ? db.all(sql) : db.all(sql, patientId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String name = "";
            for (Map<String, Object> vaccine : VACCINES) {
                if (Objects.equals(vaccine.get("id"), row.get("vaccine_id"))) {
                    name = String.valueOf(vaccine.get("name"));
                }
            }
            Map<String, Object> item = new LinkedHashMap<>(row);
            item.put("name", name.isEmpty() ? String.valueOf(row.get("vaccine_id")) : name);
            item.put("location", "校医院预防接种门诊");
            item.put("completed", row.get("completed_at") != null);
            out.add(item);
        }
        return out;
    }

    private List<Map<String, Object>> quotaLogs() {
        return db.all("SELECT * FROM hos_portal_quota_log ORDER BY id DESC");
    }

    private List<Map<String, Object>> bookable(List<Map<String, Object>> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String id = String.valueOf(row.get("id"));
            if (!List.of("portal-queue", "portal-li-today", "schedule-am", "schedule-pm").contains(id)) {
                out.add(row);
            }
        }
        return out;
    }

    private List<Map<String, Object>> queue() {
        return db.all("SELECT e.*, p.name, p.campus_id, s.day, s.shift, s.department, s.doctor FROM hos_encounter e "
            + "JOIN hos_patient p ON p.id=e.patient_id JOIN hos_schedule s ON s.id=e.schedule_id "
            + "WHERE e.status<>'cancelled' ORDER BY s.day DESC, e.sequence");
    }

    private Map<String, Object> current() {
        List<Map<String, Object>> rows = db.all("SELECT e.id, e.sequence FROM hos_encounter e "
            + "JOIN hos_schedule s ON s.id=e.schedule_id WHERE s.day=? AND e.status='active' "
            + "ORDER BY e.created_at DESC, e.id DESC LIMIT 1", today());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> login(Map<String, Object> body) {
        String login = loginName(body.get("account"));
        List<Map<String, Object>> candidates = db.all("""
            SELECT a.account, a.password, IF(a.account = ?, 1, 0) AS primary_match,
                   COALESCE(s.deleted, 0) AS deleted
            FROM hos_portal_account a
            LEFT JOIN hos_account_state s ON s.account = a.account
            WHERE a.account = ? OR a.unified_login = ?
            ORDER BY primary_match DESC LIMIT 2
            """, login, login, login);
        if (candidates.isEmpty()) {
            throw new ApiException(401, "LOGIN_FAILED", "账号或密码错误");
        }
        Map<String, Object> row = candidates.get(0);
        String account = String.valueOf(row.get("account"));
        if ((candidates.size() > 1 && ClinicService.numItem(row.get("primary_match")) == 0)
            || ClinicService.numItem(row.get("deleted")) != 0
            || !passwords.matches(Objects.toString(body.get("password"), ""), String.valueOf(row.get("password")))) {
            throw new ApiException(401, "LOGIN_FAILED", "账号或密码错误");
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = java.util.HexFormat.of().formatHex(bytes);
        db.run("DELETE FROM hos_portal_session WHERE expires<=?", clinic.now());
        db.run("INSERT INTO hos_portal_session VALUES(?,?,?)", token, account, clinic.now() + ClinicService.DAY);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("token", token);
        out.put("user", auth.session(token));
        return out;
    }

    public Map<String, Object> signup(Map<String, Object> body) {
        String account = accountName(body.get("account"));
        String name = ClinicService.text(body.get("name"), "姓名", 40);
        String password = passwordValue(body.get("password"));
        return db.inTx(() -> {
            ClinicService.conflict(db.one("SELECT account FROM hos_portal_account WHERE account=?", account) == null, "此账号已注册");
            Map<String, Object> existing = db.one("SELECT p.* FROM hos_patient p "
                + "JOIN hos_business_code c ON c.entity='patient' AND c.object_key=p.id WHERE c.legacy=?", account);
            if (existing != null) {
                ClinicService.conflict(name.equals(String.valueOf(existing.get("name"))), "姓名与已有患者档案不一致");
            }
            String id = existing == null ? UUID.randomUUID().toString() : String.valueOf(existing.get("id"));
            if (existing == null) {
                db.run("INSERT INTO hos_patient (id,campus_id,name) VALUES(?,?,?)", id, account, name);
                identities.linkPatient(id, account);
                String code = codes.patient(id, "3", account);
                db.run("UPDATE hos_patient SET campus_id=? WHERE id=?", code, id);
            }
            db.run("INSERT INTO hos_portal_account (account,password,role,patient_id,name) VALUES(?,?,?,?,?)",
                account, passwords.hash(password), "student", id, name);
            return login(Map.of("account", account, "password", password));
        });
    }

    public Map<String, Object> recovery(Map<String, Object> body) {
        String account = accountName(body.get("account"));
        clinic.found(db.one("SELECT * FROM hos_portal_account WHERE account=? AND NOT EXISTS "
            + "(SELECT 1 FROM hos_account_state WHERE account=? AND deleted=1)", account, account), "未找到该账号");
        String code = String.valueOf(100000 + random.nextInt(900000));
        db.run("INSERT INTO hos_portal_recovery VALUES(?,?,?) ON DUPLICATE KEY UPDATE code=VALUES(code), expires=VALUES(expires)",
            account, code, clinic.now() + 5 * 60_000L);
        return Map.of("code", code);
    }

    public Map<String, Object> reset(Map<String, Object> body) {
        return db.inTx(() -> {
            String account = accountName(body.get("account"));
            Map<String, Object> row = db.one("SELECT * FROM hos_portal_recovery WHERE account=?", account);
            if (row == null || ClinicService.numItem(row.get("expires")) <= clinic.now()
                || !Objects.equals(row.get("code"), Objects.toString(body.get("code"), ""))) {
                throw ApiException.badRequest("验证码错误或已过期");
            }
            db.run("UPDATE hos_portal_account SET password=? WHERE account=?", passwords.hash(passwordValue(body.get("password"))), account);
            db.run("DELETE FROM hos_portal_recovery WHERE account=?", account);
            db.run("DELETE FROM hos_portal_session WHERE account=?", account);
            return Map.of();
        });
    }

    public Map<String, Object> snapshot(Map<String, Object> user) {
        List<String> seen = new ArrayList<>();
        Map<String, Object> notification = db.one("SELECT seen FROM hos_portal_notification WHERE account=?", user.get("account"));
        if (notification != null && notification.get("seen") != null) {
            List<?> list = jsonMapArray(String.valueOf(notification.get("seen")));
            for (Object item : list) {
                seen.add(String.valueOf(item));
            }
        }
        List<Map<String, Object>> schedule = clinic.schedules();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", user);
        out.put("day", today());
        if ("student".equals(String.valueOf(user.get("role")))) {
            String id = String.valueOf(user.get("patient_id"));
            List<Map<String, Object>> visits = db.all("SELECT e.*, p.name, p.campus_id, s.day, s.shift, s.department, s.doctor "
                + "FROM hos_encounter e JOIN hos_patient p ON p.id=e.patient_id JOIN hos_schedule s ON s.id=e.schedule_id "
                + "WHERE e.patient_id=? ORDER BY s.day DESC, e.sequence DESC", id);
            List<Map<String, Object>> reports = db.all("SELECT * FROM hos_portal_report WHERE patient_id=? "
                + "ORDER BY day DESC, id DESC", id);
            Map<String, Long> stock = new HashMap<>();
            for (Map<String, Object> drug : clinic.drugs()) {
                stock.put(String.valueOf(drug.get("id")), ClinicService.numItem(drug.get("stock")));
            }
            List<Map<String, Object>> prescriptions = new ArrayList<>();
            for (Map<String, Object> row : clinic.prescriptions()) {
                if (!Objects.equals(String.valueOf(row.get("patient_id")), id)) {
                    continue;
                }
                boolean awaiting = false;
                if ("paid".equals(String.valueOf(row.get("status")))) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> items = (List<Map<String, Object>>) row.get("items");
                    for (Map<String, Object> item : items) {
                        if (ClinicService.numItem(item.get("quantity")) > stock.getOrDefault(String.valueOf(item.get("drug_id")), 0L)) {
                            awaiting = true;
                            break;
                        }
                    }
                }
                Map<String, Object> copy = new LinkedHashMap<>(row);
                copy.put("awaiting_stock", awaiting);
                prescriptions.add(copy);
            }
            out.put("schedule", bookable(schedule));
            out.put("visits", visits);
            out.put("reports", reports);
            out.put("consults", listConsults(id));
            out.put("notices", NOTICES);
            out.put("seen", seen);
            out.put("departments", DEPARTMENTS);
            out.put("patient", patient(id));
            out.put("profile", profile(id));
            out.put("bills", bills(id));
            out.put("receipts", receipts(id));
            out.put("records", db.all("SELECT r.* FROM hos_portal_record r JOIN hos_encounter e ON e.id=r.encounter_id "
                + "WHERE e.patient_id=?", id));
            out.put("prescriptions", prescriptions);
            out.put("vaccines", vaccinationOptions());
            out.put("vaccinations", vaccinationRecords(id));
            List<Map<String, Object>> exams = db.all("SELECT * FROM hos_portal_exam WHERE patient_id=? ORDER BY day DESC", id);
            out.put("exams", exams.stream().map(exam -> {
                Map<String, Object> copy = new LinkedHashMap<>(exam);
                copy.put("details", jsonMap(String.valueOf(exam.get("details"))));
                return copy;
            }).toList());
            out.put("examItems", EXAM_ITEMS);
            return out;
        }
        List<String> permissions = auth.permissions(user);
        boolean clinical = permissions.contains("clinical");
        boolean billing = permissions.contains("billing");
        boolean dispensing = permissions.contains("dispense");
        List<Map<String, Object>> patients = new ArrayList<>();
        if (clinical || billing) {
            for (Map<String, Object> row : clinic.patients()) {
                Map<String, Object> copy = new LinkedHashMap<>(row);
                if (clinical) {
                    copy.put("profile", profile(String.valueOf(row.get("id"))));
                }
                patients.add(copy);
            }
        }
        List<Map<String, Object>> prescriptions = new ArrayList<>();
        if (clinical || billing || dispensing) {
            for (Map<String, Object> row : clinic.prescriptions()) {
                if (clinical) {
                    prescriptions.add(row);
                } else if (dispensing) {
                    if (List.of("paid", "dispensed").contains(String.valueOf(row.get("status")))) {
                        prescriptions.add(row);
                    }
                } else {
                    Map<String, Object> copy = new LinkedHashMap<>();
                    copy.put("id", row.get("id"));
                    copy.put("status", row.get("status"));
                    prescriptions.add(copy);
                }
            }
        }
        out.put("schedule", clinical || permissions.contains("operations") ? schedule : List.of());
        out.put("patients", patients);
        out.put("departments", DEPARTMENTS);
        out.put("visits", clinical ? queue() : billing ? queue().stream().map(row -> {
            Map<String, Object> copy = new LinkedHashMap<>();
            copy.put("id", row.get("id"));
            copy.put("status", row.get("status"));
            return copy;
        }).toList() : List.of());
        out.put("current", clinical ? current() : null);
        out.put("drugs", clinical || dispensing || permissions.contains("pharmacy_view") ? clinic.drugs() : List.of());
        out.put("prescriptions", prescriptions);
        out.put("consults", clinical ? listConsults(null) : List.of());
        out.put("seen", seen);
        out.put("vaccinations", clinical ? vaccinationRecords(null) : List.of());
        out.put("vaccines", clinical ? vaccinationOptions() : List.of());
        out.put("exams", clinical ? db.all("SELECT e.*, p.name FROM hos_portal_exam e JOIN hos_patient p ON p.id=e.patient_id "
            + "ORDER BY e.day DESC, e.patient_id DESC").stream().map(exam -> {
                Map<String, Object> copy = new LinkedHashMap<>(exam);
                copy.put("details", jsonMap(String.valueOf(exam.get("details"))));
                return copy;
            }).toList() : List.of());
        if (clinical) {
            List<Map<String, Object>> reports = db.all("SELECT r.*, p.name AS patient_name, b.status AS billing_status "
                + "FROM hos_portal_report r JOIN hos_patient p ON p.id=r.patient_id "
                + "LEFT JOIN hos_portal_bill b ON b.id=CONCAT('CK-',r.id) ORDER BY r.day DESC, r.id DESC");
            out.put("reports", reports);
            out.put("records", db.all("SELECT * FROM hos_portal_record"));
        } else if (billing) {
            out.put("reports", db.all("SELECT id, result IS NOT NULL AS result FROM hos_portal_report"));
            out.put("records", List.of());
        } else {
            out.put("reports", List.of());
            out.put("records", List.of());
        }
        out.put("quotaLog", permissions.contains("operations") ? quotaLogs() : List.of());
        out.put("audit", permissions.contains("audit") ? clinic.auditRecords() : List.of());
        if (billing) {
            List<Map<String, Object>> todayReceipts = new ArrayList<>();
            for (Map<String, Object> row : db.all("SELECT DISTINCT patient_id FROM hos_portal_receipt "
                + "WHERE channel='窗口收费' AND day=?", today())) {
                for (Map<String, Object> receipt : receipts(String.valueOf(row.get("patient_id")))) {
                    if ("窗口收费".equals(String.valueOf(receipt.get("channel")))
                        && today().equals(String.valueOf(receipt.get("day")))) {
                        todayReceipts.add(receipt);
                    }
                }
            }
            out.put("todayReceipts", todayReceipts);
            long start = LocalDate.parse(today()).atStartOfDay(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli();
            out.put("todayRefunds", db.count("SELECT COUNT(*) FROM hos_audit WHERE action IN "
                + "('未取药模拟退费','预约挂号费退费','检查费退费') AND created_at>=? AND created_at<?",
                start, start + ClinicService.DAY));
        } else {
            out.put("todayReceipts", List.of());
            out.put("todayRefunds", 0);
        }
        return out;
    }

    private List<?> jsonMapArray(String text) {
        try {
            return json.readValue(text, List.class);
        } catch (Exception error) {
            return List.of();
        }
    }

    private String loginName(Object value) {
        String text = value == null ? "" : String.valueOf(value).trim();
        if (!text.matches("(?i)^[0-9A-Z]{4,64}$")) {
            throw ApiException.badRequest("请输入正确的账号");
        }
        return text.toUpperCase(java.util.Locale.ROOT);
    }

    private String accountName(Object value) {
        String text = value == null ? "" : String.valueOf(value).trim();
        if (!text.matches("(?i)^\\d{17}[\\dX]$")) {
            throw ApiException.badRequest("请输入 18 位身份证号码");
        }
        return text.toUpperCase();
    }

    private String passwordValue(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (text.length() < 6 || text.length() > 72) {
            throw ApiException.badRequest("密码须为 6 至 72 个字符");
        }
        return text;
    }

    public Map<String, Object> logout(String token) {
        db.run("DELETE FROM hos_portal_session WHERE token=?", token);
        return Map.of();
    }

    public Map<String, Object> billing(String patientId) {
        patient(patientId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bills", bills(patientId));
        out.put("receipts", receipts(patientId));
        return out;
    }

    public List<Map<String, Object>> actionQueue() {
        return billingQueue();
    }

    public Map<String, Object> action(Map<String, Object> user, String action, Map<String, Object> body) {
        if ("staff".equals(String.valueOf(user.get("role"))) && !"seen".equals(action)) {
            String permission = List.of("pay", "refund").contains(action) ? "billing"
                : List.of("quota", "schedule").contains(action) ? "operations"
                : "prescription-action".equals(action) ? StaffRules.prescriptionPermission(Objects.toString(body.get("action"), ""))
                : "clinical";
            auth.requirePermission(user, permission);
        }
        if ("pay".equals(action)) {
            return pay(user, body);
        }
        if ("seen".equals(action)) {
            return seen(user, body);
        }
        if ("student".equals(String.valueOf(user.get("role")))) {
            return switch (action) {
                case "book" -> book(user, body);
                case "cancel" -> cancel(user, body);
                case "vaccination" -> vaccination(user, body);
                case "exam-book" -> bookExam(user, body);
                case "profile" -> profileAction(user, body);
                case "view" -> viewReport(user, body);
                case "consult" -> consult(user, body);
                default -> throw ApiException.forbidden("当前账号无权执行此操作");
            };
        }
        return switch (action) {
            case "quota" -> appointmentQuota(user, body);
            case "record" -> saveRecord(user, body);
            case "exam" -> saveExam(user, body);
            case "vaccination-complete" -> vaccinationComplete(user, body);
            case "refund" -> refund(user, body);
            case "schedule" -> scheduleAction(body);
            case "visit" -> visitAction(user, body);
            case "prescription" -> clinic.prescriptionCreate(body);
            case "prescription-action" -> clinic.prescriptionAction(Objects.toString(body.get("id"), ""), body);
            case "check" -> check(user, body);
            case "publish" -> publish(user, body);
            case "reply" -> reply(user, body);
            default -> throw ApiException.forbidden("当前账号无权执行此操作");
        };
    }

    private Map<String, Object> seen(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            List<String> seen = new ArrayList<>();
            Map<String, Object> row = db.one("SELECT seen FROM hos_portal_notification WHERE account=?", user.get("account"));
            if (row != null && row.get("seen") != null) {
                for (Object item : jsonMapArray(String.valueOf(row.get("seen")))) {
                    seen.add(String.valueOf(item));
                }
            }
            Object ids = body.get("ids");
            if (!(ids instanceof List<?> list) || list.size() > 300) {
                throw ApiException.badRequest("消息编号无效");
            }
            for (Object item : list) {
                if (!(item instanceof String text) || text.length() >= 100) {
                    throw ApiException.badRequest("消息编号无效");
                }
                if (!seen.contains(text)) {
                    seen.add(text);
                }
            }
            List<String> limited = seen.subList(Math.max(0, seen.size() - 1000), seen.size());
            db.run("INSERT INTO hos_portal_notification VALUES(?,?) ON DUPLICATE KEY UPDATE seen=VALUES(seen)",
                user.get("account"), jsonText(limited));
            return Map.of();
        });
    }

    private Map<String, Object> book(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> row = patient(String.valueOf(user.get("patient_id")));
            String id = Objects.toString(body.get("id"), "");
            boolean bookableItem = bookable(clinic.schedules()).stream()
                .anyMatch(item -> id.equals(String.valueOf(item.get("id"))));
            clinic.found(bookableItem ? Map.of("ok", 1) : null, "该排班未开放学生预约");
            Map<String, Object> visit = clinic.visitCreate(Map.of("schedule_id", id, "campus_id", row.get("campus_id"),
                "name", row.get("name"), "complaint", Objects.toString(body.get("complaint"), "")));
            String visitId = String.valueOf(visit.get("id"));
            Map<String, Object> schedule = verifyVisit(visitId);
            db.run("INSERT IGNORE INTO hos_portal_bill VALUES(?,?,?,?,?,?,?,?)", "BL-" + visitId.substring(0, 8),
                row.get("id"), visitId, today(), schedule.get("department"), "挂号费", 1000, "pending");
            return Map.of("id", visitId);
        });
    }

    private Map<String, Object> cancel(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> visit = verifyVisit(Objects.toString(body.get("id"), ""));
            if (!Objects.equals(String.valueOf(visit.get("patient_id")), String.valueOf(user.get("patient_id")))) {
                throw ApiException.badRequest("此预约不属于当前账号");
            }
            clinic.visitAction(String.valueOf(visit.get("id")), Map.of("action", "cancel"));
            int refund = db.run("UPDATE hos_portal_bill SET status='refunded' WHERE encounter_id=? "
                + "AND item='挂号费' AND status='paid'", visit.get("id"));
            if (refund > 0) {
                clinic.audit(String.valueOf(user.get("name")), "预约挂号费退费", String.valueOf(visit.get("id")));
            }
            db.run("DELETE FROM hos_portal_bill WHERE encounter_id=? AND item='挂号费' AND status='pending'", visit.get("id"));
            return Map.of("id", visit.get("id"));
        });
    }

    private Map<String, Object> pay(Map<String, Object> user, Map<String, Object> body) {
        boolean staff = "staff".equals(String.valueOf(user.get("role")));
        String id = staff ? String.valueOf(patient(Objects.toString(body.get("patient_id"), "")).get("id"))
            : String.valueOf(user.get("patient_id"));
        String requestId = ClinicService.text(body.get("request_id"), "支付请求编号", 50);
        if (!METHODS.contains(Objects.toString(body.get("method"), ""))) {
            throw ApiException.badRequest("请选择支付方式");
        }
        Object ids = body.get("ids");
        if (!(ids instanceof List<?> list) || list.isEmpty() || list.size() > 100) {
            throw ApiException.badRequest("请选择待支付账单");
        }
        return db.inTx(() -> {
            Map<String, Object> existing = db.one("SELECT id FROM hos_portal_receipt WHERE id=? AND patient_id=?", requestId, id);
            if (existing != null) {
                return Map.of("id", requestId);
            }
            Map<String, Map<String, Object>> allBills = new HashMap<>();
            for (Map<String, Object> bill : bills(id)) {
                allBills.put(String.valueOf(bill.get("id")), bill);
            }
            List<Map<String, Object>> selected = new ArrayList<>();
            for (Object raw : new java.util.LinkedHashSet<>(list)) {
                Map<String, Object> bill = allBills.get(String.valueOf(raw));
                ClinicService.conflict(bill != null && "pending".equals(String.valueOf(bill.get("status"))),
                    "账单状态已变化，请刷新后重试");
                selected.add(bill);
            }
            long amount = 0;
            long insurance = 0;
            for (Map<String, Object> bill : selected) {
                long value = ClinicService.numItem(bill.get("amount"));
                amount += value;
                if (staff) {
                    insurance += Math.round(value * 0.7);
                }
            }
            db.run("INSERT INTO hos_portal_receipt VALUES(?,?,?,?,?,?,?)", requestId, id, today(),
                Objects.toString(body.get("method")), staff ? "窗口收费" : "学生缴费", amount, insurance);
            for (Map<String, Object> bill : selected) {
                if ("prescription".equals(String.valueOf(bill.get("kind")))) {
                    clinic.prescriptionAction(String.valueOf(bill.get("id")), Map.of("action", "pay"));
                } else {
                    db.run("UPDATE hos_portal_bill SET status='paid' WHERE id=?", bill.get("id"));
                }
                db.run("INSERT INTO hos_portal_receipt_item VALUES(?,?)", bill.get("id"), requestId);
            }
            clinic.audit(staff ? "收费窗口" : String.valueOf(user.get("name")), "模拟缴费", requestId);
            return Map.of("id", requestId);
        });
    }

    private Map<String, Object> appointmentQuota(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            String requestId = ClinicService.text(body.get("request_id"), "号源调整编号", 50);
            Map<String, Object> handled = db.one("SELECT schedule_id FROM hos_portal_quota_request WHERE id=?", requestId);
            if (handled != null) {
                ClinicService.conflict(Objects.equals(String.valueOf(handled.get("schedule_id")), Objects.toString(body.get("id"), "")),
                    "该号源调整编号已使用");
                return Map.of("id", handled.get("schedule_id"));
            }
            String id = Objects.toString(body.get("id"), "");
            Map<String, Object> schedule = null;
            for (Map<String, Object> row : clinic.schedules()) {
                if (id.equals(String.valueOf(row.get("id")))) {
                    schedule = row;
                }
            }
            clinic.found(schedule, "未找到可调整的排班");
            String action = Objects.toString(body.get("action"), "");
            if (!List.of("freeze", "release").contains(action)) {
                throw ApiException.badRequest("请选择号源操作");
            }
            ClinicService.conflict(ClinicService.numItem(schedule.get("closed")) == 0, "该排班已关闭");
            long quantity = ClinicService.integer(body.get("quantity"), "调整数量", 300);
            long frozen = ClinicService.numItem(schedule.get("frozen"));
            long capacity = ClinicService.numItem(schedule.get("capacity"));
            if ("freeze".equals(action)) {
                ClinicService.conflict(quantity <= capacity - ClinicService.numItem(schedule.get("booked")) - frozen,
                    "可冻结的号源数量不足");
                frozen += quantity;
            } else {
                capacity += Math.max(quantity - frozen, 0);
                frozen = Math.max(frozen - quantity, 0);
                ClinicService.conflict(capacity <= 300, "单个时段最多 300 个号源");
            }
            db.run("UPDATE hos_schedule SET capacity=? WHERE id=?", capacity, schedule.get("id"));
            db.run("INSERT INTO hos_portal_quota VALUES(?,?,0) ON DUPLICATE KEY UPDATE frozen=VALUES(frozen)",
                schedule.get("id"), frozen);
            db.run("INSERT INTO hos_portal_quota_log(schedule_id,day,action,quantity) VALUES(?,?,?,?)",
                schedule.get("id"), today(), "freeze".equals(action) ? "冻结号源" : "释放号源", quantity);
            db.run("INSERT INTO hos_portal_quota_request VALUES(?,?)", requestId, schedule.get("id"));
            clinic.audit(String.valueOf(user.get("name")), "freeze".equals(action) ? "冻结号源" : "释放号源",
                String.valueOf(schedule.get("doctor")));
            return Map.of("id", schedule.get("id"));
        });
    }

    private Map<String, Object> vaccination(Map<String, Object> user, Map<String, Object> body) {
        String id = Objects.toString(body.get("id"), "");
        Map<String, Object> option = vaccinationOptions().stream()
            .filter(row -> id.equals(String.valueOf(row.get("id")))).findFirst().orElse(null);
        if (option == null) {
            throw ApiException.notFound("未找到疫苗预约");
        }
        if (Boolean.TRUE.equals(body.get("cancel"))) {
            Map<String, Object> booking = clinic.found(db.one("SELECT * FROM hos_portal_vaccination "
                + "WHERE patient_id=? AND vaccine_id=?", user.get("patient_id"), option.get("id")), "未找到接种预约");
            ClinicService.conflict(db.one("SELECT patient_id FROM hos_vaccination_completion WHERE patient_id=? "
                + "AND vaccine_id=?", user.get("patient_id"), option.get("id")) == null, "已经接种，不能取消");
            db.run("DELETE FROM hos_portal_vaccination WHERE patient_id=? AND vaccine_id=?", user.get("patient_id"), option.get("id"));
        } else {
            ClinicService.conflict(String.valueOf(option.get("day")).compareTo(today()) >= 0, "预约日期已过");
            Map<String, Object> current = db.one("SELECT vaccine_id FROM hos_portal_vaccination WHERE patient_id=? "
                + "AND vaccine_id=?", user.get("patient_id"), option.get("id"));
            ClinicService.conflict(current != null || ClinicService.numItem(option.get("remaining")) > 0, "该疫苗预约已满");
            db.run("INSERT IGNORE INTO hos_portal_vaccination VALUES(?,?,?)", user.get("patient_id"), option.get("id"),
                option.get("day"));
        }
        return Map.of("id", option.get("id"));
    }

    private Map<String, Object> saveRecord(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> visit = verifyVisit(Objects.toString(body.get("id"), ""));
            ClinicService.conflict(List.of("active", "completed").contains(String.valueOf(visit.get("status"))), "请先开始接诊");
            String diagnosis = ClinicService.text(body.get("diagnosis"), "诊断", 300);
            String history = ClinicService.text(body.get("history"), "病史", 1500);
            String plan = ClinicService.text(body.get("plan"), "处理意见", 1500);
            db.run("INSERT INTO hos_portal_record VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE history=VALUES(history), "
                + "diagnosis=VALUES(diagnosis), plan=VALUES(plan)", visit.get("id"), history, diagnosis, plan);
            db.run("UPDATE hos_encounter SET diagnosis=? WHERE id=?", diagnosis, visit.get("id"));
            clinic.audit(String.valueOf(user.get("name")), "保存病历", String.valueOf(visit.get("name")));
            return Map.of("id", visit.get("id"));
        });
    }

    private Map<String, Object> saveExam(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> record = patient(Objects.toString(body.get("patient_id"), ""));
            String day = ClinicService.dayValue(body.get("day"));
            Map<String, Object> previous = db.one("SELECT * FROM hos_portal_exam WHERE patient_id=? AND day=?",
                record.get("id"), day);
            Map<String, Object> details = jsonMap(previous == null ? null : String.valueOf(previous.get("details")));
            Object items = details.get("items");
            List<String> requested = new ArrayList<>();
            if (items instanceof List<?> list) {
                for (Object item : list) {
                    String key = String.valueOf(item);
                    if ("general".equals(key)) {
                        requested.addAll(List.of("height", "weight", "pressure"));
                    } else if ("blood".equals(key)) {
                        requested.add("blood_test");
                    } else {
                        requested.add(key);
                    }
                }
            } else {
                requested.addAll(EXAM_FIELDS.subList(0, 5));
            }
            Object field = body.get("field");
            List<String> fields = field != null ? List.of(String.valueOf(field)) : requested;
            for (String key : fields) {
                if (!EXAM_FIELDS.contains(key)) {
                    throw ApiException.badRequest("体检项目无效");
                }
            }
            Object rawDetails = body.get("details");
            @SuppressWarnings("unchecked")
            Map<String, Object> input = rawDetails instanceof Map ? (Map<String, Object>) rawDetails : Map.of();
            for (String key : fields) {
                details.put(key, ClinicService.text(input.get(key), "检查结果", 100));
            }
            long completed = field != null ? ClinicService.numItem(previous == null ? 0 : previous.get("completed"))
                : 1;
            String conclusion = field != null ? (previous == null ? "" : String.valueOf(previous.get("conclusion")))
                : ClinicService.text(body.get("conclusion"), "总体结论", 300);
            String advice = field != null ? (previous == null ? "" : String.valueOf(previous.get("advice")))
                : ClinicService.text(body.get("advice"), "建议", 300);
            db.run("INSERT INTO hos_portal_exam (patient_id, day, details, conclusion, advice, completed) "
                + "VALUES(?,?,?,?,?,?) ON DUPLICATE KEY UPDATE details=VALUES(details), conclusion=VALUES(conclusion), "
                + "advice=VALUES(advice), completed=VALUES(completed)", record.get("id"), day, jsonText(details),
                conclusion, advice, completed);
            fillExamMeta(String.valueOf(record.get("id")), day, jsonText(details));
            if (completed == 1) {
                Map<String, Object> measurements = new LinkedHashMap<>();
                for (String key : List.of("height", "weight", "pressure")) {
                    if (details.get(key) != null) {
                        measurements.put(key, details.get(key));
                    }
                }
                if (!measurements.isEmpty()) {
                    saveProfile(String.valueOf(record.get("id")), measurements);
                }
            }
            clinic.audit(String.valueOf(user.get("name")), "保存体检", String.valueOf(record.get("name")));
            return Map.of("id", record.get("id"));
        });
    }

    private String examPackageName(String details) {
        return jsonMap(details).get("package") == null ? "常规体检" : String.valueOf(jsonMap(details).get("package"));
    }

    private String nextExamNo(String day) {
        String prefix = "TJ" + day.replace("-", "");
        long used = db.count("SELECT COUNT(*) FROM hos_portal_exam WHERE day=? AND exam_no LIKE ?", day, prefix + "%");
        Map<String, Object> row = db.one("SELECT seq FROM hos_portal_exam_seq WHERE day=?", day);
        long current = row == null ? 0 : ClinicService.numItem(row.get("seq"));
        long seq = Math.max(current, used) + 1;
        db.run("INSERT INTO hos_portal_exam_seq(day,seq) VALUES(?,?) ON DUPLICATE KEY UPDATE seq=VALUES(seq)", day, seq);
        return prefix + String.format("%04d", seq);
    }

    private void fillExamMeta(String patientId, String day, String details) {
        db.run("UPDATE hos_portal_exam SET `package`=CASE WHEN `package`='' THEN ? ELSE `package` END "
            + "WHERE patient_id=? AND day=?", examPackageName(details), patientId, day);
        Map<String, Object> row = db.one("SELECT exam_no, created_at, updated_at FROM hos_portal_exam "
            + "WHERE patient_id=? AND day=?", patientId, day);
        if (row == null) {
            return;
        }
        if (row.get("exam_no") == null || String.valueOf(row.get("exam_no")).isEmpty()) {
            db.run("UPDATE hos_portal_exam SET exam_no=? WHERE patient_id=? AND day=?", nextExamNo(day), patientId, day);
        }
        if (row.get("created_at") == null || String.valueOf(row.get("created_at")).isEmpty()) {
            db.run("UPDATE hos_portal_exam SET created_at=? WHERE patient_id=? AND day=?",
                day + "T00:00:00+08:00", patientId, day);
        }
        if (row.get("updated_at") == null || String.valueOf(row.get("updated_at")).isEmpty()) {
            db.run("UPDATE hos_portal_exam SET updated_at=? WHERE patient_id=? AND day=?", isoNow(), patientId, day);
        }
    }

    private Map<String, Object> bookExam(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            String day = ClinicService.dayValue(body.get("day"));
            ClinicService.conflict(day.compareTo(today()) >= 0, "体检预约日期不能早于今天");
            ClinicService.conflict(day.compareTo(dayAt(60)) <= 0, "体检预约最多提前 60 天");
            String packageName = ClinicService.text(body.get("package"), "体检类型", 40);
            String note = Objects.toString(body.get("note"), "").trim();
            if (note.length() > 200) {
                note = note.substring(0, 200);
            }
            List<String> selected = new ArrayList<>();
            if (body.get("items") instanceof List<?> list) {
                for (Object item : list) {
                    if (!selected.contains(String.valueOf(item))) {
                        selected.add(String.valueOf(item));
                    }
                }
            } else {
                selected.add("general");
            }
            boolean valid = !selected.isEmpty();
            for (String item : selected) {
                valid &= EXAM_ITEMS.stream().anyMatch(option -> item.equals(option.get("id")));
            }
            if (!valid) {
                throw ApiException.badRequest("请选择有效的体检项目");
            }
            ClinicService.conflict(db.one("SELECT day FROM hos_portal_exam WHERE patient_id=? AND day=?",
                user.get("patient_id"), day) == null, "该日期已经安排体检");
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("package", packageName);
            details.put("note", note);
            details.put("items", selected);
            db.run("INSERT INTO hos_portal_exam (patient_id, day, details, conclusion, advice, completed) "
                + "VALUES(?,?,?,?,?,0)", user.get("patient_id"), day, jsonText(details), "", "");
            fillExamMeta(String.valueOf(user.get("patient_id")), day, jsonText(details));
            clinic.audit(String.valueOf(user.get("name")), "预约体检", packageName + "·" + day);
            return Map.of("day", day);
        });
    }

    private Map<String, Object> profileAction(Map<String, Object> user, Map<String, Object> body) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (String field : PROFILE_FIELDS) {
            if (body.get(field) instanceof String text && !text.trim().isEmpty()) {
                fields.put(field, text.trim().substring(0, Math.min(80, text.trim().length())));
            }
        }
        if (fields.get("age") != null) {
            ClinicService.integer(fields.get("age"), "年龄", 150);
        }
        saveProfile(String.valueOf(user.get("patient_id")), fields);
        return Map.of();
    }

    private Map<String, Object> viewReport(Map<String, Object> user, Map<String, Object> body) {
        Map<String, Object> row = clinic.found(db.one("SELECT * FROM hos_portal_report WHERE id=? AND patient_id=?",
            Objects.toString(body.get("id"), ""), user.get("patient_id")), "未找到报告");
        ClinicService.conflict(row.get("result") != null, "报告审核完成后即可查看");
        db.run("UPDATE hos_portal_report SET viewed=1 WHERE id=?", row.get("id"));
        return Map.of("id", row.get("id"));
    }

    private Map<String, Object> consult(Map<String, Object> user, Map<String, Object> body) {
        if (!DEPARTMENTS.contains(Objects.toString(body.get("department"), ""))) {
            throw ApiException.badRequest("请选择科室");
        }
        String id = UUID.randomUUID().toString();
        db.run("INSERT INTO hos_portal_consult VALUES(?,?,?,?,?,?)", id, user.get("patient_id"), today(),
            Objects.toString(body.get("department")), ClinicService.text(body.get("question"), "问题", 1000), "");
        return Map.of("id", id);
    }

    private Map<String, Object> vaccinationComplete(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> row = clinic.found(db.one("SELECT * FROM hos_portal_vaccination WHERE patient_id=? "
                + "AND vaccine_id=?", Objects.toString(body.get("patient_id"), ""),
                Objects.toString(body.get("vaccine_id"), "")), "接种预约不存在");
            ClinicService.conflict(Objects.equals(String.valueOf(row.get("day")), today()), "请在预约当日核对并登记接种");
            db.run("INSERT IGNORE INTO hos_vaccination_completion VALUES(?,?,?,?,?)", row.get("patient_id"),
                row.get("vaccine_id"), row.get("day"), clinic.now(), user.get("name"));
            clinic.audit(String.valueOf(user.get("name")), "登记疫苗接种",
                String.valueOf(patient(String.valueOf(row.get("patient_id"))).get("name")));
            return Map.of("id", row.get("vaccine_id"));
        });
    }

    private Map<String, Object> refund(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            String id = Objects.toString(body.get("id"), "");
            List<Map<String, Object>> rows = db.all("SELECT * FROM (" + BILLS_SQL + ") x WHERE id=?", id);
            Map<String, Object> bill = clinic.found(rows.isEmpty() ? null : rows.get(0), "账单不存在");
            if ("refunded".equals(String.valueOf(bill.get("status")))) {
                return Map.of("id", bill.get("id"));
            }
            ClinicService.conflict("paid".equals(String.valueOf(bill.get("status"))), "只能退还已支付且未使用的费用");
            if ("prescription".equals(String.valueOf(bill.get("kind")))) {
                clinic.prescriptionAction(String.valueOf(bill.get("id")), Map.of("action", "refund"));
            } else if ("registration".equals(String.valueOf(bill.get("kind")))) {
                Map<String, Object> visit = verifyVisit(String.valueOf(bill.get("encounter_id")));
                ClinicService.conflict("waiting".equals(String.valueOf(visit.get("status"))), "已经接诊的挂号费不能退费");
                Map<String, Object> asUser = new LinkedHashMap<>(user);
                asUser.put("patient_id", bill.get("patient_id"));
                cancel(asUser, Map.of("id", visit.get("id")));
            } else {
                String reportId = String.valueOf(bill.get("id")).replaceFirst("^CK-", "");
                Map<String, Object> report = db.one("SELECT result FROM hos_portal_report WHERE id=?", reportId);
                ClinicService.conflict(report == null || report.get("result") == null, "检查已完成，不能退费");
                db.run("UPDATE hos_portal_bill SET status='refunded' WHERE id=?", bill.get("id"));
                if (report != null) {
                    db.run("DELETE FROM hos_portal_report WHERE id=?", reportId);
                }
                clinic.audit(String.valueOf(user.get("name")), "检查费退费", String.valueOf(bill.get("id")));
            }
            clinic.audit(String.valueOf(user.get("name")), "账单退费", String.valueOf(bill.get("id")));
            return Map.of("id", bill.get("id"));
        });
    }

    private Map<String, Object> scheduleAction(Map<String, Object> body) {
        Map<String, Object> created = clinic.scheduleCreate(body);
        db.run("INSERT INTO hos_portal_quota_log(schedule_id,day,action,quantity) VALUES(?,?,?,?)",
            created.get("id"), today(), "新增号源", body.get("capacity"));
        return created;
    }

    private Map<String, Object> visitAction(Map<String, Object> user, Map<String, Object> body) {
        Map<String, Object> visit = verifyVisit(Objects.toString(body.get("id"), ""));
        if ("start".equals(Objects.toString(body.get("action"), ""))) {
            ClinicService.conflict(Objects.equals(String.valueOf(visit.get("day")), today()), "请在预约当日开始接诊");
        }
        return clinic.visitAction(String.valueOf(visit.get("id")), body);
    }

    private Map<String, Object> check(Map<String, Object> user, Map<String, Object> body) {
        return db.inTx(() -> {
            Map<String, Object> visit = verifyVisit(Objects.toString(body.get("id"), ""));
            ClinicService.conflict(List.of("active", "completed").contains(String.valueOf(visit.get("status"))), "请先开始接诊");
            String department = Objects.toString(body.get("department"), "");
            if (!DEPARTMENTS.contains(department)) {
                throw ApiException.badRequest("请选择检查科室");
            }
            Object amountRaw = body.get("amount");
            long amount = amountRaw == null ? 1800 : ClinicService.integer(amountRaw, "检查费用（分）", 1000000);
            String name = ClinicService.text(body.get("name"), "检查项目", 300);
            String id = UUID.randomUUID().toString();
            db.run("INSERT INTO hos_portal_report VALUES(?,?,?,?,?,?,NULL,?,0)", id, visit.get("patient_id"),
                visit.get("id"), today(), department, name, visit.get("complaint"));
            db.run("INSERT INTO hos_portal_bill VALUES(?,?,?,?,?,?,?,?)", "CK-" + id, visit.get("patient_id"),
                visit.get("id"), today(), department, name.trim(), amount, "pending");
            clinic.audit(String.valueOf(user.get("name")), "申请检查", String.valueOf(visit.get("name")));
            return Map.of("id", id);
        });
    }

    private Map<String, Object> publish(Map<String, Object> user, Map<String, Object> body) {
        Map<String, Object> row = clinic.found(db.one("SELECT * FROM hos_portal_report WHERE id=?",
            Objects.toString(body.get("id"), "")), "未找到报告");
        ClinicService.conflict(row.get("result") == null, "该报告已发布");
        Map<String, Object> bill = db.one("SELECT status FROM hos_portal_bill WHERE id=?", "CK-" + row.get("id"));
        ClinicService.conflict(bill == null || "paid".equals(String.valueOf(bill.get("status"))), "检查费用尚未支付，请先完成缴费");
        db.run("UPDATE hos_portal_report SET result=?, remark=? WHERE id=?",
            ClinicService.text(body.get("result"), "报告结果", 2000),
            body.get("remark") instanceof String remark ? remark.trim().substring(0, Math.min(300, remark.trim().length())) : "",
            row.get("id"));
        clinic.audit(String.valueOf(user.get("name")), "发布检查报告", String.valueOf(row.get("name")));
        return Map.of("id", row.get("id"));
    }

    private Map<String, Object> reply(Map<String, Object> user, Map<String, Object> body) {
        Map<String, Object> row = clinic.found(db.one("SELECT * FROM hos_portal_consult WHERE id=?",
            Objects.toString(body.get("id"), "")), "未找到问诊");
        ClinicService.conflict(row.get("answer") == null || String.valueOf(row.get("answer")).isEmpty(), "该问诊已回复");
        db.run("UPDATE hos_portal_consult SET answer=? WHERE id=?",
            ClinicService.text(body.get("answer"), "回复内容", 1500), row.get("id"));
        clinic.audit(String.valueOf(user.get("name")), "回复问诊", String.valueOf(row.get("id")));
        return Map.of("id", row.get("id"));
    }
}
