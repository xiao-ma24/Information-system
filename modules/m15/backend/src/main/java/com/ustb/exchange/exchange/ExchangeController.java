package com.ustb.exchange.exchange;

import com.ustb.exchange.common.Result;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/exchange")
public class ExchangeController {
    private final JdbcTemplate jdbc;
    public ExchangeController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/quotas") public Result quotas() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_quota ORDER BY published_at DESC")); }
    @PostMapping("/quotas") public Result addQuota(@RequestBody Map<String,Object> b) {
        String id = "LX-QUO-2026" + String.format("%03d", System.currentTimeMillis()%1000);
        jdbc.update("INSERT INTO exg_quota (quota_id,term,college_name,major_id,major_name,org_id,person_id,available_quota,used_quota,publisher_name,start_date,end_date,apply_end_date,published_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,NOW())", id, s(b.getOrDefault("term","2026-2027-1")), s(b.get("college")), s(b.getOrDefault("majorId","")), s(b.get("major")), s(b.getOrDefault("orgId","")), s(b.getOrDefault("personId","")), n(b.get("count")), 0, s(b.getOrDefault("publisher","教务处")), ns(b.get("start")), ns(b.get("end")), ns(b.get("applyEnd")));
        return Result.ok(Map.of("quota_id", id));
    }
    @GetMapping("/applications") public Result applications() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_application ORDER BY submitted_at DESC")); }
    @GetMapping("/admissions") public Result admissions() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_admission ORDER BY admission_time DESC")); }
    @PostMapping("/admissions") public Result addAdmission(@RequestBody Map<String,Object> b) {
        String applyId = s(b.get("applyId"));
        List<Map<String,Object>> apps = jdbc.queryForList("SELECT * FROM exg_application WHERE apply_id=?", applyId);
        if (apps.isEmpty()) return Result.error("申请不存在");
        Map<String,Object> app = apps.get(0);
        String id = "LX-ADM-2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_admission (admission_id,apply_id,student_name,college_name,major_name,term,interview_score,approver_name,person_id,admission_status,admission_time) VALUES (?,?,?,?,?,?,?,?,?,?,NOW())", id, applyId, s(app.get("student_name")), s(app.get("apply_college_name")), s(app.get("apply_major_name")), s(app.get("apply_term")), java.math.BigDecimal.valueOf(n(b.get("score"))), s(b.getOrDefault("approver","审批人")), s(app.get("person_id")), "03");
        return Result.ok(Map.of("admission_id", id));
    }
    @GetMapping("/archives") public Result archives() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_archive ORDER BY archive_time DESC")); }
    @PostMapping("/applications") public Result addApplication(@RequestBody Map<String,Object> b) {
        String id = "LX-APP-2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_application (apply_id,student_name,home_school,home_student_no,id_card_no,apply_college_name,apply_major_name,apply_term,contact_email,person_id,major_rank,major_total,has_failed_course,apply_status,submitted_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,NOW(),NOW())", id, s(b.get("name")), s(b.get("school")), s(b.get("senderNo")), ns(b.get("idNo")), s(b.get("college")), s(b.get("major")), s(b.get("term")), s(b.get("email")), s(b.getOrDefault("personId","")), n(b.get("rank")), n(b.get("rankTotal")), s(b.getOrDefault("failed","无")), "01");
        return Result.ok(Map.of("apply_id", id));
    }
    @PostMapping("/applications/{id}/approve") public Result approve(@PathVariable String id, @RequestBody Map<String,Object> b) {
        String result = s(b.getOrDefault("result","03"));
        jdbc.update("UPDATE exg_application SET apply_status=? WHERE apply_id=?", result.equals("03")?"03":"04", id);
        return Result.ok(null);
    }
    @GetMapping("/dv-students") public Result dvStudents() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_dv_student ORDER BY start_date DESC")); }
    @PostMapping("/dv-students") public Result addDvStudent(@RequestBody Map<String,Object> b) {
        String admissionId = s(b.get("admissionId"));
        List<Map<String,Object>> ads = jdbc.queryForList("SELECT * FROM exg_admission WHERE admission_id=?", admissionId);
        if (ads.isEmpty()) return Result.error("录取记录不存在");
        Map<String,Object> ad = ads.get(0);
        String tempId = "待学籍管理提供";
        jdbc.update("INSERT INTO exg_dv_student (temp_student_id,student_id,student_name,college_name,major_name,major_id,org_id,class_name,start_date,end_date,temp_status) VALUES (?,?,?,?,?,?,?,?,?,?,?)", tempId, tempId, s(ad.get("student_name")), s(ad.get("college_name")), s(ad.get("major_name")), "000000", "000000", "待编班", "2026-09-01", "2027-06-30", "12");
        return Result.ok(Map.of("temp_student_id", tempId));
    }
    @PostMapping("/archives") public Result addArchive(@RequestBody Map<String,Object> b) {
        String tempStudentId = s(b.get("tempStudentId"));
        List<Map<String,Object>> dvs = jdbc.queryForList("SELECT * FROM exg_dv_student WHERE temp_student_id=?", tempStudentId);
        if (dvs.isEmpty()) return Result.error("备案记录不存在");
        String id = "LX-ARC-2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_archive (archive_id,temp_student_id,archive_status,archive_time,archivist_name,material_list,storage_path,remark) VALUES (?,?,?,NOW(),?,?,?,?)", id, tempStudentId, "22", s(b.getOrDefault("archivist","归档人员")), "成绩单（待学分与成绩管理提供）；学习证明；学分认定表", "待定", s(b.getOrDefault("remark","")));
        return Result.ok(Map.of("archive_id", id));
    }
    @DeleteMapping("/quotas/{id}") public Result deleteQuota(@PathVariable String id) { jdbc.update("DELETE FROM exg_quota WHERE quota_id=?", id); return Result.ok(null); }
    @DeleteMapping("/admissions/{id}") public Result deleteAdmission(@PathVariable String id) { jdbc.update("DELETE FROM exg_admission WHERE admission_id=?", id); return Result.ok(null); }
    private static String s(Object o){ return o==null?"":String.valueOf(o); }
    private static String ns(Object o){ String v = s(o).trim(); return v.isEmpty() ? null : v; }
    private static int n(Object o){ try{ return o==null?0:Integer.parseInt(String.valueOf(o)); }catch(Exception e){ return 0; } }
}