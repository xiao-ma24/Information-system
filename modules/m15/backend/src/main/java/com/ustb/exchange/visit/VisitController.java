package com.ustb.exchange.visit;

import com.ustb.exchange.common.Result;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/visit")
public class VisitController {
    private final JdbcTemplate jdbc;
    public VisitController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/csc-projects")
    public Result cscProjects() {
        return Result.ok(jdbc.queryForList("SELECT * FROM exg_ob_csc_project ORDER BY apply_end_date"));
    }

    @GetMapping("/applications")
    public Result applications(@RequestParam(required = false) String empId) {
        String sql = "SELECT * FROM exg_ob_application" + (notBlank(empId) ? " WHERE emp_id = ?" : "") + " ORDER BY submitted_at DESC";
        return Result.ok(notBlank(empId) ? jdbc.queryForList(sql, empId) : jdbc.queryForList(sql));
    }

    @GetMapping("/applications/{id}")
    public Result detail(@PathVariable String id) {
        List<Map<String, Object>> l = jdbc.queryForList("SELECT * FROM exg_ob_application WHERE apply_id = ?", id);
        return l.isEmpty() ? Result.error("不存在") : Result.ok(l.get(0));
    }

    @PostMapping("/applications")
    public Result submit(@RequestBody Map<String, Object> b) {
        String id = "D15-SQ-2026-" + String.format("%04d", System.currentTimeMillis() % 10000);
        jdbc.update("INSERT INTO exg_ob_application (apply_id,csc_project_id,apply_type,emp_id,emp_name,application_title,gender,birth_date,org_name,position,phone,email,host_country,host_institution,planned_departure_date,planned_return_date,planned_days,mission_plan,language_cert_type,language_score,has_invitation,funding_source,project_id,apply_times,current_status,submitted_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,NOW())",
                id, s(b.get("cscProjectId")), s(b.getOrDefault("applyType","新申请")), s(b.get("empId")), s(b.get("empName")), s(b.get("title")), s(b.getOrDefault("gender","01")), d(b.get("birth"),"1970-01-01"), s(b.get("org")), s(b.get("position")), s(b.get("phone")), s(b.get("email")), s(b.get("country")), s(b.get("host")), d(b.get("leave"),"1970-01-01"), d(b.get("back"),"1970-01-01"), days(s(b.get("leave")),s(b.get("back"))), s(b.get("plan")), s(b.get("langType")), d(b.get("langScore"),null), bool(b.get("hasInvite"))?1:0, 0, s(b.get("fund")), 1, "01");
        return Result.ok(Map.of("apply_id", id));
    }

    @PostMapping("/applications/{id}/approve")
    public Result approve(@PathVariable String id, @RequestBody Map<String, Object> b) {
        String result = s(b.getOrDefault("result","03")); String opinion = s(b.getOrDefault("opinion",""));
        String approver = s(b.getOrDefault("approver","审批人")); String node = s(b.getOrDefault("node","综合审核"));
        String aid = "D15-SP-2026-" + String.format("%06d", System.currentTimeMillis() % 1000000);
        Integer seq = jdbc.queryForObject("SELECT COALESCE(MAX(approval_seq),0)+1 FROM exg_ob_approval WHERE apply_id=?", Integer.class, id);
        jdbc.update("INSERT INTO exg_ob_approval (approval_id,apply_id,approval_seq,approval_node,approval_dept,approver_name,emp_id,approval_result,approval_opinion,approved_at,is_final) VALUES (?,?,?,?,?,?,?,?,?,NOW(),?)", aid, id, seq, node, "教务处", approver, "", result, opinion, result.equals("03")?1:0);
        jdbc.update("UPDATE exg_ob_application SET current_status=? WHERE apply_id=?", result.equals("03")?"03":"04", id);
        return Result.ok(null);
    }

    @GetMapping("/filings")
    public Result filings() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ob_filing ORDER BY approve_date DESC")); }
    @GetMapping("/approvals")
    public Result approvals() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ob_approval ORDER BY approved_at DESC")); }

    @GetMapping("/trips")
    public Result trips() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ob_trip_record ORDER BY actual_departure_date DESC")); }

    @PostMapping("/trips")
    public Result addTrip(@RequestBody Map<String, Object> b) {
        String id = "D15-CF-2026-" + String.format("%06d", System.currentTimeMillis() % 1000000);
        jdbc.update("INSERT INTO exg_ob_trip_record (trip_id,filing_id,emp_id,host_country,actual_departure_date,departure_port,flight_no,on_time_flag,overdue_days,data_source,trip_status) VALUES (?,?,?,?,?,?,?,?,?,?,?)", id, s(b.get("filingId")), s(b.get("empId")), s(b.get("country")), s(b.get("departureDate")), s(b.get("port")), s(b.get("flightNo")), 1, 0, "教师登记", "02");
        return Result.ok(Map.of("trip_id", id));
    }

    @GetMapping("/summaries")
    public Result summaries() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ob_summary ORDER BY submitted_at DESC")); }

    @PostMapping("/summaries")
    public Result addSummary(@RequestBody Map<String, Object> b) {
        String id = "D15-ZJ-2026-" + String.format("%06d", System.currentTimeMillis() % 1000000);
        jdbc.update("INSERT INTO exg_ob_summary (summary_id,trip_id,emp_id,report_title,submitted_at,on_time_flag,outcome_brief,paper_count,patent_count,course_count,csc_ack_flag,audit_result) VALUES (?,?,?,?,NOW(),?,?,?,?,?,?,?)", id, s(b.get("tripId")), s(b.get("empId")), s(b.get("title")), 1, s(b.get("brief")), num(b.get("paper")), num(b.get("patent")), num(b.get("course")), 1, "02");
        return Result.ok(Map.of("summary_id", id));
    }

    @GetMapping("/expenses")
    public Result expenses() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ob_expense_claim ORDER BY claim_time DESC")); }

    @PostMapping("/expenses")
    public Result addExpense(@RequestBody Map<String, Object> b) {
        String id = "D15-HX-2026-" + String.format("%06d", System.currentTimeMillis() % 1000000);
        jdbc.update("INSERT INTO exg_ob_expense_claim (claim_id,trip_id,emp_id,claim_time,intl_travel_fee,accommodation_fee,living_fee,visa_insurance_fee,other_fee,total_fee,self_paid_amount,total_funding,receipt_count,project_id,audit_status) VALUES (?,?,?,NOW(),?,?,?,?,?,?,?,?,?,?,?)", id, s(b.get("tripId")), s(b.get("empId")), num(b.get("transport")), num(b.get("lodging")), num(b.get("living")), 0, 0, num(b.get("transport"))+num(b.get("lodging"))+num(b.get("living")), num(b.get("selfPaid")), 0, 0, s(b.get("fundNo")), "01");
        return Result.ok(Map.of("claim_id", id));
    }

    @GetMapping("/archives")
    public Result archives() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ob_archive ORDER BY archive_date DESC")); }
    @PostMapping("/filings") public Result addFiling(@RequestBody Map<String,Object> b) {
        String applyId = s(b.get("applyId"));
        List<Map<String,Object>> apps = jdbc.queryForList("SELECT * FROM exg_ob_application WHERE apply_id=?", applyId);
        if (apps.isEmpty()) return Result.error("申请不存在");
        Map<String,Object> app = apps.get(0);
        String id = "D15-BA-2026-" + String.format("%06d", System.currentTimeMillis()%1000000);
        jdbc.update("INSERT INTO exg_ob_filing (filing_id,apply_id,emp_id,approve_date,approved_departure_date,approved_return_date,approved_months,archive_dept,filing_dept,filing_handler,filing_status) VALUES (?,?,?,?,?,?,?,?,?,?,?)", id, applyId, s(app.get("emp_id")), "2026-11-27", d(app.get("planned_departure_date"),"2027-01-01"), d(app.get("planned_return_date"),"2027-06-30"), 6, "科研管理", "归档部门", "归档人员", "12");
        return Result.ok(Map.of("filing_id", id));
    }
    @PostMapping("/archives") public Result addArchive(@RequestBody Map<String,Object> b) {
        String filingId = s(b.get("filingId"));
        List<Map<String,Object>> fils = jdbc.queryForList("SELECT * FROM exg_ob_filing WHERE filing_id=?", filingId);
        if (fils.isEmpty()) return Result.error("备案记录不存在");
        Map<String,Object> f = fils.get(0);
        String id = "D15-GD-2026-" + String.format("%06d", System.currentTimeMillis()%1000000);
        jdbc.update("INSERT INTO exg_ob_archive (archive_id,apply_id,emp_id,ach_archive_flag,archive_date,archive_dept,archive_status,archivist,box_no,material_count,material_list,retention_period) VALUES (?,?,?,?,NOW(),?,?,?,?,?,?,?)", id, s(f.get("apply_id")), s(f.get("emp_id")), 1, "科研管理", "22", "归档人员", "待定", 5, "申请表；审批记录；立项备案；护照使用记录；总结与核销材料", "30年");
        return Result.ok(Map.of("archive_id", id));
    }

    @GetMapping("/warnings") public Result warnings() {
        List<Map<String,Object>> trips = jdbc.queryForList("SELECT t.trip_id, t.emp_id, f.approved_return_date FROM exg_ob_trip_record t LEFT JOIN exg_ob_filing f ON t.filing_id=f.filing_id WHERE t.return_register_time IS NULL AND f.approved_return_date < CURDATE()");
        for (Map<String,Object> t : trips) {
            String tid = s(t.get("trip_id"));
            Integer cnt = jdbc.queryForObject("SELECT COUNT(*) FROM exg_ob_overdue_warning WHERE trip_id=?", Integer.class, tid);
            if (cnt == null || cnt == 0) {
                jdbc.update("INSERT INTO exg_ob_overdue_warning (warning_id,trip_id,emp_id,overdue_days,trigger_rule,trigger_time,warning_level,notify_method,notify_target,report_school_flag) VALUES (?,?,?,?,?,NOW(),?,?,?,?)", "YJ" + String.format("%08d", System.currentTimeMillis()%100000000), tid, s(t.get("emp_id")), 1, "逾期未回国登记", "一级", "系统", "教师本人", 0);
            }
        }
        return Result.ok(jdbc.queryForList("SELECT * FROM exg_ob_overdue_warning ORDER BY trigger_time DESC"));
    }
    @PostMapping("/warnings/{id}/file") public Result fileWarning(@PathVariable String id, @RequestBody Map<String,Object> b) {
        jdbc.update("UPDATE exg_ob_overdue_warning SET handle_result=?, handler=?, close_time=? WHERE warning_id=?", s(b.getOrDefault("note","已备案")), "归档人员", "已备案", id);
        return Result.ok(null);
    }
    @DeleteMapping("/csc-projects/{id}") public Result deleteCscProject(@PathVariable String id) { jdbc.update("DELETE FROM exg_ob_csc_project WHERE csc_project_id=?", id); return Result.ok(null); }
    @PostMapping("/csc-projects") public Result addCscProject(@RequestBody Map<String,Object> b) {
        String id = "CSC2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_ob_csc_project (csc_project_id,project_name,project_category,annual_quota,apply_start_date,apply_end_date,accepting_dept,dispatch_channel,dispatch_months,publish_status) VALUES (?,?,?,?,?,?,?,?,?,?)", id, s(b.get("name")), s(b.getOrDefault("category","01")), java.math.BigDecimal.valueOf(num(b.get("quota"))), "2026-01-01", d(b.get("deadline"),"1970-01-01"), "教务处", "国家留学基金委", 12, "01");
        return Result.ok(Map.of("csc_project_id", id));
    }
    private static String s(Object o){ return o==null?"":String.valueOf(o); }
    private static String d(Object o, String def){ String v = s(o).trim(); return v.isEmpty() ? def : v; }
    private static boolean notBlank(String s){ return s!=null && !s.isBlank(); }
    private static boolean bool(Object o){ return o!=null && (o instanceof Boolean ? (Boolean)o : Boolean.parseBoolean(String.valueOf(o))); }
    private static int num(Object o){ try{ return o==null?0:Integer.parseInt(String.valueOf(o)); }catch(Exception e){ return 0; } }
    private static int days(String a,String b){ if(a==null||b==null||a.isEmpty()||b.isEmpty()) return 0; try{ return (int)((java.sql.Date.valueOf(b).getTime()-java.sql.Date.valueOf(a).getTime())/86400000L);}catch(Exception e){return 0;} }
}