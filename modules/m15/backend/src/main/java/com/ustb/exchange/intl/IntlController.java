package com.ustb.exchange.intl;
import com.ustb.exchange.common.Result;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1/intl")
public class IntlController {
    private final JdbcTemplate jdbc;
    public IntlController(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @GetMapping("/applications") public Result applications() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_is_application ORDER BY apply_date DESC")); }
    @PostMapping("/applications") public Result addApplication(@RequestBody Map<String,Object> b) {
        String id = "APP2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_is_application (apply_id,name_cn,name_en,gender,birth_date,nationality,passport_no,passport_expiry,contact_info,apply_college_major,degree_level,study_period,student_category,scholarship_program,apply_date,apply_status) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,NOW(),?)", id, s(b.get("nameZh")), s(b.get("nameEn")), s(b.getOrDefault("gender","01")), d(b.get("birth"),"1970-01-01"), s(b.get("nation")), s(b.get("passportNo")), d(b.get("passportExp"),"1970-01-01"), s(b.get("contact")), s(b.get("collegeMajor")), s(b.getOrDefault("level","本科")), s(b.get("duration")), "中国政府奖学金生", s(b.getOrDefault("scholarship","中国政府奖学金")), "01");
        return Result.ok(Map.of("apply_id", id));
    }
    @GetMapping("/admissions") public Result admissions() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_is_admission ORDER BY admission_date DESC")); }
    @PostMapping("/admissions") public Result addAdmission(@RequestBody Map<String,Object> b) {
        String applyId = s(b.get("applyId"));
        List<Map<String,Object>> apps = jdbc.queryForList("SELECT * FROM exg_is_application WHERE apply_id=?", applyId);
        if (apps.isEmpty()) return Result.error("申请不存在");
        Map<String,Object> app = apps.get(0);
        String id = "ADM2026" + String.format("%04d", System.currentTimeMillis()%10000);
        Integer seq = jdbc.queryForObject("SELECT COUNT(*) FROM exg_is_admission", Integer.class) + 1;
        String studentId = "I2026" + String.format("%05d", seq);
        jdbc.update("INSERT INTO exg_is_admission (admission_id,apply_id,student_id,passport_no,admitted_college_major,degree_level,study_period,scholarship_program,notice_no,jw_type,jw_no,register_deadline,admission_date) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,NOW())", id, applyId, studentId, s(app.get("passport_no")), s(app.get("apply_college_major")), s(app.get("degree_level")), s(app.get("study_period")), s(app.get("scholarship_program")), "NTC"+id, s(b.getOrDefault("jwType","JW201")), s(b.get("jwNo")), d(b.get("deadline"),"2027-09-01"));
        return Result.ok(Map.of("admission_id", id, "student_id", studentId));
    }
    @GetMapping("/visas") public Result visas() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_is_visa ORDER BY entry_date DESC")); }
    @PostMapping("/visas") public Result addVisa(@RequestBody Map<String,Object> b) {
        String id = "ZJ2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_is_visa (visa_id,student_or_apply_no,passport_no,passport_issue_date,passport_expiry,visa_no,visa_type,register_info) VALUES (?,?,?,?,?,?,?,?)", id, s(b.get("no")), s(b.get("passportNo")), d(b.get("issueDate"),null), d(b.get("expiry"),null), s(b.get("visaNo")), s(b.get("visaType")), s(b.getOrDefault("register","")));
        return Result.ok(Map.of("visa_id", id));
    }
    @GetMapping("/annual-reviews") public Result annualReviews() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_is_annual_review ORDER BY review_date DESC")); }
    @GetMapping("/hsk") public Result hsk() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_is_hsk ORDER BY exam_date DESC")); }
    @PostMapping("/hsk") public Result addHsk(@RequestBody Map<String,Object> b) {
        String id = "HSK2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_is_hsk (hsk_id,student_id,hsk_level,listening_score,reading_score,writing_score,total_score,exam_date,cert_no,verify_result,verify_info,delay_graduation_flag) VALUES (?,?,?,?,?,?,?,?,?,?,?,0)", id, s(b.get("studentId")), s(b.get("level")), java.math.BigDecimal.valueOf(n(b.get("listening"))), java.math.BigDecimal.valueOf(n(b.get("reading"))), java.math.BigDecimal.valueOf(n(b.get("writing"))), java.math.BigDecimal.valueOf(n(b.get("total"))), d(b.get("examDate"),"1970-01-01"), d(b.getOrDefault("certNo",""),null), "02", "");
        return Result.ok(Map.of("hsk_id", id));
    }
    @GetMapping("/archives") public Result archives() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_is_archive ORDER BY archive_date DESC")); }
    @PostMapping("/archives") public Result addArchive(@RequestBody Map<String,Object> b) {
        String studentId = s(b.get("studentId"));
        String id = "IS-ARC-2026" + String.format("%04d", System.currentTimeMillis()%10000);
        jdbc.update("INSERT INTO exg_is_archive (archive_id,student_id,archivist,file_count,material_list,storage_path,archive_date) VALUES (?,?,?,?,?,?,NOW())", id, studentId, "归档人员", 5, "录取通知书；JW表；证件信息；年度评审；HSK成绩单", "电子档案库");
        return Result.ok(Map.of("archive_id", id));
    }
    @PostMapping("/annual-reviews") public Result addAnnualReview(@RequestBody Map<String,Object> b) {
        String id = "ND2026" + String.format("%05d", System.currentTimeMillis()%100000);
        jdbc.update("INSERT INTO exg_is_annual_review (review_id,student_id,academic_year,scholarship_program,review_conclusion,review_materials,reviewer,review_date,follow_up_result) VALUES (?,?,?,?,?,?,?,NOW(),?)", id, s(b.get("studentId")), s(b.getOrDefault("academicYear","2026-2027")), s(b.getOrDefault("scholarship","中国政府奖学金")), s(b.getOrDefault("conclusion","待评审")), s(b.getOrDefault("materials","成绩单")), s(b.getOrDefault("reviewer","审批人")), s(b.getOrDefault("followUp","")));
        return Result.ok(Map.of("review_id", id));
    }
    @PostMapping("/hsk/{id}/approve") public Result approveHsk(@PathVariable String id, @RequestBody Map<String,Object> b) {
        String result = s(b.getOrDefault("result","03"));
        jdbc.update("UPDATE exg_is_hsk SET verify_result=? WHERE hsk_id=?", result.equals("03")?"03":"04", id);
        return Result.ok(null);
    }
    @GetMapping("/students") public Result students() { return Result.ok(jdbc.queryForList("SELECT * FROM exg_is_student ORDER BY enroll_date DESC")); }
    @PostMapping("/applications/{id}/approve") public Result approveApplication(@PathVariable String id, @RequestBody Map<String,Object> b) {
        String result = s(b.getOrDefault("result","03"));
        jdbc.update("UPDATE exg_is_application SET apply_status=? WHERE apply_id=?", result.equals("03")?"03":"04", id);
        return Result.ok(null);
    }
    @PostMapping("/annual-reviews/{id}/approve") public Result approveAnnualReview(@PathVariable String id, @RequestBody Map<String,Object> b) {
        String result = s(b.getOrDefault("result","合格"));
        jdbc.update("UPDATE exg_is_annual_review SET review_conclusion=?, review_date=NOW() WHERE review_id=?", result, id);
        return Result.ok(null);
    }
    @DeleteMapping("/admissions/{id}") public Result deleteAdmission(@PathVariable String id) { jdbc.update("DELETE FROM exg_is_admission WHERE admission_id=?", id); return Result.ok(null); }
    private static String s(Object o){ return o==null?"":String.valueOf(o); }
    private static String d(Object o, String def){ String v = s(o).trim(); return v.isEmpty() ? def : v; }
    private static int n(Object o){ try{ return o==null?0:(int)Double.parseDouble(String.valueOf(o)); }catch(Exception e){ return 0; } }
}