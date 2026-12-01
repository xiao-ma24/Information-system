package com.campus.clinic.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class StaffRules {

    public static final Map<String, String> PERMISSION_LABELS = new LinkedHashMap<>();
    public static final List<String> STAFF_ROLE_ORDER = List.of("admin", "doctor", "pharmacy_manager", "pharmacist", "cashier");
    public static final Map<String, Map<String, Object>> STAFF_ROLES = new LinkedHashMap<>();

    static {
        PERMISSION_LABELS.put("clinical", "诊疗工作");
        PERMISSION_LABELS.put("pharmacy_view", "药房查看");
        PERMISSION_LABELS.put("inventory", "药品入库");
        PERMISSION_LABELS.put("purchase", "采购管理");
        PERMISSION_LABELS.put("dispense", "发药出库");
        PERMISSION_LABELS.put("billing", "收费结算");
        PERMISSION_LABELS.put("operations", "排班发号源");
        PERMISSION_LABELS.put("audit", "操作审计");
        PERMISSION_LABELS.put("approvals", "权限审批");
        PERMISSION_LABELS.put("team", "工作人员管理");

        STAFF_ROLES.put("admin", role("系统管理员", "拥有全部权限，负责排班号源、权限审批、操作审计和工作人员管理。",
            new ArrayList<>(PERMISSION_LABELS.keySet())));
        STAFF_ROLES.put("doctor", role("医生", "负责接诊、病历、医嘱、检查申请和健康档案。",
            List.of("clinical", "pharmacy_view")));
        STAFF_ROLES.put("pharmacy_manager", role("药库管理员", "负责库存预警、联系供应商采购和药品入库。",
            List.of("pharmacy_view", "inventory", "purchase")));
        STAFF_ROLES.put("pharmacist", role("发药师", "负责核对处方并为患者发药出库。",
            List.of("pharmacy_view", "dispense")));
        STAFF_ROLES.put("cashier", role("收费员", "负责门诊收费、退费和票据。",
            List.of("billing")));
    }

    private static Map<String, Object> role(String label, String description, List<String> permissions) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("label", label);
        map.put("description", description);
        map.put("permissions", permissions);
        return map;
    }

    private StaffRules() {
    }

    public static String roleLabel(String role) {
        Map<String, Object> entry = STAFF_ROLES.get(role);
        return entry == null ? "工作人员" : String.valueOf(entry.get("label"));
    }

    @SuppressWarnings("unchecked")
    public static List<String> basePermissions(String role) {
        Map<String, Object> entry = STAFF_ROLES.get(role);
        if (entry == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>((List<String>) entry.get("permissions"));
    }

    public static List<String> effectivePermissions(String role, List<String> granted) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>(basePermissions(role));
        set.addAll(granted);
        if (set.contains("inventory") || set.contains("purchase")) {
            set.add("pharmacy_view");
        }
        return new ArrayList<>(set);
    }

    public static String prescriptionPermission(String action) {
        if (List.of("dispense", "supply-hold", "supply-refund", "supply-resume").contains(action)) {
            return "dispense";
        }
        return List.of("pay", "refund").contains(action) ? "billing" : "pharmacy_view";
    }
}
