package com.ustb.exchange.domestic;
import com.ustb.exchange.common.Result;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1/domestic")
public class DomesticController {
    private final JdbcTemplate jdbc;
    public DomesticController(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @GetMapping("/filings") public Result filings() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_dv_filing ORDER BY filing_date DESC")); }
    @PostMapping("/filings") public Result addFiling(@RequestBody Map<String,Object> b) {
        String id = "BA2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_dv_filing (filing_id,student_id,host_school,visit_location,start_date,planned_return_date,visit_reason,filing_date,filing_status) VALUES (?,?,?,?,?,?,?,NOW(),?)", id, s(b.get("studentId")), s(b.get("school")), s(b.get("place")), d(b.get("start"),"1970-01-01"), d(b.get("back"),"1970-01-01"), s(b.get("purpose")), "01");
        return Result.ok(Map.of("filing_id", id));
    }
    @GetMapping("/returns") public Result returns() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_dv_return_report ORDER BY reported_on DESC")); }
    @GetMapping("/archives") public Result archives() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_dv_archive ORDER BY archive_date DESC")); }
    @PostMapping("/archives") public Result addArchive(@RequestBody Map<String,Object> b) {
        String filingId = s(b.get("filingId"));
        List<Map<String,Object>> fils = jdbc.queryForList("SELECT * FROM exg_dv_filing WHERE filing_id=?", filingId);
        if (fils.isEmpty()) return Result.error("备案记录不存在");
        Map<String,Object> f = fils.get(0);
        String id = "DV-ARC-2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_dv_archive (archive_id,filing_id,student_id,archive_date,archive_dept,material_list,retention_period,storage_location) VALUES (?,?,?,NOW(),?,?,?,?)", id, filingId, s(f.get("student_id")), "二级学院", "访学登记表；返校报到表；成绩单", "30年", "待定");
        return Result.ok(Map.of("archive_id", id));
    }
    @PostMapping("/filings/{id}/approve") public Result approve(@PathVariable String id, @RequestBody Map<String,Object> b) {
        String result = s(b.getOrDefault("result","03"));
        jdbc.update("UPDATE exg_dv_filing SET filing_status=? WHERE filing_id=?", result.equals("03")?"12":"04", id);
        return Result.ok(null);
    }
    @PostMapping("/returns") public Result addReturn(@RequestBody Map<String,Object> b) {
        String filingId = s(b.get("filingId"));
        List<Map<String,Object>> fils = jdbc.queryForList("SELECT * FROM exg_dv_filing WHERE filing_id=?", filingId);
        if (fils.isEmpty()) return Result.error("备案记录不存在");
        Map<String,Object> f = fils.get(0);
        String id = "BD2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_dv_return_report (report_id,filing_id,student_id,actual_return_date,report_date,report_note) VALUES (?,?,?,?,NOW(),?)", id, filingId, s(f.get("student_id")), d(b.get("backDate"),"1970-01-01"), s(b.get("note")));
        return Result.ok(Map.of("report_id", id));
    }
    @GetMapping("/warnings") public Result warnings() {
        List<Map<String,Object>> fils = jdbc.queryForList("SELECT * FROM exg_dv_filing WHERE planned_return_date < CURDATE() AND filing_id NOT IN (SELECT filing_id FROM exg_dv_return_report)");
        for (Map<String,Object> f : fils) {
            String fid = s(f.get("filing_id"));
            Integer cnt = jdbc.queryForObject("SELECT COUNT(*) FROM exg_dv_overdue WHERE filing_id=?", Integer.class, fid);
            if (cnt == null || cnt == 0) {
                int days = jdbc.queryForObject("SELECT DATEDIFF(CURDATE(), planned_return_date) FROM exg_dv_filing WHERE filing_id=?", Integer.class, fid);
                jdbc.update("INSERT INTO exg_dv_overdue (warning_id,filing_id,student_id,planned_return_date,overdue_days,warning_date,warning_status) VALUES (?,?,?,?,?,NOW(),'01')", "YJ" + String.format("%08d", System.currentTimeMillis()%100000000), fid, s(f.get("student_id")), f.get("planned_return_date"), days);
            }
        }
        return Result.ok(jdbc.queryForList("SELECT * FROM exg_dv_overdue ORDER BY warning_date DESC"));
    }
    @PostMapping("/warnings/{id}/file") public Result fileWarning(@PathVariable String id, @RequestBody Map<String,Object> b) {
        jdbc.update("UPDATE exg_dv_overdue SET warning_status='02', handle_note=? WHERE warning_id=?", s(b.getOrDefault("note","已备案")), id);
        return Result.ok(null);
    }
    private static String s(Object o){ return o==null?"":String.valueOf(o); }
    private static String d(Object o, String def){ String v = s(o).trim(); return v.isEmpty() ? def : v; }
}