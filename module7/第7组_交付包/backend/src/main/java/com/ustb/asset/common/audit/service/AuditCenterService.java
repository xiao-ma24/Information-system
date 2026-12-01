package com.ustb.asset.common.audit.service;

import com.ustb.asset.common.auth.LoginContext;
import com.ustb.asset.common.auth.LoginUserInfo;
import com.ustb.asset.common.auth.Permission;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.dto.VerifyRequest;
import com.ustb.asset.module3_lease.service.TalentService;
import com.ustb.asset.module4_venue.service.VenueService;
import com.ustb.asset.module5_equipment.service.EquipmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 审核中心服务
 * <p>
 * 把分散在三个业务模块里的待审事项汇总成一张统一的待办列表，
 * 让管理人员不用逐个模块去找。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditCenterService {

    private final JdbcTemplate jdbc;
    private final VenueService venueService;
    private final EquipmentService equipmentService;
    private final TalentService talentService;

    /** 类型常量 */
    public static final String TYPE_VENUE = "venue";
    public static final String TYPE_EQUIPMENT = "equipment";
    public static final String TYPE_TALENT = "talent";

    // ========================================================================
    //  待办汇总
    // ========================================================================

    /** 各类待审数量 */
    public Map<String, Object> summary() {
        Permission.checkManager();

        int venuePending = count("SELECT COUNT(*) FROM ast_borrow WHERE audit_status = '0'");
        // 设备：校内 audit_status=1 待初审；校外 audit_status=0 待初审、1 待终审
        int equipPending = count(
                "SELECT COUNT(*) FROM ast_asset_borrow " +
                "WHERE (borrow_scope = '1' AND audit_status IN ('0','1')) " +
                "   OR (borrow_scope = '2' AND audit_status IN ('0','1'))");
        int talentPending = count("SELECT COUNT(*) FROM t_talent WHERE verify_status = 0");

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("venue", venuePending);
        m.put("equipment", equipPending);
        m.put("talent", talentPending);
        m.put("total", venuePending + equipPending + talentPending);
        return m;
    }

    // ========================================================================
    //  待审列表
    // ========================================================================

    public Map<String, Object> pending(String type, Integer page, Integer pageSize) {
        Permission.checkManager();

        List<Map<String, Object>> rows = new ArrayList<>();
        if (type == null || type.isBlank() || TYPE_VENUE.equals(type)) {
            rows.addAll(venuePending());
        }
        if (type == null || type.isBlank() || TYPE_EQUIPMENT.equals(type)) {
            rows.addAll(equipmentPending());
        }
        if (type == null || type.isBlank() || TYPE_TALENT.equals(type)) {
            rows.addAll(talentPending());
        }

        // 按申请时间倒序
        rows.sort((a, b) -> {
            String ta = String.valueOf(a.getOrDefault("applyTime", ""));
            String tb = String.valueOf(b.getOrDefault("applyTime", ""));
            return tb.compareTo(ta);
        });

        return paginate(rows, page, pageSize);
    }

    /** 场地借用待审 */
    private List<Map<String, Object>> venuePending() {
        List<Map<String, Object>> list = jdbc.queryForList(
                "SELECT b.borrow_id, b.emp_id, e.emp_name, e.employee_title, e.org_id, " +
                "       r.room_name, r.room_id, b.borrow_date, b.time_start, b.time_end, " +
                "       b.person_num, b.purpose " +
                "FROM ast_borrow b " +
                "  LEFT JOIN ast_employee e ON e.emp_id = b.emp_id " +
                "  LEFT JOIN aca_room r ON r.room_id = b.room_id " +
                "WHERE b.audit_status = '0' " +
                "ORDER BY b.borrow_date DESC, b.time_start DESC");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", TYPE_VENUE);
            m.put("typeName", "场地借用");
            m.put("id", r.get("borrow_id"));
            m.put("applyEmpId", r.get("emp_id"));
            m.put("applyName", r.get("emp_name"));
            m.put("applyTitle", r.get("employee_title"));
            m.put("orgId", r.get("org_id"));
            m.put("target", r.get("room_name"));
            m.put("applyTime", String.valueOf(r.get("borrow_date")));
            m.put("detail", String.format("借用 %s ~ %s，%s 人，用途：%s",
                    shortTime(r.get("time_start")), shortTime(r.get("time_end")),
                    r.get("person_num"), nvl(r.get("purpose"))));
            m.put("status", "待审核");
            out.add(m);
        }
        return out;
    }

    /** 设备借用待审 */
    private List<Map<String, Object>> equipmentPending() {
        List<Map<String, Object>> list = jdbc.queryForList(
                "SELECT b.borrow_id, b.emp_id, e.emp_name, e.employee_title, " +
                "       a.asset_name, a.asset_no, b.borrow_scope, b.audit_status, " +
                "       b.borrow_date, b.due_date, b.purpose, b.borrower_unit, " +
                "       b.borrower_contact, b.rent_amount " +
                "FROM ast_asset_borrow b " +
                "  LEFT JOIN ast_employee e ON e.emp_id = b.emp_id " +
                "  LEFT JOIN ast_asset a ON a.asset_id = b.asset_id " +
                "WHERE (b.borrow_scope = '1' AND b.audit_status IN ('0','1')) " +
                "   OR (b.borrow_scope = '2' AND b.audit_status IN ('0','1')) " +
                "ORDER BY b.borrow_date DESC");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : list) {
            boolean offsite = "1".equals(String.valueOf(r.get("borrow_scope")));
            String auditStatus = String.valueOf(r.get("audit_status"));

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", TYPE_EQUIPMENT);
            m.put("typeName", offsite ? "设备借用·校外" : "设备借用·校内");
            m.put("id", r.get("borrow_id"));
            m.put("applyEmpId", r.get("emp_id"));
            m.put("applyName", r.get("emp_name"));
            m.put("applyTitle", r.get("employee_title"));
            m.put("target", r.get("asset_name") + "（" + r.get("asset_no") + "）");
            m.put("applyTime", String.valueOf(r.get("borrow_date")));
            m.put("detail", String.format("借期 %s ~ %s，用途：%s",
                    r.get("borrow_date"), r.get("due_date"), nvl(r.get("purpose"))));
            if (offsite) {
                m.put("status", "0".equals(auditStatus) ? "待初审" : "待终审");
                m.put("extra", String.format("借用人：%s / %s，预估租金 %s 元",
                        nvl(r.get("borrower_unit")), nvl(r.get("borrower_contact")),
                        nvl(r.get("rent_amount"))));
            } else {
                m.put("status", "待审核");
            }
            out.add(m);
        }
        return out;
    }

    /** 人才资格待审 */
    private List<Map<String, Object>> talentPending() {
        List<Map<String, Object>> list = jdbc.queryForList(
                "SELECT t.emp_id, t.emp_name, t.talent_level, t.title_level, " +
                "       t.education, t.grad_school, t.major, t.apply_date, t.subsidy " +
                "FROM t_talent t WHERE t.verify_status = 0 " +
                "ORDER BY t.apply_date DESC");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", TYPE_TALENT);
            m.put("typeName", "人才住房资格");
            m.put("id", r.get("emp_id"));
            m.put("applyEmpId", r.get("emp_id"));
            m.put("applyName", r.get("emp_name"));
            m.put("applyTitle", r.get("title_level"));
            m.put("target", r.get("talent_level") + " 类人才");
            m.put("applyTime", String.valueOf(r.get("apply_date")));
            m.put("detail", String.format("%s · %s · %s，补贴 %s 元/月",
                    r.get("education"), r.get("grad_school"), r.get("major"), r.get("subsidy")));
            m.put("status", "待审核");
            out.add(m);
        }
        return out;
    }

    // ========================================================================
    //  审核
    // ========================================================================

    public void audit(String type, String id, boolean pass, String remark) {
        LoginUserInfo user = Permission.checkManager();
        String auditor = user.empId();

        if (!pass && (remark == null || remark.trim().length() < 2)) {
            throw new BusinessException("驳回时必须填写审核意见");
        }

        switch (type == null ? "" : type) {
            case TYPE_VENUE -> {
                venueService.audit(Long.valueOf(id), pass ? "1" : "2", auditor, remark);
                log.info("审核场地借用 id={} 结果={} 审核人={}", id, pass ? "通过" : "驳回", auditor);
            }
            case TYPE_EQUIPMENT -> {
                // 设备借用分两级：校内 1 级，校外 2 级
                // stage 取当前审核进度：audit_status 1 表示已过初审，需要终审
                String scope = jdbc.queryForObject(
                        "SELECT borrow_scope FROM ast_asset_borrow WHERE borrow_id = ?",
                        String.class, Long.valueOf(id));
                String auditStatus = jdbc.queryForObject(
                        "SELECT audit_status FROM ast_asset_borrow WHERE borrow_id = ?",
                        String.class, Long.valueOf(id));
                boolean offsite = "1".equals(scope);
                int stage = (offsite && "1".equals(auditStatus)) ? 2 : 1;
                String result = pass ? "1" : "3";
                equipmentService.audit(Long.valueOf(id), stage, result, auditor, remark);
                log.info("审核设备借用 id={} 阶段={} 结果={} 审核人={}",
                        id, stage, pass ? "通过" : "驳回", auditor);
            }
            case TYPE_TALENT -> {
                talentService.verify(id, new VerifyRequest(pass, remark));
                log.info("审核人才资格 empId={} 结果={} 审核人={}", id, pass ? "通过" : "驳回", auditor);
            }
            default -> throw new BusinessException("未知的审核类型：" + type);
        }
    }

    // ========================================================================
    //  已审记录
    // ========================================================================

    public Map<String, Object> history(String type, Integer page, Integer pageSize) {
        Permission.checkManager();

        List<Map<String, Object>> rows = new ArrayList<>();
        if (type == null || type.isBlank() || TYPE_VENUE.equals(type)) {
            for (Map<String, Object> r : jdbc.queryForList(
                    "SELECT b.borrow_id, b.emp_id, e.emp_name, r.room_name, b.borrow_date, " +
                    "       b.audit_status, b.auditor_id, b.reject_reason " +
                    "FROM ast_borrow b " +
                    "  LEFT JOIN ast_employee e ON e.emp_id = b.emp_id " +
                    "  LEFT JOIN aca_room r ON r.room_id = b.room_id " +
                    "WHERE b.audit_status IN ('1','2') ORDER BY b.borrow_date DESC LIMIT 200")) {
                Map<String, Object> m = baseRow(r, TYPE_VENUE, "场地借用", r.get("borrow_id"));
                m.put("target", r.get("room_name"));
                m.put("status", "1".equals(String.valueOf(r.get("audit_status"))) ? "已通过" : "已驳回");
                m.put("auditorId", r.get("auditor_id"));
                m.put("remark", r.get("reject_reason"));
                rows.add(m);
            }
        }
        if (type == null || type.isBlank() || TYPE_EQUIPMENT.equals(type)) {
            for (Map<String, Object> r : jdbc.queryForList(
                    "SELECT b.borrow_id, b.emp_id, e.emp_name, a.asset_name, a.asset_no, " +
                    "       b.borrow_scope, b.borrow_date, b.audit_status, b.auditor1_id, b.reject_reason " +
                    "FROM ast_asset_borrow b " +
                    "  LEFT JOIN ast_employee e ON e.emp_id = b.emp_id " +
                    "  LEFT JOIN ast_asset a ON a.asset_id = b.asset_id " +
                    "WHERE b.audit_status IN ('2','3') ORDER BY b.borrow_date DESC LIMIT 200")) {
                Map<String, Object> m = baseRow(r, TYPE_EQUIPMENT, "设备借用", r.get("borrow_id"));
                m.put("target", r.get("asset_name") + "（" + r.get("asset_no") + "）");
                m.put("status", "2".equals(String.valueOf(r.get("audit_status"))) ? "已通过" : "已驳回");
                m.put("auditorId", r.get("auditor1_id"));
                m.put("remark", r.get("reject_reason"));
                rows.add(m);
            }
        }
        if (type == null || type.isBlank() || TYPE_TALENT.equals(type)) {
            for (Map<String, Object> r : jdbc.queryForList(
                    "SELECT emp_id, emp_name, talent_level, apply_date, verify_status, " +
                    "       verify_by, verify_remark FROM t_talent " +
                    "WHERE verify_status IN (1,2) ORDER BY apply_date DESC LIMIT 200")) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("type", TYPE_TALENT);
                m.put("typeName", "人才住房资格");
                m.put("id", r.get("emp_id"));
                m.put("applyEmpId", r.get("emp_id"));
                m.put("applyName", r.get("emp_name"));
                m.put("target", r.get("talent_level") + " 类人才");
                m.put("applyTime", String.valueOf(r.get("apply_date")));
                m.put("status", r.get("verify_status") instanceof Number n && n.intValue() == 1
                        ? "已通过" : "已驳回");
                m.put("auditorId", r.get("verify_by"));
                m.put("remark", r.get("verify_remark"));
                rows.add(m);
            }
        }

        rows.sort((a, b) -> String.valueOf(b.get("applyTime"))
                .compareTo(String.valueOf(a.get("applyTime"))));
        return paginate(rows, page, pageSize);
    }

    // ========================================================================
    //  工具
    // ========================================================================

    private Map<String, Object> baseRow(Map<String, Object> r, String type,
                                         String typeName, Object id) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("typeName", typeName);
        m.put("id", id);
        m.put("applyEmpId", r.get("emp_id"));
        m.put("applyName", r.get("emp_name"));
        m.put("applyTime", String.valueOf(r.get("borrow_date")));
        return m;
    }

    private int count(String sql) {
        Integer n = jdbc.queryForObject(sql, Integer.class);
        return n == null ? 0 : n;
    }

    private String nvl(Object o) {
        return o == null ? "-" : String.valueOf(o);
    }

    /** 09:00:00 -> 09:00 */
    private String shortTime(Object o) {
        if (o == null) return "-";
        String s = String.valueOf(o);
        return s.length() >= 5 ? s.substring(0, 5) : s;
    }

    private Map<String, Object> paginate(List<Map<String, Object>> all, Integer page, Integer pageSize) {
        int p = page == null || page < 1 ? 1 : page;
        int size = pageSize == null || pageSize < 1 ? 10 : pageSize;
        int from = Math.min((p - 1) * size, all.size());
        int to = Math.min(from + size, all.size());

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", all.size());
        m.put("page", p);
        m.put("pageSize", size);
        m.put("records", all.subList(from, to));
        return m;
    }
}