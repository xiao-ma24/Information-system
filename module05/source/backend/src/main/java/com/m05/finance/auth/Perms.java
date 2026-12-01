package com.m05.finance.auth;

import java.util.List;
import java.util.Map;

/** 前端 src/api/mock.js 与本类共用同一套角色码与权限码。 */
public final class Perms {

    public static final Map<String, String> ROLE_LABEL = Map.of(
            "student", "学生",
            "teacher", "教职工",
            "dept", "部门负责人",
            "finance", "财务审核岗",
            "admin", "系统管理员"
    );

    private static final Map<String, List<String>> ROLE_PERMS = Map.of(
            "student", List.of("doc.read", "doc.create", "bill.pay"),
            "teacher", List.of("doc.read", "doc.create", "payslip.read", "payroll.appeal"),
            "dept", List.of("doc.read", "doc.create", "payslip.read", "approve.dept", "payroll.confirm", "ledger.apply"),
            "finance", List.of("doc.read", "review.finance", "pay.manage", "ledger.read", "ledger.review", "recon.write",
                    "payslip.read", "payroll.prepare", "payroll.review", "payroll.pay", "payroll.archive",
                    "payroll.read.all"),
            "admin", List.of("admin.user", "ledger.read", "doc.read", "payroll.rule", "payroll.standard", "payroll.read.all")
    );

    private Perms() {
    }

    public static List<String> of(String roleCode) {
        return ROLE_PERMS.getOrDefault(roleCode, List.of());
    }

    public static String label(String roleCode) {
        return ROLE_LABEL.getOrDefault(roleCode, roleCode);
    }
}
