package com.campus.clinic.service;

import com.campus.clinic.common.ApiException;
import com.campus.clinic.db.Db;
import com.campus.clinic.security.Passwords;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class StaffService {

    private final Db db;
    private final ClinicService clinic;
    private final PortalService portal;
    private final AuthService auth;
    private final Passwords passwords;
    private final CodingService codes;

    public StaffService(Db db, ClinicService clinic, PortalService portal, AuthService auth, Passwords passwords,
                        CodingService codes) {
        this.db = db;
        this.clinic = clinic;
        this.portal = portal;
        this.auth = auth;
        this.passwords = passwords;
        this.codes = codes;
    }

    public void logAudit(String account, String name, String staffRole, String action, String target, String detail,
                         String outcome) {
        db.run("INSERT INTO hos_staff_audit (account,name,staff_role,action,target,detail,outcome,reviewed,created_at) "
            + "VALUES(?,?,?,?,?,?,?,0,?)", account, name, staffRole, action, target, detail == null ? "" : detail,
            outcome == null ? "ok" : outcome, clinic.now());
    }

    public Map<String, Object> context(Map<String, Object> user) {
        long lowStock = clinic.drugs().stream().filter(drug -> ClinicService.num(drug, "stock") <= ClinicService.num(drug, "threshold")).count();
        long pendingDispense = db.count("SELECT COUNT(*) FROM hos_prescription r "
            + "LEFT JOIN hos_prescription_supply supply ON supply.prescription_id=r.id "
            + "WHERE r.status='paid' AND supply.refund_requested_at IS NULL");
        long todayVisits = db.count("SELECT COUNT(*) FROM hos_encounter e JOIN hos_schedule s ON s.id=e.schedule_id "
            + "WHERE s.day=? AND e.status<>'cancelled'", clinic.today());
        long myPending = db.count("SELECT COUNT(*) FROM hos_staff_permission_request WHERE account=? AND status='pending'",
            user.get("account"));
        boolean canApprovals = auth.permissions(user).contains("approvals");
        boolean canAudit = auth.permissions(user).contains("audit");
        boolean canClinical = auth.permissions(user).contains("clinical");
        boolean canBilling = auth.permissions(user).contains("billing");
        long pendingApprovals = canApprovals ? db.count("SELECT COUNT(*) FROM hos_staff_permission_request WHERE status='pending'") : 0;
        long auditAlerts = canAudit ? db.count("SELECT COUNT(*) FROM hos_staff_audit WHERE outcome='denied' AND reviewed=0") : 0;
        long pendingPurchases = db.count("SELECT COUNT(*) FROM hos_staff_purchase WHERE status='requested'");
        long pendingVisits = canClinical ? db.count("SELECT COUNT(*) FROM hos_encounter e "
            + "JOIN hos_schedule s ON s.id=e.schedule_id WHERE s.day=? AND e.status='waiting'", clinic.today()) : 0;
        long pendingExams = canClinical ? db.count("SELECT COUNT(*) FROM hos_portal_exam WHERE completed=0") : 0;
        long pendingReports = canClinical ? db.count("SELECT COUNT(*) FROM hos_portal_report r "
            + "LEFT JOIN hos_portal_bill b ON b.id=CONCAT('CK-',r.id) WHERE r.result IS NULL AND (b.id IS NULL OR b.status='paid')") : 0;
        long pendingBilling = canBilling ? portal.billingQueue().size() : 0;
        long pendingRefunds = canBilling ? db.count("SELECT COUNT(*) FROM hos_prescription_supply s "
            + "JOIN hos_prescription r ON r.id=s.prescription_id WHERE r.status='paid' AND s.refund_requested_at IS NOT NULL") : 0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", user);
        out.put("role", user.get("staff_role"));
        out.put("role_label", user.get("staff_role_label"));
        out.put("department", user.get("department"));
        out.put("title", user.get("title"));
        out.put("permissions", user.get("permissions"));
        out.put("permission_labels", StaffRules.PERMISSION_LABELS);
        List<Map<String, Object>> roles = new ArrayList<>();
        for (String role : StaffRules.STAFF_ROLE_ORDER) {
            Map<String, Object> definition = StaffRules.STAFF_ROLES.get(role);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("value", role);
            row.put("label", definition.get("label"));
            row.put("description", definition.get("description"));
            roles.add(row);
        }
        out.put("roles", roles);
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("lowStock", lowStock);
        counts.put("pendingDispense", pendingDispense);
        counts.put("todayVisits", todayVisits);
        counts.put("myPending", myPending);
        counts.put("pendingApprovals", pendingApprovals);
        counts.put("auditAlerts", auditAlerts);
        counts.put("pendingPurchases", pendingPurchases);
        counts.put("pendingVisits", pendingVisits);
        counts.put("pendingExams", pendingExams);
        counts.put("pendingReports", pendingReports);
        counts.put("pendingBilling", pendingBilling);
        counts.put("pendingRefunds", pendingRefunds);
        out.put("counts", counts);
        return out;
    }

    public List<Map<String, Object>> team(Map<String, Object> user) {
        auth.requirePermission(user, "team");
        List<Map<String, Object>> rows = db.all("SELECT a.account, a.name, r.staff_role, r.department, r.title, c.code AS staff_code "
            + "FROM hos_portal_account a LEFT JOIN hos_staff_role r ON r.account=a.account "
            + "LEFT JOIN hos_business_code c ON c.entity='staff' "
            + "AND c.object_key = CONVERT(a.account USING utf8mb4) COLLATE utf8mb4_unicode_ci "
            + "WHERE a.role='staff' AND NOT EXISTS (SELECT 1 FROM hos_account_state s WHERE s.account=a.account AND s.deleted=1) "
            + "ORDER BY a.account");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String role = row.get("staff_role") == null ? "doctor" : String.valueOf(row.get("staff_role"));
            Map<String, Object> item = new LinkedHashMap<>(row);
            item.put("staff_role", role);
            item.put("role_label", StaffRules.roleLabel(role));
            item.put("permissions", permissionsFor(String.valueOf(row.get("account")), role));
            out.add(item);
        }
        return out;
    }

    public List<String> permissionsFor(String account, String role) {
        List<String> granted = db.all("SELECT permission FROM hos_staff_permission WHERE account=?", account).stream()
            .map(row -> String.valueOf(row.get("permission"))).toList();
        return StaffRules.effectivePermissions(role, granted);
    }

    private void requireAdmin(Map<String, Object> user) {
        if (!"admin".equals(String.valueOf(user.get("staff_role")))) {
            throw ApiException.forbidden("只有系统管理员可以维护员工账号");
        }
    }

    private Map<String, Object> memberFields(Map<String, Object> body) {
        String name = ClinicService.text(body.get("name"), "姓名", 40);
        String role = Objects.toString(body.get("staff_role"), "");
        if (!StaffRules.STAFF_ROLES.containsKey(role)) {
            throw ApiException.badRequest("请选择有效的岗位角色");
        }
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("name", name);
        fields.put("role", role);
        fields.put("department", ClinicService.text(body.get("department"), "科室", 60));
        fields.put("title", ClinicService.text(body.get("title"), "职称", 60));
        return fields;
    }

    private String staffPassword(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (text.length() < 6 || text.length() > 72) {
            throw ApiException.badRequest("密码须为 6 至 72 个字符");
        }
        return passwords.hash(text);
    }

    public Map<String, Object> teamCreate(Map<String, Object> user, Map<String, Object> body) {
        requireAdmin(user);
        String account = Objects.toString(body.get("account"), "").trim();
        if (!account.matches("(?i)^\\d{17}[\\dX]$")) {
            throw ApiException.badRequest("请输入 18 位身份证号码");
        }
        account = account.toUpperCase();
        Map<String, Object> fields = memberFields(body);
        String password = staffPassword(body.get("password"));
        String finalAccount = account;
        return db.inTx(() -> {
            ClinicService.conflict(db.one("SELECT account FROM hos_portal_account WHERE account=?", finalAccount) == null,
                "此身份证号码已注册或已归档，不能重复创建");
            db.run("INSERT INTO hos_portal_account (account,password,role,patient_id,name) VALUES(?,?,?,?,?)",
                finalAccount, password, "staff", null, fields.get("name"));
            db.run("INSERT INTO hos_staff_role (account,staff_role,department,title) VALUES(?,?,?,?)",
                finalAccount, fields.get("role"), fields.get("department"), fields.get("title"));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("account", finalAccount);
            out.put("name", fields.get("name"));
            out.put("staff_code", codes.staff(finalAccount, String.valueOf(fields.get("role"))));
            return out;
        });
    }

    public Map<String, Object> teamUpdate(Map<String, Object> user, String account, Map<String, Object> body) {
        requireAdmin(user);
        Map<String, Object> member = team(user).stream()
            .filter(row -> account.equals(String.valueOf(row.get("account")))).findFirst().orElse(null);
        if (member == null) {
            throw ApiException.notFound("工作人员不存在");
        }
        Map<String, Object> fields = memberFields(body);
        String password = body.get("password") == null || String.valueOf(body.get("password")).isEmpty()
            ? null : staffPassword(body.get("password"));
        ClinicService.conflict(account.equals(String.valueOf(user.get("account"))) ? "admin".equals(fields.get("role")) : true,
            "不能移除自己的系统管理员角色");
        String previousRole = String.valueOf(member.get("staff_role"));
        return db.inTx(() -> {
            db.run("UPDATE hos_portal_account SET name=? WHERE account=?", fields.get("name"), account);
            db.run("UPDATE hos_staff_role SET staff_role=?,department=?,title=? WHERE account=?",
                fields.get("role"), fields.get("department"), fields.get("title"), account);
            if (password != null) {
                db.run("UPDATE hos_portal_account SET password=? WHERE account=?", password, account);
            }
            if (password != null || !Objects.equals(previousRole, String.valueOf(fields.get("role")))) {
                db.run("DELETE FROM hos_portal_session WHERE account=?", account);
                db.run("DELETE FROM hos_portal_recovery WHERE account=?", account);
            }
            if (!Objects.equals(previousRole, String.valueOf(fields.get("role")))) {
                db.run("DELETE FROM hos_staff_permission WHERE account=?", account);
                db.run("UPDATE hos_staff_permission_request SET status='rejected',decided_at=?,decided_by=?,"
                    + "decision_note='岗位变更，原申请已关闭' WHERE account=? AND status='pending'",
                    clinic.now(), user.get("account"), account);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("account", account);
            out.put("name", fields.get("name"));
            out.put("staff_code", member.get("staff_code"));
            return out;
        });
    }

    public Map<String, Object> teamDelete(Map<String, Object> user, String account) {
        requireAdmin(user);
        Map<String, Object> member = team(user).stream()
            .filter(row -> account.equals(String.valueOf(row.get("account")))).findFirst().orElse(null);
        if (member == null) {
            throw ApiException.notFound("工作人员不存在");
        }
        ClinicService.conflict(!account.equals(String.valueOf(user.get("account"))), "不能删除当前登录的管理员账号");
        return db.inTx(() -> {
            db.run("INSERT INTO hos_account_state VALUES(?,1) ON DUPLICATE KEY UPDATE deleted=1", account);
            db.run("DELETE FROM hos_portal_session WHERE account=?", account);
            db.run("DELETE FROM hos_portal_recovery WHERE account=?", account);
            db.run("DELETE FROM hos_staff_permission WHERE account=?", account);
            db.run("UPDATE hos_staff_permission_request SET status='rejected',decided_at=?,decided_by=?,"
                + "decision_note='账号已删除' WHERE account=? AND status='pending'", clinic.now(), user.get("account"), account);
            db.run("UPDATE hos_business_code SET archived=1 WHERE entity='staff' AND object_key=?", account);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("account", account);
            out.put("name", member.get("name"));
            out.put("staff_code", member.get("staff_code"));
            return out;
        });
    }

    private static final String REQUEST_SQL = "SELECT q.*, a.name, r.staff_role FROM hos_staff_permission_request q "
        + "JOIN hos_portal_account a ON a.account=q.account LEFT JOIN hos_staff_role r ON r.account=q.account";

    public List<Map<String, Object>> myRequests(Map<String, Object> user) {
        List<Map<String, Object>> rows = db.all(REQUEST_SQL + " WHERE q.account=? ORDER BY q.created_at DESC, q.id DESC",
            user.get("account"));
        return rows.stream().map(row -> {
            Map<String, Object> copy = new LinkedHashMap<>(row);
            copy.put("role_label", StaffRules.roleLabel(row.get("staff_role") == null ? "doctor" : String.valueOf(row.get("staff_role"))));
            return copy;
        }).toList();
    }

    public List<Map<String, Object>> allRequests(Map<String, Object> user) {
        auth.requirePermission(user, "approvals");
        List<Map<String, Object>> rows = db.all(REQUEST_SQL + " ORDER BY CASE q.status WHEN 'pending' THEN 0 ELSE 1 END, "
            + "q.created_at DESC, q.id DESC").stream().map(row -> {
            Map<String, Object> copy = new LinkedHashMap<>(row);
            copy.put("role_label", StaffRules.roleLabel(row.get("staff_role") == null ? "doctor" : String.valueOf(row.get("staff_role"))));
            return copy;
        }).toList();
        return rows;
    }

    public Map<String, Object> requestCreate(Map<String, Object> user, Map<String, Object> body) {
        String permission = ClinicService.text(body.get("permission"), "申请权限", 40);
        if (!StaffRules.PERMISSION_LABELS.containsKey(permission)) {
            throw ApiException.badRequest("无效的权限类型");
        }
        ClinicService.conflict(!auth.permissions(user).contains(permission), "当前账号已经拥有该权限");
        ClinicService.conflict(db.one("SELECT id FROM hos_staff_permission_request WHERE account=? AND permission=? "
            + "AND status='pending'", user.get("account"), permission) == null, "该权限已有待审批申请");
        String reason = ClinicService.text(body.get("reason"), "申请理由", 500);
        String id = UUID.randomUUID().toString();
        db.run("INSERT INTO hos_staff_permission_request VALUES(?,?,?,?,?,?,?,?,?)", id, user.get("account"),
            permission, reason, "pending", clinic.now(), null, null, "");
        return Map.of("id", id);
    }

    public Map<String, Object> requestDecide(Map<String, Object> user, String id, Map<String, Object> body) {
        auth.requirePermission(user, "approvals");
        Map<String, Object> request = clinic.found(db.one("SELECT * FROM hos_staff_permission_request WHERE id=?", id),
            "权限申请不存在");
        ClinicService.conflict("pending".equals(String.valueOf(request.get("status"))), "该申请已经处理");
        String action = Objects.toString(body.get("action"), "");
        if (!List.of("approve", "reject").contains(action)) {
            throw ApiException.badRequest("无效的审批操作");
        }
        String note = body.get("note") instanceof String text ? text.trim().substring(0, Math.min(300, text.trim().length())) : "";
        String status = "approve".equals(action) ? "approved" : "rejected";
        return db.inTx(() -> {
            db.run("UPDATE hos_staff_permission_request SET status=?,decided_at=?,decided_by=?,decision_note=? WHERE id=?",
                status, clinic.now(), user.get("account"), note, id);
            if ("approved".equals(status)) {
                db.run("REPLACE INTO hos_staff_permission VALUES(?,?,?,?)", request.get("account"), request.get("permission"),
                    user.get("account"), clinic.now());
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", id);
            out.put("status", status);
            return out;
        });
    }

    public List<Map<String, Object>> auditList(Map<String, Object> user, String outcome, String reviewed, String role) {
        auth.requirePermission(user, "audit");
        List<Map<String, Object>> rows = db.all("SELECT * FROM hos_staff_audit ORDER BY id DESC LIMIT 300");
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            if (outcome != null && !outcome.isEmpty() && !outcome.equals(String.valueOf(row.get("outcome")))) {
                continue;
            }
            if ((reviewed != null && ("0".equals(reviewed) || "1".equals(reviewed))
                && !reviewed.equals(String.valueOf(row.get("reviewed"))))) {
                continue;
            }
            if (role != null && !role.isEmpty() && !role.equals(String.valueOf(row.get("staff_role")))) {
                continue;
            }
            Map<String, Object> copy = new LinkedHashMap<>(row);
            copy.put("role_label", StaffRules.roleLabel(row.get("staff_role") == null ? "doctor" : String.valueOf(row.get("staff_role"))));
            filtered.add(copy);
        }
        return filtered;
    }

    public Map<String, Object> auditReview(Map<String, Object> user, String id) {
        auth.requirePermission(user, "audit");
        Map<String, Object> row = clinic.found(db.one("SELECT * FROM hos_staff_audit WHERE id=?", id), "审计记录不存在");
        db.run("UPDATE hos_staff_audit SET reviewed=1 WHERE id=?", row.get("id"));
        return Map.of("id", row.get("id"));
    }

    public Map<String, Object> pharmacyOverview(Map<String, Object> user) {
        auth.requirePermission(user, "pharmacy_view");
        List<Map<String, Object>> catalog = clinic.drugs();
        List<Map<String, Object>> lowStock = catalog.stream()
            .filter(drug -> ClinicService.num(drug, "stock") <= ClinicService.num(drug, "threshold")).toList();
        List<Map<String, Object>> batches = clinic.batches();
        List<String> permissions = auth.permissions(user);
        List<Map<String, Object>> pending = new ArrayList<>();
        if (permissions.contains("dispense")) {
            for (Map<String, Object> row : clinic.prescriptions()) {
                if ("paid".equals(String.valueOf(row.get("status"))) && row.get("refund_requested_at") == null) {
                    pending.add(row);
                }
            }
            pending.sort((a, b) -> Long.compare(ClinicService.numItem(a.get("paid_at")), ClinicService.numItem(b.get("paid_at"))));
        }
        List<Map<String, Object>> demand = new ArrayList<>();
        if (permissions.contains("inventory") || permissions.contains("purchase")) {
            demand = db.all("SELECT i.drug_id, SUM(i.quantity) AS quantity FROM hos_prescription_supply s "
                + "JOIN hos_prescription r ON r.id=s.prescription_id JOIN hos_prescription_item i ON i.prescription_id=r.id "
                + "WHERE r.status='paid' AND s.refund_requested_at IS NULL GROUP BY i.drug_id");
        }
        Map<String, Long> requested = new HashMap<>();
        for (Map<String, Object> row : demand) {
            requested.put(String.valueOf(row.get("drug_id")), ClinicService.numItem(row.get("quantity")));
        }
        List<Map<String, Object>> shortages = new ArrayList<>();
        for (Map<String, Object> drug : catalog) {
            long needed = requested.getOrDefault(String.valueOf(drug.get("id")), 0L) - ClinicService.numItem(drug.get("stock"));
            if (needed > 0) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", drug.get("id"));
                row.put("name", drug.get("name"));
                row.put("unit", drug.get("unit"));
                row.put("stock", drug.get("stock"));
                row.put("needed", needed);
                shortages.add(row);
            }
        }
        List<Map<String, Object>> purchases = new ArrayList<>();
        if (permissions.contains("inventory") || permissions.contains("purchase")) {
            purchases = db.all("SELECT p.*, d.name AS drug_name, d.unit, a.name AS created_by_name "
                + "FROM hos_staff_purchase p JOIN hos_drug d ON d.id=p.drug_id "
                + "LEFT JOIN hos_portal_account a ON a.account=p.created_by "
                + "ORDER BY CASE p.status WHEN 'requested' THEN 0 ELSE 1 END, p.created_at DESC, p.id DESC");
        }
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("drugs", catalog.size());
        stats.put("lowStock", lowStock.size());
        stats.put("pendingDispense", db.count("SELECT COUNT(*) FROM hos_prescription r "
            + "LEFT JOIN hos_prescription_supply s ON s.prescription_id=r.id "
            + "WHERE r.status='paid' AND s.refund_requested_at IS NULL"));
        long pendingPurchases = purchases.stream().filter(row -> "requested".equals(String.valueOf(row.get("status")))).count();
        stats.put("purchasePending", pendingPurchases);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("drugs", catalog);
        out.put("lowStock", lowStock);
        out.put("batches", batches);
        out.put("pending", pending);
        out.put("shortages", shortages);
        out.put("purchases", purchases);
        out.put("stats", stats);
        return out;
    }

    public Map<String, Object> purchaseCreate(Map<String, Object> user, Map<String, Object> body) {
        auth.requirePermission(user, "purchase");
        Map<String, Object> drug = clinic.found(db.one("SELECT * FROM hos_drug WHERE id=?",
            Objects.toString(body.get("drug_id"), "")), "药品不存在");
        long quantity = ClinicService.integer(body.get("quantity"), "采购数量", 10000);
        String supplier = ClinicService.text(body.get("supplier"), "供应商", 80);
        String note = body.get("note") instanceof String text ? text.trim().substring(0, Math.min(300, text.trim().length())) : "";
        String id = UUID.randomUUID().toString();
        db.run("INSERT INTO hos_staff_purchase VALUES(?,?,?,?,?,?,?,?,?)", id, drug.get("id"), quantity, supplier,
            note, "requested", clinic.now(), user.get("account"), null);
        return Map.of("id", id);
    }

    public Map<String, Object> purchaseCancel(Map<String, Object> user, String id) {
        auth.requirePermission(user, "purchase");
        Map<String, Object> row = clinic.found(db.one("SELECT * FROM hos_staff_purchase WHERE id=?", id), "采购单不存在");
        ClinicService.conflict("requested".equals(String.valueOf(row.get("status"))), "该采购单已经处理");
        db.run("UPDATE hos_staff_purchase SET status='cancelled' WHERE id=?", id);
        return Map.of("id", id);
    }

    public Map<String, Object> receiveStock(Map<String, Object> user, Map<String, Object> body) {
        auth.requirePermission(user, "inventory");
        return db.inTx(() -> {
            Map<String, Object> existing = db.one("SELECT f.*, s.drug_id, s.batch, s.expiry FROM hos_stock_flow f "
                + "JOIN hos_stock s ON s.id=f.stock_id WHERE f.id=?", Objects.toString(body.get("request_id"), ""));
            if (existing != null) {
                ClinicService.conflict(ClinicService.numItem(existing.get("quantity")) == ClinicService.numItem(body.get("quantity"))
                    && Objects.equals(String.valueOf(existing.get("drug_id")), Objects.toString(body.get("drug_id")))
                    && Objects.equals(String.valueOf(existing.get("batch")), Objects.toString(body.get("batch")))
                    && Objects.equals(String.valueOf(existing.get("expiry")), Objects.toString(body.get("expiry"))),
                    "入库请求编号已用于其他入库记录");
                if (body.get("purchase_id") != null) {
                    ClinicService.conflict(db.one("SELECT request_id FROM hos_purchase_receipt "
                        + "WHERE request_id=? AND purchase_id=?", body.get("request_id"), body.get("purchase_id")) == null,
                        "入库请求与采购单不一致");
                }
                return Map.of("id", existing.get("id"));
            }
            if (body.get("purchase_id") != null) {
                Map<String, Object> purchase = clinic.found(db.one("SELECT * FROM hos_staff_purchase WHERE id=?",
                    body.get("purchase_id")), "采购单不存在");
                ClinicService.conflict("requested".equals(String.valueOf(purchase.get("status"))), "采购单已经处理，请刷新");
                ClinicService.conflict(Objects.equals(String.valueOf(purchase.get("drug_id")), Objects.toString(body.get("drug_id")))
                    && ClinicService.numItem(purchase.get("quantity")) == ClinicService.numItem(body.get("quantity")),
                    "入库药品和数量必须与采购单一致");
            }
            Map<String, Object> result = clinic.stockReceive(body);
            if (body.get("purchase_id") != null) {
                db.run("UPDATE hos_staff_purchase SET status='received', received_at=? WHERE id=? AND status='requested'",
                    clinic.now(), body.get("purchase_id"));
                db.run("INSERT INTO hos_purchase_receipt VALUES(?,?)", body.get("request_id"), body.get("purchase_id"));
            }
            return result;
        });
    }
}
