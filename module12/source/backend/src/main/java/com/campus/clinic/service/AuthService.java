package com.campus.clinic.service;

import com.campus.clinic.common.ApiException;
import com.campus.clinic.db.Db;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final Pattern TOKEN = Pattern.compile("^[a-f0-9]{64}$");

    private final Db db;
    private final CampusClinicIdentity campus;

    public AuthService(Db db, ObjectProvider<CampusClinicIdentity> campus) {
        this.db = db;
        this.campus = campus.getIfAvailable();
    }

    public Map<String, Object> staffAccess(String account) {
        Map<String, Object> profile = db.one("SELECT * FROM hos_staff_role WHERE account=?", account);
        if (campus != null && (profile == null || !StaffRules.STAFF_ROLES.containsKey(profile.get("staff_role")))) {
            throw ApiException.forbidden("当前账号未分配有效的校医院岗位");
        }
        String role = profile == null || profile.get("staff_role") == null ? "doctor" : String.valueOf(profile.get("staff_role"));
        List<Map<String, Object>> granted = db.all("SELECT permission FROM hos_staff_permission WHERE account=?", account);
        List<String> permissions = StaffRules.effectivePermissions(role, granted.stream()
            .map(row -> String.valueOf(row.get("permission"))).toList());
        Map<String, Object> access = new LinkedHashMap<>();
        access.put("role", role);
        access.put("label", StaffRules.roleLabel(role));
        access.put("department", profile == null ? "" : String.valueOf(profile.getOrDefault("department", "")));
        access.put("title", profile == null ? "" : String.valueOf(profile.getOrDefault("title", "")));
        access.put("permissions", permissions);
        return access;
    }

    public Map<String, Object> session(String token) {
        return session(token, null);
    }

    public Map<String, Object> session(String token, String expectedRole) {
        Map<String, Object> row = campus == null ? nativeSession(token) : campus.account();
        String role = String.valueOf(row.get("role"));
        if (expectedRole != null && !expectedRole.equals(role)) {
            throw ApiException.forbidden("当前账号无权执行此操作");
        }
        if ("staff".equals(role)) {
            Map<String, Object> access = staffAccess(String.valueOf(row.get("account")));
            row.put("staff_role", access.get("role"));
            row.put("staff_role_label", access.get("label"));
            row.put("department", access.get("department"));
            row.put("title", access.get("title"));
            row.put("permissions", access.get("permissions"));
        }
        return row;
    }

    private Map<String, Object> nativeSession(String token) {
        if (token == null || !TOKEN.matcher(token).matches()) {
            throw new ApiException(401, "UNAUTHENTICATED", "请先登录");
        }
        Map<String, Object> row = db.one("SELECT a.account, a.unified_login, a.business_id, a.role, a.name, a.patient_id "
            + "FROM hos_portal_session s "
            + "JOIN hos_portal_account a ON a.account=s.account "
            + "LEFT JOIN hos_account_state d ON d.account=a.account "
            + "WHERE s.token=? AND s.expires>? AND COALESCE(d.deleted, 0) = 0",
            token, System.currentTimeMillis());
        if (row == null) {
            throw new ApiException(401, "UNAUTHENTICATED", "请先登录");
        }
        return row;
    }

    public String bearer(String header) {
        if (header == null) {
            return null;
        }
        java.util.regex.Matcher matcher = Pattern.compile("^Bearer ([a-f0-9]{64})$").matcher(header);
        return matcher.matches() ? matcher.group(1) : null;
    }

    @SuppressWarnings("unchecked")
    public List<String> permissions(Map<String, Object> user) {
        Object list = user == null ? null : user.get("permissions");
        return list instanceof List ? (List<String>) list : List.of();
    }

    public void requirePermission(Map<String, Object> user, String permission) {
        if (!permissions(user).contains(permission)) {
            throw new ApiException(403, "FORBIDDEN", "当前身份没有此操作权限");
        }
    }
}
