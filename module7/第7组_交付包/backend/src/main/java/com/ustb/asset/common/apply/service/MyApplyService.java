package com.ustb.asset.common.apply.service;

import com.ustb.asset.common.auth.LoginUserInfo;
import com.ustb.asset.common.auth.Permission;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;

/**
 * 我的申请服务
 * <p>
 * 教师查看自己提交的申请与审核进度。
 */
@Service
@RequiredArgsConstructor
public class MyApplyService {

    private final JdbcTemplate jdbc;

    /** 取查询工号：教师强制自己，管理员可指定 */
    private String targetEmpId(String requestEmpId) {
        LoginUserInfo u = Permission.requireLogin();
        if (u.isManager() && StringUtils.hasText(requestEmpId)) {
            return requestEmpId;
        }
        return u.empId();
    }

    // ========================================================================
    //  申请列表
    // ========================================================================

    public Map<String, Object> list(String type, String requestEmpId) {
        String empId = targetEmpId(requestEmpId);
        List<Map<String, Object>> rows = new ArrayList<>();

        if (!StringUtils.hasText(type) || "venue".equals(type)) {
            rows.addAll(venueApplies(empId));
        }
        if (!StringUtils.hasText(type) || "equipment".equals(type)) {
            rows.addAll(equipmentApplies(empId));
        }
        if (!StringUtils.hasText(type) || "talent".equals(type)) {
            rows.addAll(talentApplies(empId));
        }

        rows.sort((a, b) -> String.valueOf(b.getOrDefault("applyTime", ""))
                .compareTo(String.valueOf(a.getOrDefault("applyTime", ""))));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", rows.size());
        m.put("records", rows);
        return m;
    }

    private List<Map<String, Object>> venueApplies(String empId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT b.borrow_id, r.room_name, b.borrow_date, b.time_start, b.time_end, " +
                "       b.person_num, b.purpose, b.audit_status, b.reject_reason, b.auditor_id " +
                "FROM ast_borrow b LEFT JOIN aca_room r ON r.room_id = b.room_id " +
                "WHERE b.emp_id = ? ORDER BY b.borrow_date DESC", empId)) {
            String st = String.valueOf(r.get("audit_status"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "venue");
            m.put("typeName", "场地借用");
            m.put("id", r.get("borrow_id"));
            m.put("target", r.get("room_name"));
            m.put("applyTime", String.valueOf(r.get("borrow_date")));
            m.put("detail", shortTime(r.get("time_start")) + " ~ " + shortTime(r.get("time_end"))
                    + "，使用 " + r.get("person_num") + " 人");
            m.put("purpose", r.get("purpose"));
            m.put("status", st);
            m.put("statusText", "0".equals(st) ? "待审核" : "1".equals(st) ? "已通过" : "已驳回");
            m.put("rejectReason", r.get("reject_reason"));
            m.put("auditorId", r.get("auditor_id"));
            m.put("canCancel", "0".equals(st));
            out.add(m);
        }
        return out;
    }

    private List<Map<String, Object>> equipmentApplies(String empId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT b.borrow_id, a.asset_name, a.asset_no, b.borrow_scope, b.borrow_date, " +
                "       b.due_date, b.return_date, b.purpose, b.audit_status, b.reject_reason, " +
                "       b.auditor1_id, b.rent_amount " +
                "FROM ast_asset_borrow b LEFT JOIN ast_asset a ON a.asset_id = b.asset_id " +
                "WHERE b.emp_id = ? ORDER BY b.borrow_date DESC", empId)) {
            String st = String.valueOf(r.get("audit_status"));
            boolean offsite = "1".equals(String.valueOf(r.get("borrow_scope")));

            String statusText;
            if ("0".equals(st)) statusText = "待初审";
            else if ("1".equals(st)) statusText = "待终审";
            else if ("2".equals(st)) statusText = r.get("return_date") != null ? "已归还" : "使用中";
            else statusText = "已驳回";

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "equipment");
            m.put("typeName", offsite ? "设备借用·校外" : "设备借用·校内");
            m.put("id", r.get("borrow_id"));
            m.put("target", r.get("asset_name") + "（" + r.get("asset_no") + "）");
            m.put("applyTime", String.valueOf(r.get("borrow_date")));
            m.put("detail", "借期 " + r.get("borrow_date") + " ~ " + r.get("due_date"));
            m.put("purpose", r.get("purpose"));
            m.put("status", st);
            m.put("statusText", statusText);
            m.put("rejectReason", r.get("reject_reason"));
            m.put("auditorId", r.get("auditor1_id"));
            m.put("rentAmount", r.get("rent_amount"));
            m.put("canCancel", false);
            out.add(m);
        }
        return out;
    }

    private List<Map<String, Object>> talentApplies(String empId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT emp_id, talent_level, title_level, education, grad_school, " +
                "       major, apply_date, verify_status, verify_remark, verify_by, subsidy " +
                "FROM t_talent WHERE emp_id = ?", empId)) {
            int st = r.get("verify_status") == null ? 0 : ((Number) r.get("verify_status")).intValue();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "talent");
            m.put("typeName", "人才住房资格");
            m.put("id", r.get("emp_id"));
            m.put("target", r.get("talent_level") + " 类人才");
            m.put("applyTime", String.valueOf(r.get("apply_date")));
            m.put("detail", r.get("education") + " · " + r.get("grad_school") + " · " + r.get("major"));
            m.put("purpose", "住房补贴 " + r.get("subsidy") + " 元/月");
            m.put("status", String.valueOf(st));
            m.put("statusText", st == 0 ? "待审核" : st == 1 ? "已通过" : "已驳回");
            m.put("rejectReason", r.get("verify_remark"));
            m.put("auditorId", r.get("verify_by"));
            m.put("canCancel", false);
            out.add(m);
        }
        return out;
    }

    // ========================================================================
    //  统计
    // ========================================================================

    public Map<String, Object> stat(String requestEmpId) {
        Map<String, Object> list = list(null, requestEmpId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) list.get("records");

        int pending = 0, approved = 0, rejected = 0;
        for (Map<String, Object> r : rows) {
            String t = String.valueOf(r.get("statusText"));
            if (t.startsWith("待")) pending++;
            else if (t.startsWith("已通过") || t.equals("使用中") || t.equals("已归还")) approved++;
            else if (t.equals("已驳回")) rejected++;
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", rows.size());
        m.put("pending", pending);
        m.put("approved", approved);
        m.put("rejected", rejected);
        return m;
    }

    // ========================================================================
    //  可选项
    // ========================================================================

    /** 可借用的场地：教学场地，状态空闲 */
    public List<Map<String, Object>> venueOptions(String keyword) {
        Permission.requireLogin();
        StringBuilder sql = new StringBuilder(
                "SELECT r.room_id, r.room_name, r.room_number, r.floor, r.capacity, " +
                "       r.room_subtype, r.equip_desc, b.building_name " +
                "FROM aca_room r LEFT JOIN ast_building b ON b.building_id = r.building_id " +
                "WHERE r.room_type = '04' AND r.room_status = '01' ");
        List<Object> args = new ArrayList<>();
        if (StringUtils.hasText(keyword)) {
            sql.append("AND (r.room_name LIKE ? OR r.room_number LIKE ?) ");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        sql.append("ORDER BY r.building_id, r.floor, r.room_number LIMIT 200");

        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("roomId", r.get("room_id"));
            m.put("roomName", r.get("room_name"));
            m.put("buildingName", r.get("building_name"));
            m.put("floor", r.get("floor"));
            m.put("capacity", r.get("capacity"));
            m.put("equipDesc", r.get("equip_desc"));
            out.add(m);
        }
        return out;
    }

    /** 可借用的设备：状态在库 */
    public List<Map<String, Object>> assetOptions(String keyword) {
        Permission.requireLogin();
        StringBuilder sql = new StringBuilder(
                "SELECT a.asset_id, a.asset_no, a.asset_name, a.asset_category, " +
                "       a.asset_type, a.orig_value, a.asset_status, a.spec, a.unit " +
                "FROM ast_asset a WHERE a.asset_status = '1' ");
        List<Object> args = new ArrayList<>();
        if (StringUtils.hasText(keyword)) {
            sql.append("AND (a.asset_name LIKE ? OR a.asset_no LIKE ?) ");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        sql.append("ORDER BY a.asset_id LIMIT 200");

        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("assetId", r.get("asset_id"));
            m.put("assetNo", r.get("asset_no"));
            m.put("assetName", r.get("asset_name"));
            m.put("category", r.get("asset_category"));
            m.put("origValue", r.get("orig_value"));
            m.put("assetType", r.get("asset_type"));
            m.put("spec", r.get("spec"));
            m.put("unit", r.get("unit"));
            out.add(m);
        }
        return out;
    }

    // ========================================================================

    private String shortTime(Object o) {
        if (o == null) return "-";
        String s = String.valueOf(o);
        return s.length() >= 5 ? s.substring(0, 5) : s;
    }
}