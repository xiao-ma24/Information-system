package com.ustb.exchange.base;
import com.ustb.exchange.common.Result;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1/base")
public class BaseController {
    private final JdbcTemplate jdbc;
    public BaseController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/announcements")
    public Result announcements() {
        List<Map<String,Object>> list = new ArrayList<>();
        for (Map<String,Object> r : jdbc.queryForList("SELECT * FROM exg_quota ORDER BY published_at DESC")) {
            list.add(ann(s(r.get("quota_id")), "名额通知", s(r.get("college_name")) + " " + s(r.get("major_name")) + " 交流生名额", "教务处", s(r.get("published_at")), "面向国内合作高校在校生，来校进行一学期至一学年交流学习。", new String[][]{{"学院", s(r.get("college_name"))}, {"专业", s(r.get("major_name"))}, {"名额", s(r.get("available_quota"))}, {"学年学期", s(r.get("term"))}}));
        }
        for (Map<String,Object> r : jdbc.queryForList("SELECT * FROM exg_vst_project ORDER BY published_at DESC")) {
            list.add(ann(s(r.get("project_id")), "访学项目", s(r.get("project_name")), "教务处", s(r.get("published_at")), "面向在校本科生、研究生，赴合作院校进行一学期访学。", new String[][]{{"国家", s(r.get("host_country"))}, {"合作院校", s(r.get("partner_school"))}, {"名额", s(r.get("quota"))}, {"助学金", s(r.get("scholarship_amount")) + " 元"}, {"申请截止", s(r.get("apply_end_date"))}, {"申请条件", s(r.get("apply_condition"))}}));
        }
        for (Map<String,Object> r : jdbc.queryForList("SELECT * FROM exg_ob_csc_project ORDER BY apply_end_date")) {
            list.add(ann(s(r.get("csc_project_id")), "CSC项目", s(r.get("project_name")), "教务处", s(r.get("apply_start_date")), "面向在编教师，选派赴境外高水平大学开展合作研究。", new String[][]{{"期限(月)", s(r.get("dispatch_months"))}, {"名额", s(r.get("annual_quota"))}, {"申报截止", s(r.get("apply_end_date"))}, {"外语要求", s(r.get("language_requirement"))}}));
        }
        for (Map<String,Object> r : jdbc.queryForList("SELECT * FROM exg_admission ORDER BY admission_time DESC")) {
            list.add(ann(s(r.get("admission_id")), "录取名单", s(r.get("student_name")) + " 被 " + s(r.get("major_name")) + " 录取", "教务处", s(r.get("admission_time")), "经资格审核与面试，录取结果公示。", new String[][]{{"姓名", s(r.get("student_name"))}, {"录取学院", s(r.get("college_name"))}, {"录取专业", s(r.get("major_name"))}, {"面试成绩", s(r.get("interview_score"))}}));
        }
        for (Map<String,Object> r : jdbc.queryForList("SELECT * FROM exg_is_admission ORDER BY admission_date DESC")) {
            list.add(ann(s(r.get("admission_id")), "留学生录取", s(r.get("admitted_college_major")) + " 来华留学生录取", "教务处", s(r.get("admission_date")), "来华留学生录取通知书与 JW 表发布，请凭录取通知书领取签证与居留许可。", new String[][]{{"学号", s(r.get("student_id"))}, {"录取学院及专业", s(r.get("admitted_college_major"))}, {"培养层次", s(r.get("degree_level"))}, {"JW类型", s(r.get("jw_type"))}, {"JW编号", s(r.get("jw_no"))}, {"通知书编号", s(r.get("notice_no"))}, {"奖学金项目", s(r.get("scholarship_program"))}, {"报到期限", s(r.get("register_deadline"))}}));
        }
        list.add(ann("FT-ZP-001", "招聘通知", "外籍专家招聘公告", "师资管理", "2026-11-01", "面向境外高层次人才招聘外籍专家教师。请应聘者直接联系师资管理部门提交应聘材料。", new String[][]{{"招聘单位", "师资管理"}, {"应聘方式", "直接联系师资管理部门"}, {"所需材料", "护照扫描件、学历证明、无犯罪记录、健康证明、简历、推荐信"}}));
        return Result.ok(list);
    }

    private Map<String,Object> ann(String id, String type, String title, String org, String date, String content, String[][] details) {
        Map<String,Object> a = new LinkedHashMap<>();
        a.put("id", id); a.put("type", type); a.put("title", title); a.put("org", org); a.put("date", date); a.put("content", content);
        Map<String,Object> d = new LinkedHashMap<>();
        for (String[] kv : details) d.put(kv[0], kv[1]);
        a.put("details", d);
        return a;
    }
    private static String s(Object o) { return o == null ? "" : String.valueOf(o); }
}