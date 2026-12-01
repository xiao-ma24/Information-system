package cn.faculty;

import static cn.faculty.Core.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class Reports {
    private final Core db;
    private static final String[] REPORT_ROLES = {"HR","COLLEG","DEPT","LEAD"};

    Reports(Core db) {
        this.db = db;
    }

    @GetMapping("/stats")
    Map<String, Object> stats(Authentication auth, @RequestParam(required = false) String year,
            @RequestParam(defaultValue = "") String org, @RequestParam(defaultValue = "") String post) {
        var access = db.access(auth.getName());
        return statistics(access, year, org, post);
    }

    private Map<String, Object> statistics(Access access, String year, String org, String post) {
        if (!org.isEmpty()) access.need(null, org, REPORT_ROLES);
        if (!post.isEmpty()) db.code("POST", post);
        String period = year == null || year.isBlank() ? String.valueOf(db.today().getYear()) : Exchange.year(year);
        var position = post.isEmpty() ? new Filter("1=1", List.of()) : new Filter("e.post_type=?", List.of(post));
        var scope = org.isEmpty() ? new Filter("1=1", List.of()) : new Filter("""
            %s IN (WITH RECURSIVE units(id) AS (
                SELECT org_id FROM t_org WHERE org_id=? UNION DISTINCT
                SELECT o.org_id FROM t_org o JOIN units u ON u.id=o.parent_id
            ) SELECT id FROM units)
            """, List.of(org));
        var employees = access.filter("e.emp_id","e.org_id","SELF","HR","COLLEG","DEPT","LEAD").and(position)
            .and(new Filter(scope.where().formatted("e.org_id"), scope.args()));
        var caseFilter = access.filter("c.emp_id","c.org_id","SELF","HR","COLLEG","DEPT","LEAD").and(position)
            .and(new Filter(scope.where().formatted("c.org_id"), scope.args()));
        String current = " FROM t_employee e WHERE e.emp_status='01' AND " + employees.where();
        LocalDate start = LocalDate.of(Integer.parseInt(period), 1, 1);
        var posts = db.rows("""
            SELECT e.post_type,d.name AS post_name,COUNT(*) AS total FROM t_employee e
            JOIN t_dict d ON d.dict_type='POST' AND d.code=e.post_type
            WHERE e.emp_status='01' AND
            """ + employees.where() + " GROUP BY e.post_type,d.name ORDER BY e.post_type", employees.with());
        var hours = db.one("""
            SELECT COALESCE(SUM(t.real_hour),0) AS recognized_hours,COUNT(*) AS recognized_count FROM t_training t
            JOIN t_case c ON c.biz_type='TRAINING' AND c.biz_id=t.train_id JOIN t_employee e ON e.emp_id=c.emp_id
            WHERE t.finish_flag='1' AND t.finish_date>=? AND t.finish_date<? AND
            """ + caseFilter.where(), prepend(caseFilter.with(), start, start.plusYears(1)));
        var assessment = db.one("""
            SELECT COUNT(*) AS roster,COUNT(h.history_id) AS archived,
                   COALESCE(SUM(JSON_UNQUOTE(JSON_EXTRACT(h.payload,'$.result.grade'))='A'),0) AS excellent
            FROM t_assess_result r JOIN t_case c ON c.biz_type='ASSESS' AND c.biz_id=CAST(r.result_id AS CHAR)
            JOIN t_employee e ON e.emp_id=c.emp_id
            LEFT JOIN t_result_history h ON h.result_id=r.result_id AND h.revision=(
                SELECT MAX(hh.revision) FROM t_result_history hh WHERE hh.result_id=r.result_id)
            WHERE r.assess_year=? AND
            """ + caseFilter.where(), prepend(caseFilter.with(), period));
        int open = db.count("SELECT COUNT(*) FROM t_case c JOIN t_employee e ON e.emp_id=c.emp_id "
            + "WHERE c.status IN ('PENDING','CLOSE_PENDING','REGISTERED') AND "
            + caseFilter.where(), caseFilter.with());
        return db.map("year", period, "as_of", db.today(), "generated_at", db.now(),
            "active_employees", db.count("SELECT COUNT(*)" + current, employees.with()),
            "posts", posts, "training", hours, "assessment", assessment, "open_cases", open,
            "range", !org.isEmpty() ? db.one("SELECT org_name FROM t_org WHERE org_id=?", org).get("org_name")
                : access.any(REPORT_ROLES) ? "已授权范围" : "本人",
            "post", !post.isEmpty() ? db.one("SELECT name FROM t_dict WHERE dict_type='POST' AND code=?", post).get("name") : "全部岗位");
    }

    @GetMapping("/stats/export")
    ResponseEntity<byte[]> exportStatistics(Authentication auth, @RequestParam(required = false) String year,
            @RequestParam(defaultValue = "") String org, @RequestParam(defaultValue = "") String post) throws IOException {
        var access = db.access(auth.getName());
        if (!access.any(REPORT_ROLES)) throw Problem.forbidden();
        var stats = statistics(access, year, org, post);
        @SuppressWarnings("unchecked") var posts = (List<Map<String, Object>>) stats.get("posts");
        @SuppressWarnings("unchecked") var training = (Map<String, Object>) stats.get("training");
        @SuppressWarnings("unchecked") var assessment = (Map<String, Object>) stats.get("assessment");
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("师资统计");
            sheet.setColumnWidth(0, 28 * 256);
            sheet.setColumnWidth(1, 45 * 256);
            var rows = new LinkedHashMap<>(db.map("培训和考核年度", stats.get("year"), "人员和在办事项截至", stats.get("as_of"),
                "机构及授权范围", stats.get("range"), "岗位", stats.get("post"), "在职人员", stats.get("active_employees"),
                "在办事项", stats.get("open_cases"), "认定培训学时", training.get("recognized_hours"),
                "考核参评人数", assessment.get("roster"), "已归档考核", assessment.get("archived"), "优秀考核", assessment.get("excellent")));
            for (var row : posts) rows.put("岗位人数 · " + row.get("post_name"), row.get("total"));
            int index = 0;
            for (var entry : rows.entrySet()) {
                var row = sheet.createRow(index++);
                row.createCell(0).setCellValue(entry.getKey());
                var cell = row.createCell(1);
                if (entry.getValue() instanceof Number value) cell.setCellValue(value.doubleValue());
                else cell.setCellValue(String.valueOf(entry.getValue()));
            }
            workbook.write(output);
            db.audit(auth.getName(), "EXPORT", "STAFF_STATS", stats.get("year"), db.map("org", org, "post", post));
            return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=faculty-stats.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(output.toByteArray());
        }
    }

    @GetMapping("/employees/export")
    ResponseEntity<byte[]> export(Authentication auth, @RequestParam(defaultValue = "") String org, @RequestParam(defaultValue = "") String q) throws IOException {
        var access = db.access(auth.getName());
        if (!access.any("HR","COLLEG","DEPT","LEAD")) throw Problem.forbidden();
        if (!org.isEmpty()) access.need(null, org, "HR","COLLEG","DEPT","LEAD");
        require(q.length() <= 30, "搜索词太长。");
        var filter = access.filter("e.emp_id","e.org_id","SELF","HR","COLLEG","DEPT","LEAD");
        var rows = db.rows("""
            SELECT e.emp_id,e.emp_name,o.org_name,d.name AS post,s.name AS status
            FROM t_employee e JOIN t_org o ON o.org_id=e.org_id
            JOIN t_dict d ON d.dict_type='POST' AND d.code=e.post_type
            JOIN t_dict s ON s.dict_type='EMP_STATUS' AND s.code=e.emp_status
            WHERE (?='' OR e.org_id=?) AND (?='' OR LOCATE(?,e.emp_id)>0 OR LOCATE(?,e.emp_name)>0) AND
            """ + filter.where() + " ORDER BY e.emp_id LIMIT 5001", prepend(filter.with(), org, org, q, q, q));
        state(rows.size() <= 5000, "导出超过 5000 条，请缩小机构范围。");
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("教职工名册");
            var columns = new LinkedHashMap<>(db.map("emp_id", "工号", "emp_name", "姓名", "org_name", "所属机构",
                "post", "岗位类别", "status", "在职状态"));
            sheet.createRow(0).createCell(0).setCellValue("截至 " + db.today() + " · 授权范围 · " + rows.size() + " 条 · " + db.now());
            var heading = sheet.createRow(1);
            int column = 0;
            for (Object label : columns.values()) {
                heading.createCell(column).setCellValue(label.toString());
                sheet.setColumnWidth(column++, 22 * 256);
            }
            int index = 2;
            for (Map<String, Object> item : rows) {
                var row = sheet.createRow(index++);
                column = 0;
                for (String field : columns.keySet()) row.createCell(column++).setCellValue(string(item, field));
            }
            sheet.createFreezePane(0, 2);
            workbook.write(output);
            db.audit(auth.getName(), "EXPORT", "EMPLOYEE", org.isBlank() ? "SCOPE" : org, db.map("rows", rows.size()));
            return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=faculty-roster.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(output.toByteArray());
        }
    }

    private Object[] prepend(Object[] suffix, Object... first) {
        var all = java.util.Arrays.copyOf(first, first.length + suffix.length);
        System.arraycopy(suffix, 0, all, first.length, suffix.length);
        return all;
    }
}

