package com.campus.clinic.service;

import com.campus.clinic.common.ApiException;
import com.campus.clinic.db.Db;
import edu.campus.authclient.CampusUser;
import edu.campus.authclient.CampusUserContext;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.context.annotation.RequestScope;

@Service
@Profile("campus")
@RequestScope
public class CampusClinicIdentity {
    private static final String ACCOUNTS = """
        SELECT a.account, a.role, a.name, a.patient_id, a.unified_login, a.business_id,
               p.id AS linked_patient, p.student_id, p.emp_id AS patient_emp_id,
               r.emp_id AS staff_emp_id, r.staff_role, COALESCE(s.deleted, 0) AS deleted
        FROM hos_portal_account a
        LEFT JOIN hos_patient p ON p.id = a.patient_id
        LEFT JOIN hos_staff_role r ON r.account = a.account
        LEFT JOIN hos_account_state s ON s.account = a.account
        """;
    private static final String UNBOUND = " AND (a.unified_login IS NULL OR a.unified_login = '')";
    private final Db db;
    private Map<String, Object> account;

    public CampusClinicIdentity(Db db) {
        this.db = db;
    }

    public Map<String, Object> account() {
        if (account == null) account = resolve();
        return new LinkedHashMap<>(account);
    }

    private Map<String, Object> resolve() {
        CampusUser campus = CampusUserContext.getOrNull();
        if (campus == null || campus.userId() == null || campus.userId().isBlank()) {
            throw new ApiException(401, "UNAUTHENTICATED", "请先登录校园门户");
        }
        boolean student = "STUDENT".equals(campus.role());
        String businessId = campus.businessId();
        Map<String, Object> row = unique(db.all(ACCOUNTS + "WHERE a.unified_login = ?", campus.userId()));
        boolean linkedByLogin = row != null;
        if (!linkedByLogin) {
            row = matchBusinessId(businessId, student);
        } else if (!campus.userId().equals(row.get("unified_login"))) {
            throw missingLink();
        }
        if (row == null || ((Number) row.get("deleted")).intValue() != 0) throw missingLink();

        String role = Objects.toString(row.get("role"), "");
        String link;
        if ("staff".equals(role) && !student && StaffRules.STAFF_ROLES.containsKey(row.get("staff_role"))) {
            link = (String) row.get("staff_emp_id");
        } else if ("student".equals(role) && row.get("linked_patient") != null) {
            link = (String) row.get(student ? "student_id" : "patient_emp_id");
        } else {
            throw missingLink();
        }
        if (!matches(row.get("business_id"), businessId) || !matches(link, businessId)
            || (!linkedByLogin && !Objects.equals(link, businessId) && !Objects.equals(row.get("business_id"), businessId))) {
            throw missingLink();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("account", row.get("account"));
        result.put("unified_login", campus.userId());
        result.put("business_id", businessId);
        result.put("role", role);
        result.put("name", row.get("name"));
        result.put("patient_id", row.get("patient_id"));
        return result;
    }

    private Map<String, Object> matchBusinessId(String id, boolean student) {
        if (id == null || id.isBlank()) return null;
        if (student) {
            return unique(db.all(ACCOUNTS + "WHERE a.role = 'student' AND (p.student_id = ? OR a.business_id = ?)"
                + UNBOUND, id, id));
        }
        Map<String, Object> staff = unique(db.all(ACCOUNTS + "WHERE a.role = 'staff' AND (r.emp_id = ? OR a.business_id = ?)"
            + UNBOUND, id, id));
        if (staff != null) return staff;
        return unique(db.all(ACCOUNTS + "WHERE a.role = 'student' AND (p.emp_id = ? OR a.business_id = ?)"
            + UNBOUND, id, id));
    }

    private Map<String, Object> unique(List<Map<String, Object>> matches) {
        if (matches.size() > 1) throw missingLink();
        return matches.isEmpty() ? null : matches.get(0);
    }

    private boolean matches(Object local, String businessId) {
        return local == null || local.toString().isBlank() || local.equals(businessId);
    }

    private ApiException missingLink() {
        return ApiException.forbidden("当前统一账号未关联有效的校医院患者档案或岗位");
    }
}
