package com.ustb.exchange.abroad;

import com.ustb.exchange.common.Result;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/abroad")
public class AbroadController {
    private final JdbcTemplate jdbc;
    public AbroadController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/projects") public Result projects() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_vst_project ORDER BY published_at DESC")); }
    @PostMapping("/projects") public Result addProject(@RequestBody Map<String,Object> b) {
        String id = "XM2026" + String.format("%03d", System.currentTimeMillis()%1000);
        int quota = n(b.get("quota"));
        String vs = d(b.get("visitStart"),"1970-01-01");
        String ve = d(b.get("visitEnd"),"1970-01-01");
        int dur = months(vs, ve);
        java.math.BigDecimal budget = jdbc.queryForObject("SELECT budget_total FROM exg_vst_grant_budget ORDER BY set_time DESC LIMIT 1", java.math.BigDecimal.class);
        if (budget == null) budget = java.math.BigDecimal.valueOf(500000);
        java.math.BigDecimal totalWeight = java.math.BigDecimal.valueOf((long) quota * dur);
        for (Map<String,Object> p : jdbc.queryForList("SELECT quota, visit_start_date, visit_end_date FROM exg_vst_project")) {
            int q = p.get("quota") == null ? 0 : Integer.parseInt(String.valueOf(p.get("quota")));
            totalWeight = totalWeight.add(java.math.BigDecimal.valueOf((long) q * months(s(p.get("visit_start_date")), s(p.get("visit_end_date")))));
        }
        java.math.BigDecimal scholarship = totalWeight.compareTo(java.math.BigDecimal.ZERO) > 0 ? budget.multiply(java.math.BigDecimal.valueOf(dur)).divide(totalWeight, 2, java.math.RoundingMode.HALF_UP) : budget;
        jdbc.update("INSERT INTO exg_vst_project (project_id,project_name,publish_dept,host_country,partner_school,visit_start_date,visit_end_date,apply_start_date,apply_end_date,apply_condition,announcement_content,quota,scholarship_amount,published_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,NOW())", id, s(b.get("name")), s(b.getOrDefault("dept","教务处")), s(b.get("country")), s(b.get("partner")), vs, ve, d(b.get("applyStart"),"1970-01-01"), d(b.get("applyEnd"),"1970-01-01"), s(b.get("condition")), s(b.get("content")), quota, scholarship);
        return Result.ok(Map.of("project_id", id, "scholarship_amount", scholarship));
    }
    @GetMapping("/applications") public Result applications() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_vst_application ORDER BY apply_date DESC")); }
    @PostMapping("/applications") public Result addApplication(@RequestBody Map<String,Object> b) {
        String id = "SQ2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_vst_application (apply_id,project_id,student_id,student_name,college_name,major_name,abroad_apply_file,language_cert_file,course_plan_file,commitment_file,apply_date,apply_status) VALUES (?,?,?,?,?,?,?,?,?,?,NOW(),?)", id, s(b.get("projectId")), s(b.get("studentId")), s(b.get("name")), s(b.get("college")), s(b.get("major")), "/file/apply.pdf", "/file/lang.pdf", "/file/course.pdf", "/file/commit.pdf", "01");
        return Result.ok(Map.of("apply_id", id));
    }
    @PostMapping("/applications/{id}/review") public Result review(@PathVariable String id, @RequestBody Map<String,Object> b) {
        String result = s(b.getOrDefault("result","03")); String rid = "SH2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_vst_review (review_id,apply_id,person_id,review_dept,reviewer,review_date,review_result,review_opinion) VALUES (?,?,?,?,?,NOW(),?,?)", rid, id, s(b.get("personId")), s(b.getOrDefault("dept","教务处")), s(b.getOrDefault("reviewer","审批人")), result, s(b.get("opinion")));
        jdbc.update("UPDATE exg_vst_application SET apply_status=? WHERE apply_id=?", result.equals("03")?"03":"04", id);
        return Result.ok(null);
    }
    @GetMapping("/departures") public Result departures() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_vst_departure ORDER BY departure_date DESC")); }
    @PostMapping("/departures") public Result addDeparture(@RequestBody Map<String,Object> b) {
        String id = "CJ2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_vst_departure (departure_id,apply_id,student_id,host_country,partner_school,departure_date,planned_return_date,return_status) VALUES (?,?,?,?,?,?,?,?)", id, s(b.get("applyId")), s(b.get("studentId")), s(b.get("country")), s(b.get("partner")), s(b.get("departureDate")), s(b.get("plannedReturn")), "02");
        return Result.ok(Map.of("departure_id", id));
    }
    @GetMapping("/grants") public Result grants() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_vst_grant ORDER BY apply_date DESC")); }
    @PostMapping("/grants") public Result addGrant(@RequestBody Map<String,Object> b) {
        String applyId = s(b.get("applyId"));
        List<Map<String,Object>> apps = jdbc.queryForList("SELECT * FROM exg_vst_application WHERE apply_id=?", applyId);
        if (apps.isEmpty()) return Result.error("申请不存在");
        Map<String,Object> app = apps.get(0);
        String studentId = s(app.get("student_id"));
        String projectId = s(app.get("project_id"));
        List<Map<String,Object>> projs = jdbc.queryForList("SELECT scholarship_amount FROM exg_vst_project WHERE project_id=?", projectId);
        java.math.BigDecimal amount = (projs.isEmpty() || projs.get(0).get("scholarship_amount") == null) ? java.math.BigDecimal.valueOf(8000) : new java.math.BigDecimal(String.valueOf(projs.get(0).get("scholarship_amount")));
        String id = "JX2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_vst_grant (grant_id,apply_id,student_id,apply_amount,apply_reason,grant_apply_file,apply_date,material_audit_result,grant_status) VALUES (?,?,?,?,?,?,NOW(),?,?)", id, applyId, studentId, amount, s(b.get("reason")), "/file/grant.pdf", "待审核", "01");
        return Result.ok(Map.of("grant_id", id, "apply_amount", amount));
    }
    @GetMapping("/reviews") public Result reviews() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_vst_review ORDER BY review_date DESC")); }
    @GetMapping("/archives") public Result archives() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_vst_archive ORDER BY archive_date DESC")); }
    @PostMapping("/archives") public Result addArchive(@RequestBody Map<String,Object> b) {
        String applyId = s(b.get("applyId"));
        List<Map<String,Object>> apps = jdbc.queryForList("SELECT * FROM exg_vst_application WHERE apply_id=?", applyId);
        if (apps.isEmpty()) return Result.error("申请不存在");
        Map<String,Object> app = apps.get(0);
        String id = "VST-ARC-2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_vst_archive (archive_id,apply_id,student_id,archive_date,archive_dept,material_list,retention_period,storage_location) VALUES (?,?,?,NOW(),?,?,?,?)", id, applyId, s(app.get("student_id")), "国际处", "境外交流申请表；语言证书；选课清单；承诺书；成绩单", "30年", "待定");
        return Result.ok(Map.of("archive_id", id));
    }
    @PostMapping("/returns") public Result addReturn(@RequestBody Map<String,Object> b) {
        jdbc.update("UPDATE exg_vst_departure SET actual_return_date=?, return_status='03' WHERE departure_id=?", d(b.get("backDate"),"1970-01-01"), s(b.get("departureId")));
        return Result.ok(null);
    }
    @GetMapping("/return-filings") public Result returnFilings() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_vst_return_filing ORDER BY filing_date DESC")); }
    @PostMapping("/return-filings") public Result addReturnFiling(@RequestBody Map<String,Object> b) {
        String departureId = s(b.get("departureId"));
        List<Map<String,Object>> deps = jdbc.queryForList("SELECT * FROM exg_vst_departure WHERE departure_id=?", departureId);
        if (deps.isEmpty()) return Result.error("出境记录不存在");
        Map<String,Object> dep = deps.get(0);
        String id = "FX2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_vst_return_filing (return_filing_id,report_id,student_id,actual_return_date,filing_date,filer,filing_status) VALUES (?,?,?,?,NOW(),?,?)", id, departureId, s(dep.get("student_id")), d(dep.get("actual_return_date"),"1970-01-01"), "归档人员", "12");
        return Result.ok(Map.of("return_filing_id", id));
    }
    @GetMapping("/warnings") public Result warnings() {
        List<Map<String,Object>> deps = jdbc.queryForList("SELECT * FROM exg_vst_departure WHERE planned_return_date < CURDATE() AND return_status != '03'");
        for (Map<String,Object> d : deps) {
            String did = s(d.get("departure_id"));
            Integer cnt = jdbc.queryForObject("SELECT COUNT(*) FROM exg_vst_overdue WHERE departure_id=?", Integer.class, did);
            if (cnt == null || cnt == 0) {
                int days = jdbc.queryForObject("SELECT DATEDIFF(CURDATE(), planned_return_date) FROM exg_vst_departure WHERE departure_id=?", Integer.class, did);
                jdbc.update("INSERT INTO exg_vst_overdue (warning_id,departure_id,student_id,planned_return_date,overdue_days,warning_date,warning_status) VALUES (?,?,?,?,?,NOW(),'01')", "YJ" + String.format("%08d", System.currentTimeMillis()%100000000), did, s(d.get("student_id")), d.get("planned_return_date"), days);
            }
        }
        return Result.ok(jdbc.queryForList("SELECT * FROM exg_vst_overdue ORDER BY warning_date DESC"));
    }
    @PostMapping("/warnings/{id}/file") public Result fileWarning(@PathVariable String id, @RequestBody Map<String,Object> b) {
        jdbc.update("UPDATE exg_vst_overdue SET warning_status='02', handle_note=? WHERE warning_id=?", s(b.getOrDefault("note","已备案")), id);
        return Result.ok(null);
    }
    @DeleteMapping("/projects/{id}") public Result deleteProject(@PathVariable String id) { jdbc.update("DELETE FROM exg_vst_project WHERE project_id=?", id); return Result.ok(null); }
    private static String s(Object o){ return o==null?"":String.valueOf(o); }
    private static String d(Object o, String def){ String v = s(o).trim(); return v.isEmpty() ? def : v; }
    private static int n(Object o){ try{ return o==null?0:(int)Double.parseDouble(String.valueOf(o)); }catch(Exception e){ return 0; } }
    private static int months(String a, String b){ if(a==null||b==null||a.isEmpty()||b.isEmpty()) return 6; try{ long d=(java.sql.Date.valueOf(b).getTime()-java.sql.Date.valueOf(a).getTime())/86400000L; return (int)Math.max(1, d/30); }catch(Exception e){ return 6; } }
}