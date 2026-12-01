package com.campus.clinic.service;

import com.campus.clinic.common.ApiException;
import com.campus.clinic.db.Db;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class CodingService {

    public static final Map<String, String> STAFF_CODES = Map.of(
        "admin", "06", "doctor", "02", "pharmacy_manager", "03", "pharmacist", "03", "cashier", "01");

    public static final List<String[]> DEPARTMENTS = List.of(
        new String[]{"KS101", "挂号收费室"}, new String[]{"KS102", "药房"}, new String[]{"KS103", "全科门诊室"},
        new String[]{"KS201", "检验室"}, new String[]{"KS202", "体检中心"}, new String[]{"KS301", "护理站"},
        new String[]{"KS401", "中医康复室"}, new String[]{"KS104", "内科"}, new String[]{"KS105", "外科"},
        new String[]{"KS106", "五官科"}, new String[]{"KS203", "放射科"}, new String[]{"KS302", "信息科"});

    private static final Map<String, String> DEPARTMENT_ALIASES = Map.of(
        "收费处", "挂号收费室", "内科诊室", "内科", "全科门诊", "全科门诊室", "检验科", "检验室");

    private final Db db;

    public CodingService(Db db) {
        this.db = db;
    }

    public static String checkDigit(String digits) {
        int sum = 0;
        for (int i = 0; i < digits.length(); i++) {
            sum += Character.digit(digits.charAt(i), 10) * (i % 2 == 1 ? 3 : 1);
        }
        return String.valueOf((10 - sum % 10) % 10);
    }

    private String next(String scope, int width) {
        Map<String, Object> row = db.one("SELECT value FROM hos_code_sequence WHERE scope=?", scope);
        long value = row == null ? 1 : ((Number) row.get("value")).longValue() + 1;
        if (value >= Math.pow(10, width)) {
            throw new ApiException(409, "CODE_EXHAUSTED", "该类别编码已用尽，请联系管理员");
        }
        db.run("INSERT INTO hos_code_sequence(scope,value) VALUES(?,?) ON DUPLICATE KEY UPDATE value=VALUES(value)", scope, value);
        return String.format("%0" + width + "d", value);
    }

    public String allocate(String entity, String key, String prefix, int width, boolean checked, String legacy) {
        return db.inTx(() -> {
            Map<String, Object> existing = db.one("SELECT code FROM hos_business_code WHERE entity=? AND object_key=?", entity, key);
            if (existing != null) {
                return String.valueOf(existing.get("code"));
            }
            String digits = prefix + next(prefix, width);
            String code = digits + (checked ? checkDigit(digits.substring(2)) : "");
            db.run("INSERT INTO hos_business_code(entity,object_key,code,legacy) VALUES(?,?,?,?)", entity, key, code, legacy);
            return code;
        });
    }

    public String code(String entity, String key) {
        Map<String, Object> row = db.one("SELECT code FROM hos_business_code WHERE entity=? AND object_key=?", entity, key);
        return row == null ? null : String.valueOf(row.get("code"));
    }

    public String patient(String key, String identity, String legacy) {
        db.run("INSERT IGNORE INTO hos_patient_identity VALUES(?,?)", key, identity);
        Map<String, Object> row = db.one("SELECT identity_type FROM hos_patient_identity WHERE patient_id=?", key);
        String type = row == null ? "3" : String.valueOf(row.get("identity_type"));
        String date = today().replace("-", "");
        return allocate("patient", key, "HZ" + type + date.substring(2, 6), 3, false, legacy);
    }

    public String staff(String account, String role) {
        return allocate("staff", account, "ZG" + STAFF_CODES.getOrDefault(role, "02"), 4, false, "");
    }

    public String document(String entity, String key, String type, String day) {
        return allocate(entity, key, type + day.replace("-", "").substring(2), 4, false, "");
    }

    /**
     * 给历史处方补统一处方号；已有编码的处方不动，可重复执行。
     */
    public int backfillPrescriptions() {
        List<Map<String, Object>> rows = db.all("SELECT p.id, p.created_at FROM hos_prescription p "
            + "LEFT JOIN hos_business_code b ON b.entity='prescription' AND b.object_key=p.id "
            + "WHERE b.code IS NULL ORDER BY p.created_at, p.id");
        int count = 0;
        for (Map<String, Object> row : rows) {
            document("prescription", String.valueOf(row.get("id")), "CF", dayOf(row.get("created_at")));
            count++;
        }
        return count;
    }

    private String today() {
        return java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai")).toString();
    }

    private String dayOf(Object millis) {
        long value = millis == null ? System.currentTimeMillis() : ((Number) millis).longValue();
        return java.time.Instant.ofEpochMilli(value).atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate().toString();
    }

    @SuppressWarnings("unchecked")
    public Object decorate(Object value) {
        if (value instanceof List<?> list) {
            List<Object> out = new java.util.ArrayList<>();
            for (Object item : list) {
                out.add(decorate(item));
            }
            return out;
        }
        if (!(value instanceof Map)) {
            return value;
        }
        Map<String, Object> source = (Map<String, Object>) value;
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            out.put(entry.getKey(), decorate(entry.getValue()));
        }
        Object account = out.get("account");
        if (account != null && "staff".equals(String.valueOf(out.get("role")))) {
            out.put("staff_code", code("staff", String.valueOf(account)));
        }
        Object campusId = out.get("campus_id");
        if (campusId != null) {
            String campus = String.valueOf(campusId);
            out.put("patient_code", campus);
            String type = campus.startsWith("HZ") && campus.length() > 2 ? campus.substring(2, 3) : "";
            out.put("identity_type", type);
            out.put("identity_label", Map.of("1", "学生", "2", "教职工", "3", "校外人员").getOrDefault(type, ""));
        }
        Object department = out.get("department");
        if (department != null) {
            String name = DEPARTMENT_ALIASES.getOrDefault(String.valueOf(department), String.valueOf(department));
            String code = "";
            for (String[] entry : DEPARTMENTS) {
                if (entry[1].equals(name)) {
                    code = entry[0];
                }
            }
            out.put("department_code", code);
        }
        Object id = out.get("id");
        if (id != null) {
            String key = String.valueOf(id);
            for (String entity : List.of("prescription", "drug", "schedule", "receipt", "stock_receipt", "batch")) {
                String found = code(entity, key);
                if (found != null) {
                    out.put("code", found);
                    break;
                }
            }
            String dispense = code("dispense", key);
            if (dispense != null) {
                out.put("dispense_code", dispense);
            }
        }
        Object drugId = out.get("drug_id");
        if (drugId != null) {
            out.put("drug_code", code("drug", String.valueOf(drugId)));
        }
        Object supplier = out.get("supplier");
        if (supplier != null) {
            out.put("supplier_code", code("supplier", String.valueOf(supplier)));
        }
        if (out.get("details") != null && out.get("patient_id") != null && out.get("day") != null) {
            out.put("code", code("exam", out.get("patient_id") + ":" + out.get("day")));
        }
        return out;
    }

    public Map<String, Object> decorateMap(Map<String, Object> data) {
        return data;
    }
}
