package com.ustb.exchange.expert;
import com.ustb.exchange.common.Result;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1/expert")
public class ExpertController {
    private final JdbcTemplate jdbc;
    public ExpertController(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @GetMapping("/teachers") public Result teachers() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ft_teacher")); }
    @PostMapping("/teachers") public Result addTeacher(@RequestBody Map<String,Object> b) {
        String id = "EX2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_ft_teacher (emp_id,emp_name,org_id,org_name,employ_status) VALUES (?,?,?,?,?)", id, s(b.get("name")), s(b.getOrDefault("orgId","")), s(b.getOrDefault("orgName","")), "03");
        return Result.ok(Map.of("emp_id", id));
    }
    @GetMapping("/filings") public Result filings() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ft_filing_material ORDER BY submit_date DESC")); }
    @PostMapping("/filings") public Result addFiling(@RequestBody Map<String,Object> b) {
        String id = "WG2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_ft_filing_material (filing_id,emp_id,passport_file,degree_file,criminal_record_file,health_file,resume_file,recommendation_file,material_status,submit_date) VALUES (?,?,?,?,?,?,?,?,?,NOW())", id, s(b.get("empId")), "/file/passport.pdf", "/file/degree.pdf", "/file/criminal.pdf", "/file/health.pdf", "/file/resume.pdf", "/file/rec.pdf", "03");
        return Result.ok(Map.of("filing_id", id));
    }
    @GetMapping("/archives") public Result archives() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_ft_archive ORDER BY archive_date DESC")); }
    @PostMapping("/archives") public Result addArchive(@RequestBody Map<String,Object> b) {
        String filingId = s(b.get("filingId"));
        List<Map<String,Object>> fils = jdbc.queryForList("SELECT * FROM exg_ft_filing_material WHERE filing_id=?", filingId);
        if (fils.isEmpty()) return Result.error("备案记录不存在");
        Map<String,Object> f = fils.get(0);
        String id = "FT-ARC-2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_ft_archive (archive_id,filing_id,emp_id,archive_date,archive_dept,material_list,retention_period,storage_location) VALUES (?,?,?,NOW(),?,?,?,?)", id, filingId, s(f.get("emp_id")), "人事处", "备案材料；聘用合同；资格证书", "30年", "待定");
        return Result.ok(Map.of("archive_id", id));
    }
    private static String s(Object o){ return o==null?"":String.valueOf(o); }
}